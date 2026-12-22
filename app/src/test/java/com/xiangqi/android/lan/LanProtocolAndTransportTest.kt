package com.xiangqi.android.lan

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class LanProtocolAndTransportTest {

    @Test
    fun protocolRoundTripsAllMessageTypesWithUnicodeAndSpecialChars() {
        val messages = listOf<LanMessage>(
            LanMessage.Hello("张三|高手\\一\n号", 1),
            LanMessage.Welcome("房主|李四\\二", Side.BLACK, "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1"),
            LanMessage.MoveMsg(Move.squareOf(7, 7), Move.squareOf(7, 4), 1),
            LanMessage.UndoRequest(2),
            LanMessage.UndoResponse(true, 2),
            LanMessage.UndoResponse(false, 2),
            LanMessage.DrawOffer,
            LanMessage.DrawResponse(true),
            LanMessage.DrawResponse(false),
            LanMessage.Resign,
            LanMessage.RematchRequest(true),
            LanMessage.RematchResponse(true, Side.RED),
            LanMessage.Leave,
            LanMessage.Ping,
            LanMessage.Pong
        )

        for (msg in messages) {
            val encoded = LanProtocol.encode(msg)
            assertFalseNewline(encoded)
            assertEquals("Round-trip failed for $msg", msg, LanProtocol.decode(encoded))
        }

        // Invalid / malformed payloads return null safely
        assertNull(LanProtocol.decode(""))
        assertNull(LanProtocol.decode("UNKNOWN|123"))
        assertNull(LanProtocol.decode("MOVE|99|1|1"))
        assertNull(LanProtocol.decode("MOVE|abc|1|1"))
        assertNull(LanProtocol.decode("WELCOME|host|GREEN|${Board.INITIAL_FEN}"))
        assertNull(LanProtocol.decode("UNDO_RES|maybe|1"))
        assertNull(LanProtocol.decode("HELLO|dangling\\"))
    }

    @Test
    fun beaconRoundTripsAndRejectsInvalidPayloads() {
        val payload = LanProtocol.encodeBeacon(
            roomId = "room-1|a",
            hostName = "棋圣\\小王",
            hostSide = Side.RED,
            tcpPort = 19824
        )
        val room = LanProtocol.decodeBeacon(payload, "192.168.43.1", nowMs = 123456L)
        assertNotNull(room)
        assertEquals("room-1|a", room!!.roomId)
        assertEquals("棋圣\\小王", room.hostName)
        assertEquals("192.168.43.1", room.hostIp)
        assertEquals(19824, room.tcpPort)
        assertEquals(Side.RED, room.hostSide)
        assertEquals(123456L, room.lastSeenMs)

        assertNull(LanProtocol.decodeBeacon("BAD_BEACON", "192.168.43.1", 0L))
        assertNull(LanProtocol.decodeBeacon("BEACON|99|r|h|RED|19824", "192.168.43.1", 0L))
        assertNull(LanProtocol.decodeBeacon("BEACON|1|r|h|RED|99999", "192.168.43.1", 0L))
        assertNull(LanProtocol.decodeBeacon(payload, "", 0L))
    }

    @Test
    fun inferGatewayIpCalculatesHotspotGateway() {
        assertEquals("192.168.43.1", LanNetworkUtils.inferGatewayIp("192.168.43.128"))
        assertEquals("192.168.1.1", LanNetworkUtils.inferGatewayIp("192.168.1.55"))
        assertEquals("10.0.0.1", LanNetworkUtils.inferGatewayIp("10.0.0.23"))
        assertNull(LanNetworkUtils.inferGatewayIp("192.168.43.1"))
        assertNull(LanNetworkUtils.inferGatewayIp("8.8.8.8"))
        assertTrue(LanNetworkUtils.isValidIpv4("192.168.43.1"))
        assertTrue(!LanNetworkUtils.isValidIpv4("999.168.1.1"))
        assertTrue(!LanNetworkUtils.isValidIpv4("192.168.1"))
    }

    @Test
    fun realLocalhostTcpSessionExchangesHandshakeMovesUndoDrawAndRematch() {
        val host = LanTransport()
        val client = LanTransport()

        val listeningLatch = CountDownLatch(1)
        val connectedLatch = CountDownLatch(2)
        val hostReceivedAll = CountDownLatch(4) // Hello, MoveMsg, UndoRequest, DrawOffer
        val clientReceivedAll = CountDownLatch(3) // Welcome, RematchRequest, Leave
        val actualPort = AtomicInteger(-1)

        val hostMsgs = Collections.synchronizedList(mutableListOf<LanMessage>())
        val clientMsgs = Collections.synchronizedList(mutableListOf<LanMessage>())

        try {
            host.startHost(
                port = 0,
                onListening = { port ->
                    actualPort.set(port)
                    listeningLatch.countDown()
                },
                onConnected = { connectedLatch.countDown() },
                onMessage = { msg ->
                    hostMsgs.add(msg)
                    hostReceivedAll.countDown()
                },
                onDisconnected = {}
            )

            assertTrue("Host failed to start listening", listeningLatch.await(5, TimeUnit.SECONDS))
            assertTrue(actualPort.get() > 0)

            client.connectToHost(
                hostIp = "127.0.0.1",
                port = actualPort.get(),
                onConnected = { connectedLatch.countDown() },
                onMessage = { msg ->
                    clientMsgs.add(msg)
                    clientReceivedAll.countDown()
                },
                onDisconnected = {}
            )

            assertTrue("TCP connection failed", connectedLatch.await(5, TimeUnit.SECONDS))

            assertTrue(client.send(LanMessage.Hello("访客甲")))
            assertTrue(host.send(LanMessage.Welcome("房主乙", Side.RED)))
            assertTrue(client.send(LanMessage.MoveMsg(Move.squareOf(7, 7), Move.squareOf(7, 4), 1)))
            assertTrue(client.send(LanMessage.UndoRequest(0)))
            assertTrue(client.send(LanMessage.DrawOffer))
            assertTrue(host.send(LanMessage.RematchRequest(true)))
            assertTrue(host.send(LanMessage.Leave))

            assertTrue("Host missed messages: $hostMsgs", hostReceivedAll.await(5, TimeUnit.SECONDS))
            assertTrue("Client missed messages: $clientMsgs", clientReceivedAll.await(5, TimeUnit.SECONDS))

            assertEquals(LanMessage.Hello("访客甲"), hostMsgs[0])
            assertEquals(LanMessage.MoveMsg(Move.squareOf(7, 7), Move.squareOf(7, 4), 1), hostMsgs[1])
            assertEquals(LanMessage.UndoRequest(0), hostMsgs[2])
            assertEquals(LanMessage.DrawOffer, hostMsgs[3])

            assertEquals(LanMessage.Welcome("房主乙", Side.RED), clientMsgs[0])
            assertEquals(LanMessage.RematchRequest(true), clientMsgs[1])
            assertEquals(LanMessage.Leave, clientMsgs[2])
        } finally {
            client.release()
            host.release()
        }
    }

    private fun assertFalseNewline(value: String) {
        assertTrue("Encoded line contains raw newline: $value", !value.contains('\n') && !value.contains('\r'))
    }
}
