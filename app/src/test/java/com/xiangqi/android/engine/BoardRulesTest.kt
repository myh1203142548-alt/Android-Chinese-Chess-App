package com.xiangqi.android.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BoardRulesTest {

    @Test
    fun initialBoardHas32PiecesAndRoundTripsFen() {
        val board = Board.initial()
        val nonEmpty = board.squares.count { it != Piece.EMPTY }
        assertEquals(32, nonEmpty)
        assertEquals(Side.RED, board.sideToMove)
        assertEquals(Board.INITIAL_FEN, board.toFen())
        assertEquals(44, MoveGenerator.generateLegalMoves(board).size)
    }

    @Test
    fun horseHobblingBlocksLeggedDirectionsOnly() {
        // Red horse at (4,4), Red pawn blocking top leg (3,4) and right leg (4,5)
        val board = Board.fromFen("4k4/9/9/9/4P4/4NP3/9/9/9/4K4 w - - 0 1")
        // Wait: verify row numbers:
        // row 0: 4k4
        // row 4: 4P4 (3,4? No, index 4!) -> wait let's be exact:
        // row 0: 4k4, row 1:9, row 2:9, row 3:9, row 4:4P4, row 5:4NP3
        // Let's check: (5,4) has N, (4,4) has P (top leg), (5,5) has P (right leg).
        val horseSq = Move.squareOf(5, 4)
        val moves = MoveGenerator.generateLegalMovesFrom(board, horseSq).map { it.to }.toSet()

        // Top moves (3,3) and (3,5) blocked by (4,4)
        assertFalse(moves.contains(Move.squareOf(3, 3)))
        assertFalse(moves.contains(Move.squareOf(3, 5)))
        // Right moves (4,6) and (6,6) blocked by (5,5)
        assertFalse(moves.contains(Move.squareOf(4, 6)))
        assertFalse(moves.contains(Move.squareOf(6, 6)))
        // Left moves (4,2) and (6,2) and down moves (7,3) and (7,5) should be open
        assertTrue(moves.contains(Move.squareOf(4, 2)))
        assertTrue(moves.contains(Move.squareOf(6, 2)))
        assertTrue(moves.contains(Move.squareOf(7, 3)))
        assertTrue(moves.contains(Move.squareOf(7, 5)))
    }

    @Test
    fun elephantEyeBlockingAndRiverRestriction() {
        // Red elephant at (5,2): cannot cross river to row 3; (6,3) blocked by pawn -> cannot move to (7,4)
        val board = Board.fromFen("3k5/9/9/9/9/2B6/3P5/9/9/4K4 w - - 0 1")
        val eleSq = Move.squareOf(5, 2)
        val moves = MoveGenerator.generateLegalMovesFrom(board, eleSq).map { it.to }.toSet()

        // Cannot cross river
        assertFalse(moves.contains(Move.squareOf(3, 0)))
        assertFalse(moves.contains(Move.squareOf(3, 4)))
        // Blocked eye at (6,3) prevents (7,4)
        assertFalse(moves.contains(Move.squareOf(7, 4)))
        // Unblocked eye at (6,1) allows (7,0)
        assertTrue(moves.contains(Move.squareOf(7, 0)))
    }

    @Test
    fun cannonMovementAndSingleScreenCapture() {
        // Red cannon at (5,4), screens and targets on file 4 and rank 5
        // Row 0: 4k4 -> Black king at (0,4)
        // Row 2: 4p4 -> Black pawn at (2,4) (screen!)
        // Row 5: 4C1P1p -> Red cannon at (5,4), Red pawn at (5,6) (screen!), Black pawn at (5,8)
        val board = Board.fromFen("3k5/9/4p4/9/9/4C1P1p/9/9/9/4K4 w - - 0 1")
        val cannonSq = Move.squareOf(5, 4)
        val moves = MoveGenerator.generateLegalMovesFrom(board, cannonSq).map { it.to }.toSet()

        // Non-captures up to (3,4) and (4,4) allowed, cannot capture screen (2,4)
        assertTrue(moves.contains(Move.squareOf(4, 4)))
        assertTrue(moves.contains(Move.squareOf(3, 4)))
        assertFalse(moves.contains(Move.squareOf(2, 4)))
        // Empty squares past screen (1,4) and (0,4) cannot be entered without enemy
        assertFalse(moves.contains(Move.squareOf(1, 4)))
        assertFalse(moves.contains(Move.squareOf(0, 4)))
        // Along rank 5: can move to (5,5), skips screen (5,6), captures enemy (5,8)
        assertTrue(moves.contains(Move.squareOf(5, 5)))
        assertFalse(moves.contains(Move.squareOf(5, 6)))
        assertFalse(moves.contains(Move.squareOf(5, 7)))
        assertTrue(moves.contains(Move.squareOf(5, 8)))
    }

    @Test
    fun pawnRulesBeforeAndAfterRiver() {
        // Red pawn at (5,4) before river, another Red pawn at (4,4) across river
        val board = Board.fromFen("4k4/9/9/9/4P4/4P4/9/9/9/4K4 w - - 0 1")
        val beforeSq = Move.squareOf(5, 4)
        val beforeMoves = MoveGenerator.generateLegalMovesFrom(board, beforeSq).map { it.to }.toSet()
        assertTrue(beforeMoves.isEmpty()) // forward (4,4) occupied by friendly pawn, cannot move sideways/back

        val crossedSq = Move.squareOf(4, 4)
        val crossedMoves = MoveGenerator.generateLegalMovesFrom(board, crossedSq).map { it.to }.toSet()
        assertEquals(
            setOf(Move.squareOf(3, 4), Move.squareOf(4, 3), Move.squareOf(4, 5)),
            crossedMoves
        )
    }

    @Test
    fun flyingGeneralPreventsExposingKingsOnSameFile() {
        // Red king (9,4), Black king (0,4), only Red advisor at (8,4) between them
        val board = Board.fromFen("4k4/9/9/9/9/9/9/9/4A4/4K4 w - - 0 1")
        val advSq = Move.squareOf(8, 4)
        val moves = MoveGenerator.generateLegalMovesFrom(board, advSq)
        // Moving advisor off col 4 would expose kings facing each other
        assertTrue(moves.isEmpty())
    }

    @Test
    fun checkmateAndStalemateBothAwardWinToOpponent() {
        // Checkmate: Black king at (0,4) trapped by Red rook at (0,3) + Red king at (9,4)
        // Wait: Red rook at (1,4) protected by Red rook at (1,3) or Red pawn at (1,4)? Even simpler:
        // Black king at (0,3), Red king at (9,4), Red rook at (0,8) giving check along row 0, Red rook at (1,8) covering row 1!
        val mateBoard = Board.fromFen("3k4R/8R/9/9/9/9/9/9/9/4K4 b - - 0 1")
        assertTrue(mateBoard.isInCheck(Side.BLACK))
        assertEquals(GameStatus.RED_WIN_CHECKMATE, GameStatus.evaluate(mateBoard))

        // Stalemate (困毙): Black king at (0,3), Red king at (9,4), Red rook at (1,8) blocks row 1,
        // Red rook at (9,5) doesn't touch col 3 -> put Red rook at (9,2) and Red king at (9,4), Black king at (0,3) has no move and is NOT in check!
        val staleBoard = Board.fromFen("3k5/8R/9/9/9/9/9/9/9/2R1K4 b - - 0 1")
        assertFalse(staleBoard.isInCheck(Side.BLACK))
        assertEquals(GameStatus.RED_WIN_STALEMATE, GameStatus.evaluate(staleBoard))
    }

    @Test
    fun zobristHashRemainsConsistentAcrossMakeUnmake() {
        val board = Board.initial()
        val initialHash = board.zobristHash
        val moves = MoveGenerator.generateLegalMoves(board).take(8)
        for (m in moves) {
            board.makeMove(m)
            val reply = MoveGenerator.generateLegalMoves(board).first()
            board.makeMove(reply)
            board.unmakeMove()
            board.unmakeMove()
            assertEquals(initialHash, board.zobristHash)
            assertEquals(Board.INITIAL_FEN, board.toFen())
        }
    }

    @Test
    fun chineseNotationFormatsStandardMovesAndDisambiguation() {
        val board = Board.initial()
        // 炮二平五: (7,7) -> (7,4)
        val pao2ping5 = Move(Move.squareOf(7, 7), Move.squareOf(7, 4))
        assertEquals("炮二平五", Notation.format(board, pao2ping5))

        // 马八进七: (9,1) -> (7,2)
        val ma8jin7 = Move(Move.squareOf(9, 1), Move.squareOf(7, 2))
        assertEquals("傌八进七", Notation.format(board, ma8jin7))

        // Same-file Rooks disambiguation: Red rooks on col 0 at row 2 and row 7
        val sameFileBoard = Board.fromFen("4k4/9/R8/9/9/9/9/R8/9/4K4 w - - 0 1")
        val frontRookMove = Move(Move.squareOf(2, 0), Move.squareOf(1, 0))
        val backRookMove = Move(Move.squareOf(7, 0), Move.squareOf(6, 0))
        assertEquals("前俥进一", Notation.format(sameFileBoard, frontRookMove))
        assertEquals("后俥进一", Notation.format(sameFileBoard, backRookMove))
    }
}
