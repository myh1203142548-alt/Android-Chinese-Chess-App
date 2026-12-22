package com.xiangqi.android.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XiangqiAITest {

    @Test
    fun aiFindsForcedMateInOne() {
        // White-face King / Rook mate in 1:
        // Black king at (0,3), Red rook at (1,8) covers row 1, Red rook at (2,7) has unobstructed mate at (0,7)
        val board = Board.fromFen("3k5/8R/7R1/9/9/9/9/9/9/4K4 w - - 0 1")
        val ai = XiangqiAI()
        val move = ai.findBestMove(board, Difficulty.CASUAL)
        assertNotNull(move)

        board.makeMove(move!!)
        assertEquals(GameStatus.RED_WIN_CHECKMATE, GameStatus.evaluate(board))
    }

    @Test
    fun aiCapturesUndefendedEnemyRook() {
        // Black rook hanging at (5,4), Red rook at (5,0) can capture it cleanly
        val board = Board.fromFen("4k4/4a4/9/9/9/R3r4/9/9/4A4/4K4 w - - 0 1")
        val ai = XiangqiAI()
        val move = ai.findBestMove(board, Difficulty.CASUAL)
        assertNotNull(move)
        assertEquals(Move.squareOf(5, 0), move!!.from)
        assertEquals(Move.squareOf(5, 4), move.to)
    }

    @Test
    fun aiEscapesOrBlocksWhenInCheck() {
        // Red king at (9,4) is checked by Black rook at (5,4); Red advisor at (8,5) or king can resolve
        val board = Board.fromFen("4k4/9/9/9/9/4r4/9/9/5A3/4K4 w - - 0 1")
        assertTrue(board.isInCheck(Side.RED))

        val ai = XiangqiAI()
        val move = ai.findBestMove(board, Difficulty.CASUAL)
        assertNotNull(move)
        val legal = MoveGenerator.generateLegalMoves(board)
        assertTrue(legal.contains(move))

        board.makeMove(move!!)
        assertTrue(!board.isInCheck(Side.RED))
    }

    @Test
    fun aiReturnsLegalMovesWithinTimeBoundsAcrossAllDifficulties() {
        val ai = XiangqiAI()
        for (diff in Difficulty.entries) {
            val redBoard = Board.initial()
            val startRed = System.currentTimeMillis()
            val redMove = ai.findBestMove(redBoard, diff)
            val elapsedRed = System.currentTimeMillis() - startRed
            assertNotNull("Expected legal move for RED at $diff", redMove)
            assertTrue(MoveGenerator.generateLegalMoves(redBoard).contains(redMove))
            assertTrue("RED $diff exceeded reasonable time: ${elapsedRed}ms", elapsedRed < diff.timeLimitMs + 1000L)

            val blackBoard = Board.initial()
            blackBoard.makeMove(redMove!!)
            val startBlack = System.currentTimeMillis()
            val blackMove = ai.findBestMove(blackBoard, diff)
            val elapsedBlack = System.currentTimeMillis() - startBlack
            assertNotNull("Expected legal move for BLACK at $diff", blackMove)
            assertTrue(MoveGenerator.generateLegalMoves(blackBoard).contains(blackMove))
            assertTrue("BLACK $diff exceeded reasonable time: ${elapsedBlack}ms", elapsedBlack < diff.timeLimitMs + 1000L)
        }
    }
}
