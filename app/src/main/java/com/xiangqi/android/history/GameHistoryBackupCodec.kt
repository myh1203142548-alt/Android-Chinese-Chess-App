package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

enum class HistoryImportMode {
    MERGE,
    REPLACE
}

data class DecodedHistoryBackup(
    val entries: List<GameHistoryEntry>,
    val skippedInvalidCount: Int,
    val exportedAtMs: Long?
)

data class HistoryImportPreview(
    val sourceLabel: String,
    val validEntries: List<GameHistoryEntry>,
    val skippedInvalidCount: Int,
    val newCount: Int,
    val updatedCount: Int,
    val duplicateCount: Int,
    val exportedAtMs: Long?
)

data class HistoryMergeResult(
    val mergedEntries: List<GameHistoryEntry>,
    val addedCount: Int,
    val updatedCount: Int,
    val duplicateCount: Int,
    val trimmedCount: Int
)

object GameHistoryBackupCodec {
    const val BACKUP_FORMAT = "xiangqi_history_backup"
    const val BACKUP_VERSION = 1
    const val CODE_PREFIX = "XQBAK1:"
    const val MAX_BACKUP_BYTES = 4 * 1024 * 1024

    fun encodeJson(
        entries: List<GameHistoryEntry>,
        exportedAtMs: Long,
        appVersion: String = "1.0.0"
    ): String {
        val sb = StringBuilder(entries.size * 256 + 160)
        sb.append("{\n")
        sb.append("  \"format\": \"").append(escapeJsonString(BACKUP_FORMAT)).append("\",\n")
        sb.append("  \"version\": ").append(BACKUP_VERSION).append(",\n")
        sb.append("  \"appVersion\": \"").append(escapeJsonString(appVersion)).append("\",\n")
        sb.append("  \"exportedAtMs\": ").append(exportedAtMs).append(",\n")
        sb.append("  \"entryCount\": ").append(entries.size).append(",\n")
        sb.append("  \"entries\": [")
        if (entries.isNotEmpty()) {
            sb.append('\n')
            entries.forEachIndexed { index, entry ->
                val movesStr = entry.moves.joinToString(";") { "${it.from},${it.to}" }
                sb.append("    {\n")
                sb.append("      \"id\": \"").append(escapeJsonString(entry.id)).append("\",\n")
                sb.append("      \"timestampMs\": ").append(entry.timestampMs).append(",\n")
                sb.append("      \"gameMode\": \"").append(entry.gameMode.name).append("\",\n")
                sb.append("      \"playerSide\": \"").append(entry.playerSide.name).append("\",\n")
                sb.append("      \"difficulty\": \"").append(entry.difficulty.name).append("\",\n")
                sb.append("      \"status\": \"").append(entry.status.name).append("\",\n")
                sb.append("      \"initialFen\": \"").append(escapeJsonString(entry.initialFen)).append("\",\n")
                sb.append("      \"moves\": \"").append(movesStr).append("\",\n")
                sb.append("      \"openingSummary\": \"").append(escapeJsonString(entry.openingSummary)).append("\",\n")
                sb.append("      \"customTitle\": \"").append(escapeJsonString(entry.customTitle)).append("\"\n")
                sb.append("    }")
                if (index < entries.lastIndex) sb.append(',')
                sb.append('\n')
            }
            sb.append("  ")
        }
        sb.append("]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun encodeBackupCode(
        entries: List<GameHistoryEntry>,
        exportedAtMs: Long,
        appVersion: String = "1.0.0"
    ): String {
        val jsonBytes = encodeJson(entries, exportedAtMs, appVersion).toByteArray(Charsets.UTF_8)
        val compressed = ByteArrayOutputStream()
        GZIPOutputStream(compressed).use { gzip ->
            gzip.write(jsonBytes)
        }
        return CODE_PREFIX + Base64Codec.encode(compressed.toByteArray())
    }

    fun decodeAny(raw: String): DecodedHistoryBackup? {
        val trimmed = raw.trim().removePrefix("\uFEFF")
        if (trimmed.isEmpty()) return null

        val codeStartIndex = trimmed.indexOf(CODE_PREFIX)
        if (codeStartIndex == 0 || (codeStartIndex > 0 && !trimmed.startsWith("{"))) {
            return decodeBackupCode(trimmed.substring(codeStartIndex))
        }

        if (trimmed.startsWith("{")) {
            return decodeJson(trimmed)
        }

        // Fallback compatibility with raw TSV history format (preserve trailing tabs for empty fields)
        val tsvEntries = GameHistoryCodec.decode(raw.removePrefix("\uFEFF").trim('\r', '\n'))
        if (tsvEntries.isEmpty()) return null
        val valid = ArrayList<GameHistoryEntry>(tsvEntries.size)
        var skipped = 0
        for (entry in tsvEntries) {
            if (isValidFen(entry.initialFen)) {
                valid.add(entry)
            } else {
                skipped++
            }
        }
        return if (valid.isEmpty()) null else DecodedHistoryBackup(
            entries = valid,
            skippedInvalidCount = skipped,
            exportedAtMs = null
        )
    }

    fun previewImport(
        existing: List<GameHistoryEntry>,
        decoded: DecodedHistoryBackup,
        sourceLabel: String
    ): HistoryImportPreview {
        val merged = mergeEntries(
            existing = existing,
            imported = decoded.entries,
            mode = HistoryImportMode.MERGE,
            maxEntries = Int.MAX_VALUE
        )
        return HistoryImportPreview(
            sourceLabel = sourceLabel,
            validEntries = decoded.entries,
            skippedInvalidCount = decoded.skippedInvalidCount,
            newCount = merged.addedCount,
            updatedCount = merged.updatedCount,
            duplicateCount = merged.duplicateCount,
            exportedAtMs = decoded.exportedAtMs
        )
    }

    fun mergeEntries(
        existing: List<GameHistoryEntry>,
        imported: List<GameHistoryEntry>,
        mode: HistoryImportMode,
        maxEntries: Int = GameHistoryStorage.MAX_ENTRIES
    ): HistoryMergeResult {
        var added = 0
        var updated = 0
        var duplicate = 0

        val resultMap = LinkedHashMap<String, GameHistoryEntry>()
        when (mode) {
            HistoryImportMode.MERGE -> {
                for (entry in existing) {
                    val prev = resultMap[entry.id]
                    if (prev == null || isPreferredOver(entry, prev)) {
                        resultMap[entry.id] = entry
                    }
                }
                for (entry in imported) {
                    val prev = resultMap[entry.id]
                    when {
                        prev == null -> {
                            resultMap[entry.id] = entry
                            added++
                        }
                        isPreferredOver(entry, prev) -> {
                            resultMap[entry.id] = entry
                            updated++
                        }
                        else -> duplicate++
                    }
                }
            }
            HistoryImportMode.REPLACE -> {
                for (entry in imported) {
                    val prev = resultMap[entry.id]
                    when {
                        prev == null -> {
                            resultMap[entry.id] = entry
                            added++
                        }
                        isPreferredOver(entry, prev) -> {
                            resultMap[entry.id] = entry
                            updated++
                        }
                        else -> duplicate++
                    }
                }
            }
        }

        val sorted = resultMap.values.sortedByDescending { it.timestampMs }
        val limit = maxEntries.coerceAtLeast(0)
        val trimmed = if (sorted.size > limit) sorted.take(limit) else sorted
        return HistoryMergeResult(
            mergedEntries = trimmed,
            addedCount = added,
            updatedCount = updated,
            duplicateCount = duplicate,
            trimmedCount = (sorted.size - trimmed.size).coerceAtLeast(0)
        )
    }

    private fun isPreferredOver(candidate: GameHistoryEntry, current: GameHistoryEntry): Boolean {
        if (candidate.moves.size != current.moves.size) {
            return candidate.moves.size > current.moves.size
        }
        if (candidate.status.isGameOver != current.status.isGameOver) {
            return candidate.status.isGameOver
        }
        if (candidate.timestampMs != current.timestampMs) {
            return candidate.timestampMs > current.timestampMs
        }
        return candidate.customTitle.isNotBlank() && current.customTitle.isBlank()
    }

    private fun decodeBackupCode(rawWithPrefix: String): DecodedHistoryBackup? {
        if (!rawWithPrefix.startsWith(CODE_PREFIX)) return null
        val payload = rawWithPrefix
            .removePrefix(CODE_PREFIX)
            .filterNot { it.isWhitespace() }
        if (payload.isEmpty()) return null

        val compressedBytes = Base64Codec.decode(payload) ?: return null
        val jsonText = runCatching {
            GZIPInputStream(ByteArrayInputStream(compressedBytes)).use { gzip ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(4096)
                var total = 0
                while (true) {
                    val read = gzip.read(buf)
                    if (read <= 0) break
                    total += read
                    if (total > MAX_BACKUP_BYTES) {
                        throw IllegalArgumentException("Backup payload exceeds maximum allowed size")
                    }
                    out.write(buf, 0, read)
                }
                out.toByteArray().toString(Charsets.UTF_8)
            }
        }.getOrNull() ?: return null

        return decodeJson(jsonText)
    }

    private fun decodeJson(rawJson: String): DecodedHistoryBackup? {
        if (rawJson.toByteArray(Charsets.UTF_8).size > MAX_BACKUP_BYTES) return null
        val root = JsonParser(rawJson).parse() as? Map<*, *> ?: return null
        val entriesNode = root["entries"] as? List<*> ?: return null

        val format = root["format"] as? String
        if (format != null && format != BACKUP_FORMAT) {
            return null
        }

        val exportedAtMs = (root["exportedAtMs"] as? Number)?.toLong()
        val validEntries = ArrayList<GameHistoryEntry>(entriesNode.size)
        var skippedInvalid = 0

        for (item in entriesNode) {
            val map = item as? Map<*, *>
            val parsed = if (map != null) parseEntryMap(map) else null
            if (parsed != null) {
                validEntries.add(parsed)
            } else {
                skippedInvalid++
            }
        }

        return DecodedHistoryBackup(
            entries = validEntries,
            skippedInvalidCount = skippedInvalid,
            exportedAtMs = exportedAtMs
        )
    }

    private fun parseEntryMap(map: Map<*, *>): GameHistoryEntry? {
        val id = (map["id"] as? String)?.takeIf { it.isNotBlank() } ?: return null
        val timestampMs = (map["timestampMs"] as? Number)?.toLong() ?: return null
        val gameMode = (map["gameMode"] as? String)
            ?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
            ?: return null
        val playerSide = (map["playerSide"] as? String)
            ?.let { runCatching { Side.valueOf(it) }.getOrNull() }
            ?: return null
        val difficulty = (map["difficulty"] as? String)
            ?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
            ?: return null
        val status = (map["status"] as? String)
            ?.let { runCatching { GameStatus.valueOf(it) }.getOrNull() }
            ?: return null
        val initialFen = (map["initialFen"] as? String)
            ?.takeIf { it.isNotBlank() }
            ?: Board.INITIAL_FEN
        if (!isValidFen(initialFen)) return null

        val movesRaw = map["moves"] as? String ?: ""
        val moves = parseMoves(movesRaw) ?: return null
        val openingSummary = map["openingSummary"] as? String ?: ""
        val customTitle = map["customTitle"] as? String ?: ""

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

    private fun isValidFen(fen: String): Boolean {
        return runCatching { Board.fromFen(fen) }.isSuccess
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

    private fun escapeJsonString(value: String): String {
        if (value.isEmpty()) return ""
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        sb.append("\\u")
                        sb.append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}

private object Base64Codec {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODE_TABLE = IntArray(128) { -1 }.apply {
        for (i in ALPHABET.indices) {
            this[ALPHABET[i].code] = i
        }
    }

    fun encode(bytes: ByteArray): String {
        if (bytes.isEmpty()) return ""
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(ALPHABET[(triple ushr 18) and 0x3F])
            sb.append(ALPHABET[(triple ushr 12) and 0x3F])
            sb.append(if (hasB1) ALPHABET[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) ALPHABET[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray? {
        if (input.isEmpty() || input.length % 4 != 0) return null
        var padding = 0
        if (input.endsWith("==")) padding = 2
        else if (input.endsWith("=")) padding = 1

        val outLen = (input.length / 4) * 3 - padding
        if (outLen < 0) return null
        val out = ByteArray(outLen)
        var outIndex = 0
        var i = 0
        while (i < input.length) {
            val c0 = decodeChar(input[i])
            val c1 = decodeChar(input[i + 1])
            val c2Char = input[i + 2]
            val c3Char = input[i + 3]
            if (c0 < 0 || c1 < 0) return null

            val isPad2 = c2Char == '='
            val isPad3 = c3Char == '='
            if (isPad2 && !isPad3) return null
            if ((isPad2 || isPad3) && i + 4 != input.length) return null

            val c2 = if (isPad2) 0 else decodeChar(c2Char)
            val c3 = if (isPad3) 0 else decodeChar(c3Char)
            if (c2 < 0 || c3 < 0) return null

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            if (outIndex < outLen) out[outIndex++] = ((triple ushr 16) and 0xFF).toByte()
            if (!isPad2 && outIndex < outLen) out[outIndex++] = ((triple ushr 8) and 0xFF).toByte()
            if (!isPad3 && outIndex < outLen) out[outIndex++] = (triple and 0xFF).toByte()
            i += 4
        }
        return out
    }

    private fun decodeChar(ch: Char): Int {
        val code = ch.code
        return if (code in 0..127) DECODE_TABLE[code] else -1
    }
}

private class JsonParser(private val text: String) {
    private var pos = 0

    fun parse(): Any? {
        skipWhitespace()
        val value = parseValue() ?: return null
        skipWhitespace()
        return if (pos == text.length) value else null
    }

    private fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= text.length) return null
        return when (text[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", nullLiteral)
            '-', in '0'..'9' -> parseNumber()
            else -> null
        }
    }

    private fun parseObject(): Map<String, Any?>? {
        pos++ // skip '{'
        val map = LinkedHashMap<String, Any?>()
        skipWhitespace()
        if (pos < text.length && text[pos] == '}') {
            pos++
            return map
        }
        while (pos < text.length) {
            skipWhitespace()
            if (pos >= text.length || text[pos] != '"') return null
            val key = parseString() ?: return null
            skipWhitespace()
            if (pos >= text.length || text[pos] != ':') return null
            pos++
            val rawValue = parseValue() ?: return null
            map[key] = if (rawValue === nullLiteral) null else rawValue
            skipWhitespace()
            if (pos >= text.length) return null
            when (text[pos]) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> return null
            }
        }
        return null
    }

    private fun parseArray(): List<Any?>? {
        pos++ // skip '['
        val list = ArrayList<Any?>()
        skipWhitespace()
        if (pos < text.length && text[pos] == ']') {
            pos++
            return list
        }
        while (pos < text.length) {
            val rawValue = parseValue() ?: return null
            list.add(if (rawValue === nullLiteral) null else rawValue)
            skipWhitespace()
            if (pos >= text.length) return null
            when (text[pos]) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> return null
            }
        }
        return null
    }

    private fun parseString(): String? {
        if (pos >= text.length || text[pos] != '"') return null
        pos++
        val sb = StringBuilder()
        while (pos < text.length) {
            val ch = text[pos++]
            when {
                ch == '"' -> return sb.toString()
                ch == '\\' -> {
                    if (pos >= text.length) return null
                    when (val esc = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > text.length) return null
                            val hex = text.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> return null
                    }
                }
                ch.code < 0x20 -> return null
                else -> sb.append(ch)
            }
        }
        return null
    }

    private fun parseNumber(): Number? {
        val start = pos
        if (text[pos] == '-') pos++
        if (pos >= text.length || text[pos] !in '0'..'9') return null
        if (text[pos] == '0') {
            pos++
        } else {
            while (pos < text.length && text[pos] in '0'..'9') pos++
        }
        var isFloating = false
        if (pos < text.length && text[pos] == '.') {
            isFloating = true
            pos++
            if (pos >= text.length || text[pos] !in '0'..'9') return null
            while (pos < text.length && text[pos] in '0'..'9') pos++
        }
        if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
            isFloating = true
            pos++
            if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
            if (pos >= text.length || text[pos] !in '0'..'9') return null
            while (pos < text.length && text[pos] in '0'..'9') pos++
        }
        val numStr = text.substring(start, pos)
        return if (isFloating) numStr.toDoubleOrNull() else numStr.toLongOrNull()
    }

    private fun parseLiteral(literal: String, result: Any): Any? {
        return if (text.startsWith(literal, pos)) {
            pos += literal.length
            result
        } else {
            null
        }
    }

    private fun skipWhitespace() {
        while (pos < text.length) {
            when (text[pos]) {
                ' ', '\t', '\r', '\n' -> pos++
                else -> return
            }
        }
    }

    private companion object {
        val nullLiteral = Any()
    }
}
