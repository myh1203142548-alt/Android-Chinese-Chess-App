package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameHistoryBackupTest {

    private val customFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1"

    private fun sampleEntries(): List<GameHistoryEntry> = listOf(
        GameHistoryEntry(
            id = "g-1",
            timestampMs = 1797654321000L,
            gameMode = GameMode.VS_AI,
            playerSide = Side.RED,
            difficulty = Difficulty.HARD,
            status = GameStatus.RED_WIN_CHECKMATE,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(
                Move(Move.squareOf(7, 7), Move.squareOf(7, 4)),
                Move(Move.squareOf(0, 7), Move.squareOf(2, 6))
            ),
            openingSummary = "炮二平五 · 馬8进7",
            customTitle = "大师\"复盘\"\\笔记\n第二行\t制表"
        ),
        GameHistoryEntry(
            id = "g-2",
            timestampMs = 1797654000000L,
            gameMode = GameMode.LAN_PVP,
            playerSide = Side.BLACK,
            difficulty = Difficulty.CASUAL,
            status = GameStatus.DRAW_AGREED,
            initialFen = customFen,
            moves = emptyList(),
            openingSummary = "残局实战 · 尚未落子",
            customTitle = "联机对战 · vs 老王"
        ),
        GameHistoryEntry(
            id = "g-3",
            timestampMs = 1797653000000L,
            gameMode = GameMode.TWO_PLAYER,
            playerSide = Side.RED,
            difficulty = Difficulty.MASTER,
            status = GameStatus.PLAYING,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(Move.squareOf(6, 0), Move.squareOf(5, 0))),
            openingSummary = "兵九进一",
            customTitle = ""
        )
    )

    @Test
    fun jsonRoundTripPreservesAllFieldsAndSpecialCharacters() {
        val entries = sampleEntries()
        val exportedAt = 1797655000000L
        val json = GameHistoryBackupCodec.encodeJson(entries, exportedAtMs = exportedAt, appVersion = "1.0.0")
        val decoded = GameHistoryBackupCodec.decodeAny(json)

        assertNotNull(decoded)
        assertEquals(0, decoded!!.skippedInvalidCount)
        assertEquals(exportedAt, decoded.exportedAtMs)
        assertEquals(entries, decoded.entries)
    }

    @Test
    fun jsonDecoderHandlesUnicodeEscapesAndSkipsCorruptedEntries() {
        val raw = """
            {
              "format": "xiangqi_history_backup",
              "version": 1,
              "exportedAtMs": 123456,
              "entries": [
                {
                  "id": "valid-unicode",
                  "timestampMs": 1000,
                  "gameMode": "VS_AI",
                  "playerSide": "RED",
                  "difficulty": "NOVICE",
                  "status": "RED_WIN_RESIGN",
                  "initialFen": "${Board.INITIAL_FEN}",
                  "moves": "70,67",
                  "openingSummary": "\u70ae\u4e8c\u5e73\u4e94",
                  "customTitle": "Unicode标题",
                  "extraUnknownField": true
                },
                {
                  "id": "bad-fen",
                  "timestampMs": 1001,
                  "gameMode": "VS_AI",
                  "playerSide": "RED",
                  "difficulty": "CASUAL",
                  "status": "PLAYING",
                  "initialFen": "invalid-fen-string",
                  "moves": ""
                },
                {
                  "id": "bad-move-range",
                  "timestampMs": 1002,
                  "gameMode": "VS_AI",
                  "playerSide": "RED",
                  "difficulty": "CASUAL",
                  "status": "PLAYING",
                  "initialFen": "${Board.INITIAL_FEN}",
                  "moves": "999,1"
                },
                {
                  "id": "bad-enum",
                  "timestampMs": 1003,
                  "gameMode": "UNKNOWN_MODE",
                  "playerSide": "RED",
                  "difficulty": "CASUAL",
                  "status": "PLAYING",
                  "initialFen": "${Board.INITIAL_FEN}",
                  "moves": ""
                },
                "not-an-object"
              ]
            }
        """.trimIndent()

        val decoded = GameHistoryBackupCodec.decodeAny(raw)
        assertNotNull(decoded)
        assertEquals(4, decoded!!.skippedInvalidCount)
        assertEquals(1, decoded.entries.size)
        assertEquals("valid-unicode", decoded.entries[0].id)
        assertEquals("炮二平五", decoded.entries[0].openingSummary)
        assertEquals("Unicode标题", decoded.entries[0].customTitle)
    }

    @Test
    fun backupCodeRoundTripToleratesInsertedWhitespace() {
        val entries = sampleEntries()
        val exportedAt = 1797655555000L
        val code = GameHistoryBackupCodec.encodeBackupCode(entries, exportedAtMs = exportedAt)
        assertTrue(code.startsWith(GameHistoryBackupCodec.CODE_PREFIX))

        // Simulate chat app wrapping long text with newlines and spaces
        val wrapped = "  " + code.chunked(40).joinToString("\n ") + "\n"
        val decoded = GameHistoryBackupCodec.decodeAny(wrapped)
        assertNotNull(decoded)
        assertEquals(0, decoded!!.skippedInvalidCount)
        assertEquals(exportedAt, decoded.exportedAtMs)
        assertEquals(entries, decoded.entries)
    }

    @Test
    fun decodeAnySupportsTsvFallbackAndRejectsGarbage() {
        val entries = sampleEntries()
        val tsv = GameHistoryCodec.encode(entries)
        val decoded = GameHistoryBackupCodec.decodeAny(tsv)
        assertNotNull(decoded)
        assertEquals(entries, decoded!!.entries)
        assertNull(decoded.exportedAtMs)

        assertNull(GameHistoryBackupCodec.decodeAny(""))
        assertNull(GameHistoryBackupCodec.decodeAny("hello world"))
        assertNull(GameHistoryBackupCodec.decodeAny("XQBAK1:not-valid-base64!!!"))
        assertNull(GameHistoryBackupCodec.decodeAny("""{"format":"wrong_format","entries":[]}"""))
        assertNull(GameHistoryBackupCodec.decodeAny("""{"format":"xiangqi_history_backup"}"""))
    }

    @Test
    fun mergeEntriesDeduplicatesUpgradesAndTrimsByTimestamp() {
        val localIncomplete = GameHistoryEntry(
            id = "same-upgrade",
            timestampMs = 1000L,
            gameMode = GameMode.VS_AI,
            playerSide = Side.RED,
            difficulty = Difficulty.CASUAL,
            status = GameStatus.PLAYING,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(70, 67))
        )
        val localNewer = GameHistoryEntry(
            id = "same-keep-local",
            timestampMs = 5000L,
            gameMode = GameMode.VS_AI,
            playerSide = Side.RED,
            difficulty = Difficulty.HARD,
            status = GameStatus.RED_WIN_CHECKMATE,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(70, 67), Move(7, 24), Move(64, 46))
        )
        val existing = listOf(localIncomplete, localNewer)

        val importedUpgrade = localIncomplete.copy(
            timestampMs = 2000L,
            status = GameStatus.RED_WIN_RESIGN,
            moves = listOf(Move(70, 67), Move(7, 24))
        )
        val importedStale = localNewer.copy(
            timestampMs = 3000L,
            status = GameStatus.PLAYING,
            moves = listOf(Move(70, 67))
        )
        val importedBrandNew = GameHistoryEntry(
            id = "brand-new",
            timestampMs = 6000L,
            gameMode = GameMode.LAN_PVP,
            playerSide = Side.BLACK,
            difficulty = Difficulty.CASUAL,
            status = GameStatus.BLACK_WIN_CHECKMATE,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(70, 67))
        )
        val imported = listOf(importedUpgrade, importedStale, importedBrandNew)

        val preview = GameHistoryBackupCodec.previewImport(
            existing = existing,
            decoded = DecodedHistoryBackup(imported, skippedInvalidCount = 2, exportedAtMs = 9999L),
            sourceLabel = "测试备份"
        )
        assertEquals(1, preview.newCount)
        assertEquals(1, preview.updatedCount)
        assertEquals(1, preview.duplicateCount)
        assertEquals(2, preview.skippedInvalidCount)

        val merged = GameHistoryBackupCodec.mergeEntries(
            existing = existing,
            imported = imported,
            mode = HistoryImportMode.MERGE,
            maxEntries = 2
        )
        assertEquals(1, merged.addedCount)
        assertEquals(1, merged.updatedCount)
        assertEquals(1, merged.duplicateCount)
        assertEquals(1, merged.trimmedCount)
        assertEquals(listOf("brand-new", "same-keep-local"), merged.mergedEntries.map { it.id })
        assertEquals(GameStatus.RED_WIN_CHECKMATE, merged.mergedEntries[1].status)
    }

    @Test
    fun replaceModeOverwritesLocalAndDeduplicatesImportedEntries() {
        val existing = listOf(
            GameHistoryEntry(
                id = "old-only",
                timestampMs = 9000L,
                gameMode = GameMode.VS_AI,
                playerSide = Side.RED,
                difficulty = Difficulty.CASUAL,
                status = GameStatus.PLAYING,
                initialFen = Board.INITIAL_FEN,
                moves = emptyList()
            )
        )
        val dupShort = GameHistoryEntry(
            id = "dup",
            timestampMs = 1000L,
            gameMode = GameMode.TWO_PLAYER,
            playerSide = Side.RED,
            difficulty = Difficulty.CASUAL,
            status = GameStatus.PLAYING,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(70, 67))
        )
        val dupLong = dupShort.copy(
            timestampMs = 2000L,
            status = GameStatus.BLACK_WIN_RESIGN,
            moves = listOf(Move(70, 67), Move(7, 24))
        )

        val replaced = GameHistoryBackupCodec.mergeEntries(
            existing = existing,
            imported = listOf(dupShort, dupLong),
            mode = HistoryImportMode.REPLACE,
            maxEntries = GameHistoryStorage.MAX_ENTRIES
        )
        assertEquals(1, replaced.mergedEntries.size)
        assertEquals("dup", replaced.mergedEntries[0].id)
        assertEquals(2, replaced.mergedEntries[0].moves.size)
        assertEquals(GameStatus.BLACK_WIN_RESIGN, replaced.mergedEntries[0].status)
    }
}
