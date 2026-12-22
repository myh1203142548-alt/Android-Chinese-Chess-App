package com.xiangqi.android.lan

import android.content.Context
import android.net.wifi.WifiManager
import com.xiangqi.android.engine.Side
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets

class LanDiscovery(private val context: Context?) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var broadcastJob: Job? = null
    private var scanJob: Job? = null

    @Volatile
    private var broadcastSocket: DatagramSocket? = null

    @Volatile
    private var scanSocket: DatagramSocket? = null

    @Volatile
    private var multicastLock: WifiManager.MulticastLock? = null

    fun startBroadcasting(
        roomId: String,
        hostName: String,
        hostSide: Side,
        tcpPort: Int
    ) {
        stopBroadcasting()
        broadcastJob = scope.launch {
            val beaconBytes = LanProtocol.encodeBeacon(roomId, hostName, hostSide, tcpPort)
                .toByteArray(StandardCharsets.UTF_8)
            val sock = try {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 600
                    try {
                        bind(InetSocketAddress(LanProtocol.DISCOVERY_UDP_PORT))
                    } catch (_: Throwable) {
                        bind(InetSocketAddress(0))
                    }
                }
            } catch (_: Throwable) {
                return@launch
            }
            broadcastSocket = sock

            // Respond immediately to incoming DISCOVER probes
            val probeJob = launch {
                val buf = ByteArray(512)
                while (isActive && !sock.isClosed) {
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        sock.receive(packet)
                        val text = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                        if (text.trim() == LanProtocol.DISCOVER_PROBE) {
                            val reply = DatagramPacket(
                                beaconBytes,
                                beaconBytes.size,
                                packet.address,
                                packet.port
                            )
                            sock.send(reply)
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal loop check
                    } catch (_: Throwable) {
                        if (sock.isClosed) break
                    }
                }
            }

            try {
                while (isActive && !sock.isClosed) {
                    val targets = LinkedHashSet<String>()
                    LanNetworkUtils.findLocalLanInterfaces().forEach { iface ->
                        iface.broadcastAddress?.let { targets.add(it) }
                    }
                    targets.add("255.255.255.255")

                    for (targetIp in targets) {
                        try {
                            val addr = InetAddress.getByName(targetIp)
                            sock.send(
                                DatagramPacket(
                                    beaconBytes,
                                    beaconBytes.size,
                                    addr,
                                    LanProtocol.DISCOVERY_UDP_PORT
                                )
                            )
                        } catch (_: Throwable) {
                            // Skip unreachable broadcast addresses
                        }
                    }
                    delay(BEACON_INTERVAL_MS)
                }
            } finally {
                probeJob.cancel()
                try {
                    sock.close()
                } catch (_: Throwable) {
                }
                if (broadcastSocket === sock) {
                    broadcastSocket = null
                }
            }
        }
    }

    fun stopBroadcasting() {
        broadcastJob?.cancel()
        broadcastJob = null
        try {
            broadcastSocket?.close()
        } catch (_: Throwable) {
        }
        broadcastSocket = null
    }

    fun startScanning(
        onRoomsUpdated: (List<DiscoveredLanRoom>) -> Unit
    ) {
        stopScanning()
        scanJob = scope.launch {
            acquireMulticastLock()
            val sock = try {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    soTimeout = 500
                    try {
                        bind(InetSocketAddress(LanProtocol.DISCOVERY_UDP_PORT))
                    } catch (_: Throwable) {
                        bind(InetSocketAddress(0))
                    }
                }
            } catch (_: Throwable) {
                releaseMulticastLock()
                return@launch
            }
            scanSocket = sock

            val probeBytes = LanProtocol.DISCOVER_PROBE.toByteArray(StandardCharsets.UTF_8)
            val probeJob = launch {
                while (isActive && !sock.isClosed) {
                    val targets = LinkedHashSet<String>()
                    LanNetworkUtils.findLocalLanInterfaces().forEach { iface ->
                        iface.broadcastAddress?.let { targets.add(it) }
                        LanNetworkUtils.inferGatewayIp(iface.ipAddress)?.let { targets.add(it) }
                    }
                    targets.add("255.255.255.255")

                    for (targetIp in targets) {
                        try {
                            val addr = InetAddress.getByName(targetIp)
                            sock.send(
                                DatagramPacket(
                                    probeBytes,
                                    probeBytes.size,
                                    addr,
                                    LanProtocol.DISCOVERY_UDP_PORT
                                )
                            )
                        } catch (_: Throwable) {
                        }
                    }
                    delay(PROBE_INTERVAL_MS)
                }
            }

            val rooms = LinkedHashMap<String, DiscoveredLanRoom>()
            val buf = ByteArray(1024)
            try {
                while (isActive && !sock.isClosed) {
                    val now = System.currentTimeMillis()
                    var changed = false
                    try {
                        val packet = DatagramPacket(buf, buf.size)
                        sock.receive(packet)
                        val text = String(packet.data, 0, packet.length, StandardCharsets.UTF_8)
                        val senderIp = packet.address?.hostAddress ?: ""
                        val room = LanProtocol.decodeBeacon(text, senderIp, System.currentTimeMillis())
                        if (room != null) {
                            rooms[room.roomId] = room
                            changed = true
                        }
                    } catch (_: SocketTimeoutException) {
                        // Normal timeout for pruning check
                    } catch (_: Throwable) {
                        if (sock.isClosed) break
                    }

                    val iterator = rooms.entries.iterator()
                    while (iterator.hasNext()) {
                        if (now - iterator.next().value.lastSeenMs > ROOM_STALE_TIMEOUT_MS) {
                            iterator.remove()
                            changed = true
                        }
                    }

                    if (changed) {
                        onRoomsUpdated(rooms.values.sortedByDescending { it.lastSeenMs })
                    }
                }
            } finally {
                probeJob.cancel()
                try {
                    sock.close()
                } catch (_: Throwable) {
                }
                if (scanSocket === sock) {
                    scanSocket = null
                }
                releaseMulticastLock()
            }
        }
    }

    fun stopScanning() {
        scanJob?.cancel()
        scanJob = null
        try {
            scanSocket?.close()
        } catch (_: Throwable) {
        }
        scanSocket = null
        releaseMulticastLock()
    }

    fun stopAll() {
        stopBroadcasting()
        stopScanning()
    }

    fun release() {
        stopAll()
        scope.cancel()
    }

    private fun acquireMulticastLock() {
        val ctx = context?.applicationContext ?: return
        try {
            val wifi = ctx.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            val lock = multicastLock ?: wifi.createMulticastLock("xiangqi_lan_discovery").apply {
                setReferenceCounted(false)
            }.also { multicastLock = it }
            if (!lock.isHeld) {
                lock.acquire()
            }
        } catch (_: Throwable) {
            // Safe no-op on devices/emulators restricting multicast locks
        }
    }

    private fun releaseMulticastLock() {
        try {
            val lock = multicastLock
            if (lock != null && lock.isHeld) {
                lock.release()
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        private const val BEACON_INTERVAL_MS = 1_000L
        private const val PROBE_INTERVAL_MS = 2_500L
        private const val ROOM_STALE_TIMEOUT_MS = 4_500L
    }
}
