package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.Evaluator
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameHistoryTest {

    @Test
    fun codecRoundTripsMultipleEntriesIncludingSpecialCharsAndCustomFen() {
        val entries = listOf(
            GameHistoryEntry(
                id = "game-1",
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
                customTitle = "大师对局\t重点\\复盘\n笔记"
            ),
            GameHistoryEntry(
                id = "game-2",
                timestampMs = 1797654000000L,
                gameMode = GameMode.TWO_PLAYER,
                playerSide = Side.BLACK,
                difficulty = Difficulty.MASTER,
                status = GameStatus.DRAW_REPETITION,
                initialFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1",
                moves = emptyList(),
                openingSummary = "残局实战 · 尚未落子",
                customTitle = ""
            )
        )

        val encoded = GameHistoryCodec.encode(entries)
        val decoded = GameHistoryCodec.decode(encoded)
        assertEquals(entries, decoded)
    }

    @Test
    fun codecSkipsCorruptedAndTruncatedLinesSafely() {
        val valid = GameHistoryEntry(
            id = "valid-id",
            timestampMs = 123456789L,
            gameMode = GameMode.VS_AI,
            playerSide = Side.BLACK,
            difficulty = Difficulty.NOVICE,
            status = GameStatus.BLACK_WIN_RESIGN,
            initialFen = Board.INITIAL_FEN,
            moves = listOf(Move(Move.squareOf(7, 7), Move.squareOf(7, 4))),
            openingSummary = "炮二平五"
        )
        val raw = buildString {
            appendLine("bad_short_line\t123")
            appendLine("bad_ts\tnot_a_number\tVS_AI\tRED\tCASUAL\tPLAYING\t${Board.INITIAL_FEN}\t\t\t")
            appendLine("bad_enum\t100\tUNKNOWN_MODE\tRED\tCASUAL\tPLAYING\t${Board.INITIAL_FEN}\t\t\t")
            appendLine("bad_move\t100\tVS_AI\tRED\tCASUAL\tPLAYING\t${Board.INITIAL_FEN}\t999,1\t\t")
            appendLine(GameHistoryCodec.encode(listOf(valid)))
            appendLine("")
        }

        val decoded = GameHistoryCodec.decode(raw)
        assertEquals(1, decoded.size)
        assertEquals(valid, decoded[0])
    }

    @Test
    fun buildReplayFramesProducesValidNotationsChecksAndCheckmateScore() {
        val customFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1"
        val moves = listOf(
            Move(Move.squareOf(3, 1), Move.squareOf(1, 2)), // 傌八进七 (将军)
            Move(Move.squareOf(0, 4), Move.squareOf(0, 5)), // 將5平6
            Move(Move.squareOf(7, 8), Move.squareOf(0, 8)), // 俥一进七 (将军)
            Move(Move.squareOf(0, 5), Move.squareOf(1, 5)), // 將6进1
            Move(Move.squareOf(8, 7), Move.squareOf(1, 7))  // 俥二进七 (绝杀)
        )
        val entry = GameHistoryEntry(
            id = "mate-replay",
            timestampMs = 1000L,
            gameMode = GameMode.VS_AI,
            playerSide = Side.RED,
            difficulty = Difficulty.CASUAL,
            status = GameStatus.RED_WIN_CHECKMATE,
            initialFen = customFen,
            moves = moves
        )

        val frames = buildReplayFrames(entry)
        assertEquals(moves.size + 1, frames.size)
        assertEquals(customFen, frames[0].fen)
        assertFalse(frames[0].isCheck)

        for (i in 1..moves.size) {
            assertNotNull("Notation missing at step $i", frames[i].notation)
            assertTrue("Notation blank at step $i", frames[i].notation!!.isNotBlank())
        }
        assertTrue(frames[1].isCheck)
        assertTrue(frames[3].isCheck)
        assertTrue(frames[5].isCheck)
        assertNotNull(frames[5].checkedKingSquare)
        assertEquals(Evaluator.MATE_SCORE, frames[5].redAdvantageCp)
    }

    @Test
    fun computeOpeningSummaryHandlesStandardCustomFenAndEmptyGames() {
        assertEquals("尚未落子", computeOpeningSummary(Board.INITIAL_FEN, emptyList()))

        val standardMoves = listOf(
            Move(Move.squareOf(7, 7), Move.squareOf(7, 4)),
            Move(Move.squareOf(0, 7), Move.squareOf(2, 6))
        )
        assertEquals("炮二平五 · 馬8进7", computeOpeningSummary(Board.INITIAL_FEN, standardMoves))

        val customFen = "3ak4/4a4/5p3/1N7/9/9/9/8R/r6R1/4K4 w - - 0 1"
        assertEquals("残局局面 · 尚未落子", computeOpeningSummary(customFen, emptyList()))
        assertEquals(
            "残局实战 · 共 1 步",
            computeOpeningSummary(customFen, listOf(Move(Move.squareOf(3, 1), Move.squareOf(1, 2))))
        )
    }
}
