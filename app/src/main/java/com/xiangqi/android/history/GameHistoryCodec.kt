package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode

object GameHistoryCodec {

    fun encode(entries: List<GameHistoryEntry>): String {
        if (entries.isEmpty()) return ""
        val sb = StringBuilder(entries.size * 128)
        for ((index, entry) in entries.withIndex()) {
            if (index > 0) sb.append('\n')
            val movesStr = entry.moves.joinToString(";") { "${it.from},${it.to}" }
            sb.append(escapeField(entry.id)).append('\t')
            sb.append(entry.timestampMs).append('\t')
            sb.append(entry.gameMode.name).append('\t')
            sb.append(entry.playerSide.name).append('\t')
            sb.append(entry.difficulty.name).append('\t')
            sb.append(entry.status.name).append('\t')
            sb.append(escapeField(entry.initialFen)).append('\t')
            sb.append(movesStr).append('\t')
            sb.append(escapeField(entry.openingSummary)).append('\t')
            sb.append(escapeField(entry.customTitle))
        }
        return sb.toString()
    }

    fun decode(raw: String): List<GameHistoryEntry> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<GameHistoryEntry>()
        for (line in raw.split('\n')) {
            if (line.isEmpty()) continue
            val entry = decodeLine(line)
            if (entry != null) {
                result.add(entry)
            }
        }
        return result
    }

    private fun decodeLine(line: String): GameHistoryEntry? {
        val fields = line.split('\t')
        if (fields.size != 10) return null

        val id = unescapeField(fields[0])
        if (id.isEmpty()) return null

        val timestampMs = fields[1].toLongOrNull() ?: return null
        val gameMode = runCatching { GameMode.valueOf(fields[2]) }.getOrNull() ?: return null
        val playerSide = runCatching { Side.valueOf(fields[3]) }.getOrNull() ?: return null
        val difficulty = runCatching { Difficulty.valueOf(fields[4]) }.getOrNull() ?: return null
        val status = runCatching { GameStatus.valueOf(fields[5]) }.getOrNull() ?: return null
        val initialFen = unescapeField(fields[6]).ifBlank { Board.INITIAL_FEN }

        val moves = parseMoves(fields[7]) ?: return null
        val openingSummary = unescapeField(fields[8])
        val customTitle = unescapeField(fields[9])

        return GameHistoryEntry(
            id = id,
            timestampMs = timestampMs,
            gameMode = gameMode,
            playerSide = playerSide,
            difficulty = difficulty,
            status = status,
            initialFen = initialFen,
            moves = moves,
            openingSummary = openingSummary,
            customTitle = customTitle
        )
    }

    private fun parseMoves(raw: String): List<Move>? {
        if (raw.isEmpty()) return emptyList()
        val tokens = raw.split(';')
        val moves = ArrayList<Move>(tokens.size)
        for (token in tokens) {
            val comma = token.indexOf(',')
            if (comma <= 0 || comma >= token.lastIndex) return null
            val from = token.substring(0, comma).toIntOrNull() ?: return null
            val to = token.substring(comma + 1).toIntOrNull() ?: return null
            if (from !in 0 until Move.BOARD_SIZE || to !in 0 until Move.BOARD_SIZE) return null
            moves.add(Move(from, to))
        }
        return moves
    }

    private fun escapeField(value: String): String {
        if (value.isEmpty()) return ""
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun unescapeField(value: String): String {
        if (value.isEmpty()) return ""
        val sb = StringBuilder(value.length)
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> {
                        sb.append('\\')
                        i += 2
                        continue
                    }
                    't' -> {
                        sb.append('\t')
                        i += 2
                        continue
                    }
                    'n' -> {
                        sb.append('\n')
                        i += 2
                        continue
                    }
                    'r' -> {
                        sb.append('\r')
                        i += 2
                        continue
                    }
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }
}
