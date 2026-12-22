package com.xiangqi.android.lan

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class LanTransport {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var socket: Socket? = null

    @Volatile
    private var writer: BufferedWriter? = null

    private var sessionJob: Job? = null
    private var heartbeatJob: Job? = null

    private val manuallyClosed = AtomicBoolean(false)
    private val disconnectNotified = AtomicBoolean(false)
    private val lastReceivedMs = AtomicLong(0L)

    val isConnected: Boolean
        get() = socket?.let { !it.isClosed && it.isConnected } == true

    fun startHost(
        port: Int = LanProtocol.DEFAULT_TCP_PORT,
        onListening: (actualPort: Int) -> Unit,
        onConnected: (remoteIp: String) -> Unit,
        onMessage: (LanMessage) -> Unit,
        onDisconnected: (reason: String) -> Unit
    ) {
        close()
        manuallyClosed.set(false)
        disconnectNotified.set(false)

        sessionJob = scope.launch {
            var ss: ServerSocket? = null
            try {
                ss = try {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(port))
                    }
                } catch (_: Throwable) {
                    ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress(0))
                    }
                }
                serverSocket = ss
                onListening(ss.localPort)

                val accepted = ss.accept()
                try {
                    ss.close()
                } catch (_: Throwable) {
                }
                serverSocket = null

                if (manuallyClosed.get()) {
                    try {
                        accepted.close()
                    } catch (_: Throwable) {
                    }
                    return@launch
                }

                attachSocket(accepted, onConnected, onMessage, onDisconnected)
            } catch (t: Throwable) {
                if (!manuallyClosed.get()) {
                    notifyDisconnected("监听失败：${t.message ?: "端口被占用"}", onDisconnected)
                }
            } finally {
                try {
                    ss?.close()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun connectToHost(
        hostIp: String,
        port: Int = LanProtocol.DEFAULT_TCP_PORT,
        timeoutMs: Int = 5000,
        onConnected: (remoteIp: String) -> Unit,
        onMessage: (LanMessage) -> Unit,
        onDisconnected: (reason: String) -> Unit
    ) {
        close()
        manuallyClosed.set(false)
        disconnectNotified.set(false)

        sessionJob = scope.launch {
            try {
                val client = Socket()
                client.connect(InetSocketAddress(hostIp.trim(), port), timeoutMs)
                if (manuallyClosed.get()) {
                    try {
                        client.close()
                    } catch (_: Throwable) {
                    }
                    return@launch
                }
                attachSocket(client, onConnected, onMessage, onDisconnected)
            } catch (t: Throwable) {
                if (!manuallyClosed.get()) {
                    notifyDisconnected("连接失败：${t.message ?: "请检查IP与网络"}", onDisconnected)
                }
            }
        }
    }

    private suspend fun attachSocket(
        sock: Socket,
        onConnected: (remoteIp: String) -> Unit,
        onMessage: (LanMessage) -> Unit,
        onDisconnected: (reason: String) -> Unit
    ) {
        sock.tcpNoDelay = true
        sock.soTimeout = 15_000
        socket = sock
        synchronized(writeLock) {
            writer = BufferedWriter(OutputStreamWriter(sock.getOutputStream(), StandardCharsets.UTF_8))
        }
        lastReceivedMs.set(System.currentTimeMillis())

        val remoteIp = sock.inetAddress?.hostAddress ?: ""
        onConnected(remoteIp)

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !manuallyClosed.get() && !sock.isClosed) {
                delay(PING_INTERVAL_MS)
                if (manuallyClosed.get() || sock.isClosed) break
                val idleMs = System.currentTimeMillis() - lastReceivedMs.get()
                if (idleMs > HEARTBEAT_TIMEOUT_MS) {
                    notifyDisconnected("对手连接超时，已断开", onDisconnected)
                    closeSocketsOnly()
                    break
                }
                send(LanMessage.Ping)
            }
        }

        try {
            val reader = BufferedReader(InputStreamReader(sock.getInputStream(), StandardCharsets.UTF_8))
            while (!manuallyClosed.get() && !sock.isClosed) {
                val line = reader.readLine() ?: break
                lastReceivedMs.set(System.currentTimeMillis())
                val msg = LanProtocol.decode(line) ?: continue
                when (msg) {
                    LanMessage.Ping -> send(LanMessage.Pong)
                    LanMessage.Pong -> Unit
                    else -> onMessage(msg)
                }
            }
            if (!manuallyClosed.get()) {
                notifyDisconnected("对手已断开连接", onDisconnected)
            }
        } catch (_: Throwable) {
            if (!manuallyClosed.get()) {
                notifyDisconnected("连接已中断", onDisconnected)
            }
        } finally {
            heartbeatJob?.cancel()
            closeSocketsOnly()
        }
    }

    fun send(msg: LanMessage): Boolean {
        val currentSocket = socket ?: return false
        if (currentSocket.isClosed) return false
        val encoded = LanProtocol.encode(msg)
        return try {
            synchronized(writeLock) {
                val w = writer ?: return false
                w.write(encoded)
                w.write("\n")
                w.flush()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun sendAsync(msg: LanMessage) {
        scope.launch {
            send(msg)
        }
    }

    fun close() {
        manuallyClosed.set(true)
        disconnectNotified.set(true)
        heartbeatJob?.cancel()
        heartbeatJob = null
        sessionJob?.cancel()
        sessionJob = null
        closeSocketsOnly()
    }

    fun release() {
        close()
        scope.cancel()
    }

    private fun closeSocketsOnly() {
        synchronized(writeLock) {
            try {
                writer?.close()
            } catch (_: Throwable) {
            }
            writer = null
        }
        try {
            socket?.close()
        } catch (_: Throwable) {
        }
        socket = null
        try {
            serverSocket?.close()
        } catch (_: Throwable) {
        }
        serverSocket = null
    }

    private fun notifyDisconnected(reason: String, callback: (String) -> Unit) {
        if (disconnectNotified.compareAndSet(false, true)) {
            callback(reason)
        }
    }

    companion object {
        private const val PING_INTERVAL_MS = 3_000L
        private const val HEARTBEAT_TIMEOUT_MS = 10_000L
    }
}
