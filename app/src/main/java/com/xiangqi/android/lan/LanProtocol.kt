package com.xiangqi.android.lan

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side

sealed interface LanMessage {
    data class Hello(val playerName: String, val protocolVersion: Int = LanProtocol.PROTOCOL_VERSION) : LanMessage
    data class Welcome(
        val hostName: String,
        val hostSide: Side,
        val initialFen: String = Board.INITIAL_FEN
    ) : LanMessage
    data class MoveMsg(val from: Int, val to: Int, val plyIndex: Int) : LanMessage
    data class UndoRequest(val targetPlyCount: Int) : LanMessage
    data class UndoResponse(val accepted: Boolean, val targetPlyCount: Int) : LanMessage
    data object DrawOffer : LanMessage
    data class DrawResponse(val accepted: Boolean) : LanMessage
    data object Resign : LanMessage
    data class RematchRequest(val swapSides: Boolean) : LanMessage
    data class RematchResponse(val accepted: Boolean, val hostSide: Side) : LanMessage
    data object Leave : LanMessage
    data object Ping : LanMessage
    data object Pong : LanMessage
}

data class DiscoveredLanRoom(
    val roomId: String,
    val hostName: String,
    val hostIp: String,
    val tcpPort: Int,
    val hostSide: Side,
    val lastSeenMs: Long
)

object LanProtocol {
    const val DISCOVERY_UDP_PORT = 19823
    const val DEFAULT_TCP_PORT = 19824
    const val PROTOCOL_VERSION = 1
    const val DISCOVER_PROBE = "XIANGQI_DISCOVER"

    private const val BEACON_PREFIX = "BEACON"

    fun encode(msg: LanMessage): String = when (msg) {
        is LanMessage.Hello -> "HELLO|${escape(msg.playerName)}|${msg.protocolVersion}"
        is LanMessage.Welcome -> "WELCOME|${escape(msg.hostName)}|${msg.hostSide.name}|${escape(msg.initialFen)}"
        is LanMessage.MoveMsg -> "MOVE|${msg.from}|${msg.to}|${msg.plyIndex}"
        is LanMessage.UndoRequest -> "UNDO_REQ|${msg.targetPlyCount}"
        is LanMessage.UndoResponse -> "UNDO_RES|${msg.accepted}|${msg.targetPlyCount}"
        LanMessage.DrawOffer -> "DRAW_OFFER"
        is LanMessage.DrawResponse -> "DRAW_RES|${msg.accepted}"
        LanMessage.Resign -> "RESIGN"
        is LanMessage.RematchRequest -> "REMATCH_REQ|${msg.swapSides}"
        is LanMessage.RematchResponse -> "REMATCH_RES|${msg.accepted}|${msg.hostSide.name}"
        LanMessage.Leave -> "LEAVE"
        LanMessage.Ping -> "PING"
        LanMessage.Pong -> "PONG"
    }

