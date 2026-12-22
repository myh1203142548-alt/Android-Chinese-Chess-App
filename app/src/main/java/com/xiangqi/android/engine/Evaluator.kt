package com.xiangqi.android.engine

object Evaluator {
    const val MATE_SCORE = 30000
    const val MATE_THRESHOLD = 28000

    private const val KING_VAL = 10000
    private const val ROOK_VAL = 900
    private const val CANNON_VAL = 450
    private const val HORSE_VAL = 400
    private const val ADVISOR_VAL = 200
    private const val ELEPHANT_VAL = 200
    private const val PAWN_VAL = 100

    fun pieceBaseValue(piece: Int): Int = when (kotlin.math.abs(piece)) {
        Piece.RED_KING -> KING_VAL
        Piece.RED_ROOK -> ROOK_VAL
        Piece.RED_CANNON -> CANNON_VAL
        Piece.RED_HORSE -> HORSE_VAL
        Piece.RED_ADVISOR -> ADVISOR_VAL
        Piece.RED_ELEPHANT -> ELEPHANT_VAL
        Piece.RED_PAWN -> PAWN_VAL
        else -> 0
    }

    // All PSTs are from RED perspective (row 0 = top/enemy back rank, row 9 = bottom/Red back rank)
    private val KING_PST = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, -10, -12, -10, 0, 0, 0,
        0, 0, 0, -4, 0, -4, 0, 0, 0,
        0, 0, 0, 6, 12, 6, 0, 0, 0
    )

    private val ADVISOR_PST = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 12, 0, 12, 0, 0, 0,
        0, 0, 0, 0, 24, 0, 0, 0, 0,
        0, 0, 0, 16, 0, 16, 0, 0, 0
    )

    private val ELEPHANT_PST = intArrayOf(
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 12, 0, 0, 0, 12, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        14, 0, 0, 0, 26, 0, 0, 0, 14,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 18, 0, 0, 0, 18, 0, 0
    )

    private val HORSE_PST = intArrayOf(
        4, 8, 16, 12, 4, 12, 16, 8, 4,
        8, 16, 26, 22, 16, 22, 26, 16, 8,
        12, 24, 34, 38, 32, 38, 34, 24, 12,
        10, 22, 30, 32, 36, 32, 30, 22, 10,
        8, 20, 26, 30, 28, 30, 26, 20, 8,
        6, 18, 22, 24, 20, 24, 22, 18, 6,
        4, 12, 18, 18, 16, 18, 18, 12, 4,
        2, 10, 14, 14, 10, 14, 14, 10, 2,
        0, 4, 8, 10, 4, 10, 8, 4, 0,
        -6, 4, 2, 0, -4, 0, 2, 4, -6
    )

    private val ROOK_PST = intArrayOf(
        14, 18, 16, 22, 14, 22, 16, 18, 14,
        16, 24, 22, 28, 22, 28, 22, 24, 16,
        14, 20, 20, 24, 20, 24, 20, 20, 14,
        14, 18, 18, 24, 20, 24, 18, 18, 14,
        12, 18, 16, 22, 20, 22, 16, 18, 12,
        10, 16, 14, 20, 18, 20, 14, 16, 10,
        8, 12, 12, 16, 12, 16, 12, 12, 8,
        6, 10, 10, 14, 10, 14, 10, 10, 6,
        6, 12, 10, 16, 8, 16, 10, 12, 6,
        -4, 8, 6, 14, 4, 14, 6, 8, -4
    )

    private val CANNON_PST = intArrayOf(
        6, 4, 0, -8, -10, -8, 0, 4, 6,
        2, 2, 0, -4, -6, -4, 0, 2, 2,
        4, 4, 4, 2, 8, 2, 4, 4, 4,
        0, 2, 4, 6, 12, 6, 4, 2, 0,
        0, 2, 6, 8, 14, 8, 6, 2, 0,
        -2, 0, 4, 6, 10, 6, 4, 0, -2,
        0, 0, 2, 4, 14, 4, 2, 0, 0,
        4, 6, 4, 6, 22, 6, 4, 6, 4,
        2, 4, 4, 4, 12, 4, 4, 4, 2,
        0, 0, 2, 4, 8, 4, 2, 0, 0
    )

    private val PAWN_PST = intArrayOf(
        8, 12, 16, 22, 24, 22, 16, 12, 8,
        18, 28, 38, 48, 52, 48, 38, 28, 18,
        18, 30, 44, 56, 62, 56, 44, 30, 18,
        14, 26, 38, 46, 52, 46, 38, 26, 14,
        8, 18, 26, 34, 38, 34, 26, 18, 8,
        2, 0, 8, 0, 14, 0, 8, 0, 2,
        0, 0, -2, 0, 8, 0, -2, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0,
        0, 0, 0, 0, 0, 0, 0, 0, 0
    )

    /**
     * Evaluates [board] from the perspective of [board.sideToMove].
     */
    fun evaluate(board: Board): Int {
        var redScore = 0
        var blackScore = 0
        var totalPieces = 0

        var redAdvisors = 0
        var blackAdvisors = 0
        var redElephants = 0
        var blackElephants = 0

        for (sq in 0 until Move.BOARD_SIZE) {
            val piece = board.squares[sq]
            if (piece == Piece.EMPTY) continue
            totalPieces++
            val r = Move.rowOf(sq)
            val c = Move.colOf(sq)
            if (piece > 0) {
                val pstIdx = sq
                when (piece) {
                    Piece.RED_KING -> redScore += KING_VAL + KING_PST[pstIdx]
                    Piece.RED_ADVISOR -> {
                        redScore += ADVISOR_VAL + ADVISOR_PST[pstIdx]
                        redAdvisors++
                    }
                    Piece.RED_ELEPHANT -> {
                        redScore += ELEPHANT_VAL + ELEPHANT_PST[pstIdx]
                        redElephants++
                    }
                    Piece.RED_HORSE -> redScore += HORSE_VAL + HORSE_PST[pstIdx]
                    Piece.RED_ROOK -> redScore += ROOK_VAL + ROOK_PST[pstIdx]
                    Piece.RED_CANNON -> redScore += CANNON_VAL + CANNON_PST[pstIdx]
                    Piece.RED_PAWN -> redScore += PAWN_VAL + PAWN_PST[pstIdx]
                }
            } else {
                val mirrorSq = (9 - r) * 9 + c
                when (piece) {
                    Piece.BLACK_KING -> blackScore += KING_VAL + KING_PST[mirrorSq]
                    Piece.BLACK_ADVISOR -> {
                        blackScore += ADVISOR_VAL + ADVISOR_PST[mirrorSq]
                        blackAdvisors++
                    }
                    Piece.BLACK_ELEPHANT -> {
                        blackScore += ELEPHANT_VAL + ELEPHANT_PST[mirrorSq]
                        blackElephants++
                    }
                    Piece.BLACK_HORSE -> blackScore += HORSE_VAL + HORSE_PST[mirrorSq]
                    Piece.BLACK_ROOK -> blackScore += ROOK_VAL + ROOK_PST[mirrorSq]
                    Piece.BLACK_CANNON -> blackScore += CANNON_VAL + CANNON_PST[mirrorSq]
                    Piece.BLACK_PAWN -> blackScore += PAWN_VAL + PAWN_PST[mirrorSq]
                }
            }
        }

        // Linked defensive pair bonuses
        if (redAdvisors == 2) redScore += 22
        if (blackAdvisors == 2) blackScore += 22
        if (redElephants == 2) redScore += 18
        if (blackElephants == 2) blackScore += 18

        // Phase adjustment: cannons shine in crowded boards, horses in open endgames
        val phaseBonus = (totalPieces - 16) * 2
        for (sq in 0 until Move.BOARD_SIZE) {
            when (board.squares[sq]) {
                Piece.RED_CANNON -> redScore += phaseBonus
                Piece.BLACK_CANNON -> blackScore += phaseBonus
                Piece.RED_HORSE -> redScore -= phaseBonus
                Piece.BLACK_HORSE -> blackScore -= phaseBonus
            }
        }

        val net = redScore - blackScore
        return if (board.sideToMove == Side.RED) net else -net
    }
}
