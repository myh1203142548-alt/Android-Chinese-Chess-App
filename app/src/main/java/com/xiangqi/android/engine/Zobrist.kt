package com.xiangqi.android.engine

import kotlin.random.Random

object Zobrist {
    private val pieceKeys = LongArray(14 * Move.BOARD_SIZE)
    val blackToMoveKey: Long

    init {
        val rng = Random(20260401L)
        for (i in pieceKeys.indices) {
            pieceKeys[i] = rng.nextLong()
        }
        blackToMoveKey = rng.nextLong()
    }

    fun pieceKey(piece: Int, square: Int): Long {
        if (piece == Piece.EMPTY) return 0L
        val idx = Piece.zobristIndex(piece)
        return pieceKeys[idx * Move.BOARD_SIZE + square]
    }
}