    fun decode(rawLine: String): LanMessage? {
        val line = rawLine.trimEnd('\r', '\n')
        if (line.isEmpty()) return null
        val parts = splitAndUnescape(line) ?: return null
        if (parts.isEmpty()) return null

        return when (parts[0]) {
            "HELLO" -> {
                if (parts.size != 3) return null
                val ver = parts[2].toIntOrNull() ?: return null
                LanMessage.Hello(parts[1], ver)
            }
            "WELCOME" -> {
                if (parts.size != 4) return null
                val side = parseSide(parts[2]) ?: return null
                val fen = parts[3].ifBlank { Board.INITIAL_FEN }
                LanMessage.Welcome(parts[1], side, fen)
            }
            "MOVE" -> {
                if (parts.size != 4) return null
                val from = parts[1].toIntOrNull() ?: return null
                val to = parts[2].toIntOrNull() ?: return null
                val ply = parts[3].toIntOrNull() ?: return null
                if (from !in 0 until Move.BOARD_SIZE || to !in 0 until Move.BOARD_SIZE || ply < 0) return null
                LanMessage.MoveMsg(from, to, ply)
            }
            "UNDO_REQ" -> {
                if (parts.size != 2) return null
                val target = parts[1].toIntOrNull() ?: return null
                if (target < 0) return null
                LanMessage.UndoRequest(target)
            }
            "UNDO_RES" -> {
                if (parts.size != 3) return null
                val accepted = parseBooleanStrict(parts[1]) ?: return null
                val target = parts[2].toIntOrNull() ?: return null
                if (target < 0) return null
                LanMessage.UndoResponse(accepted, target)
            }
            "DRAW_OFFER" -> if (parts.size == 1) LanMessage.DrawOffer else null
            "DRAW_RES" -> {
                if (parts.size != 2) return null
                val accepted = parseBooleanStrict(parts[1]) ?: return null
                LanMessage.DrawResponse(accepted)
            }
            "RESIGN" -> if (parts.size == 1) LanMessage.Resign else null
            "REMATCH_REQ" -> {
                if (parts.size != 2) return null
                val swap = parseBooleanStrict(parts[1]) ?: return null
                LanMessage.RematchRequest(swap)
            }
            "REMATCH_RES" -> {
                if (parts.size != 3) return null
                val accepted = parseBooleanStrict(parts[1]) ?: return null
                val hostSide = parseSide(parts[2]) ?: return null
                LanMessage.RematchResponse(accepted, hostSide)
            }
            "LEAVE" -> if (parts.size == 1) LanMessage.Leave else null
            "PING" -> if (parts.size == 1) LanMessage.Ping else null
            "PONG" -> if (parts.size == 1) LanMessage.Pong else null
            else -> null
        }
    }

    fun encodeBeacon(
        roomId: String,
        hostName: String,
        hostSide: Side,
        tcpPort: Int
    ): String {
        return "$BEACON_PREFIX|$PROTOCOL_VERSION|${escape(roomId)}|${escape(hostName)}|${hostSide.name}|$tcpPort"
    }

    fun decodeBeacon(payload: String, senderIp: String, nowMs: Long): DiscoveredLanRoom? {
        val parts = splitAndUnescape(payload.trimEnd('\r', '\n')) ?: return null
        if (parts.size != 6 || parts[0] != BEACON_PREFIX) return null
        val version = parts[1].toIntOrNull() ?: return null
        if (version != PROTOCOL_VERSION) return null
        val roomId = parts[2]
        if (roomId.isBlank()) return null
        val hostName = parts[3].ifBlank { "棋友" }
        val hostSide = parseSide(parts[4]) ?: return null
        val tcpPort = parts[5].toIntOrNull() ?: return null
        if (tcpPort !in 1..65535) return null
        if (senderIp.isBlank()) return null

        return DiscoveredLanRoom(
            roomId = roomId,
            hostName = hostName,
            hostIp = senderIp,
            tcpPort = tcpPort,
            hostSide = hostSide,
            lastSeenMs = nowMs
        )
    }

    private fun parseSide(raw: String): Side? = when (raw) {
        "RED" -> Side.RED
        "BLACK" -> Side.BLACK
        else -> null
    }

    private fun parseBooleanStrict(raw: String): Boolean? = when (raw) {
        "true" -> true
        "false" -> false
        else -> null
    }

    private fun escape(value: String): String {
        if (value.isEmpty()) return ""
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '|' -> sb.append("\\|")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun splitAndUnescape(line: String): List<String>? {
        val result = ArrayList<String>(6)
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '\\' -> {
                    if (i + 1 >= line.length) return null
                    when (line[i + 1]) {
                        '\\' -> current.append('\\')
                        '|' -> current.append('|')
                        'n' -> current.append('\n')
                        'r' -> current.append('\r')
                        else -> return null
                    }
                    i += 2
                }
                ch == '|' -> {
                    result.add(current.toString())
                    current.setLength(0)
                    i++
                }
                else -> {
                    current.append(ch)
                    i++
                }
            }
        }
        result.add(current.toString())
        return result
    }
}
