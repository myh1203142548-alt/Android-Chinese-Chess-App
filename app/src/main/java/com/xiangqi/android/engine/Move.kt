package com.xiangqi.android.engine

data class Move(
    val from: Int,
    val to: Int,
    val captured: Int = Piece.EMPTY
) {
    val fromRow: Int get() = rowOf(from)
    val fromCol: Int get() = colOf(from)
    val toRow: Int get() = rowOf(to)
    val toCol: Int get() = colOf(to)

    companion object {
        const val NUM_ROWS = 10
        const val NUM_COLS = 9
        const val BOARD_SIZE = 90

        fun rowOf(sq: Int): Int = sq / NUM_COLS
        fun colOf(sq: Int): Int = sq % NUM_COLS
        fun squareOf(row: Int, col: Int): Int = row * NUM_COLS + col
        fun inBounds(row: Int, col: Int): Boolean =
            row in 0 until NUM_ROWS && col in 0 until NUM_COLS
    }
}
