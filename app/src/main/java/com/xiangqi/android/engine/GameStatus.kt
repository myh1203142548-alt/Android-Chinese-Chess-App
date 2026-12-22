package com.xiangqi.android.engine

enum class GameStatus {
    PLAYING,
    RED_WIN_CHECKMATE,
    BLACK_WIN_CHECKMATE,
    RED_WIN_STALEMATE,
    BLACK_WIN_STALEMATE,
    RED_WIN_RESIGN,
    BLACK_WIN_RESIGN,
    DRAW_REPETITION,
    DRAW_FIFTY_MOVE,
    DRAW_INSUFFICIENT_MATERIAL,
    DRAW_AGREED;

    val isGameOver: Boolean
        get() = this != PLAYING

    val winner: Side?
        get() = when (this) {
            RED_WIN_CHECKMATE, RED_WIN_STALEMATE, RED_WIN_RESIGN -> Side.RED
            BLACK_WIN_CHECKMATE, BLACK_WIN_STALEMATE, BLACK_WIN_RESIGN -> Side.BLACK
            else -> null
        }

    companion object {
        fun evaluate(board: Board): GameStatus {
            val sideToMove = board.sideToMove
            if (!MoveGenerator.hasAnyLegalMove(board)) {
                val inCheck = board.isInCheck(sideToMove)
                return if (sideToMove == Side.RED) {
                    if (inCheck) BLACK_WIN_CHECKMATE else BLACK_WIN_STALEMATE
                } else {
                    if (inCheck) RED_WIN_CHECKMATE else RED_WIN_STALEMATE
                }
            }
            if (board.repetitionCount() >= 3) {
                return DRAW_REPETITION
            }
            if (board.halfMoveClock >= 120) {
                return DRAW_FIFTY_MOVE
            }
            if (board.hasInsufficientMaterial()) {
                return DRAW_INSUFFICIENT_MATERIAL
            }
            return PLAYING
        }
    }
}
