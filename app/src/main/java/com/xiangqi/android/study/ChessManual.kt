package com.xiangqi.android.study

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.Side

enum class ManualCategory(val displayName: String) {
    CLASSIC("经典古谱"),
    MODERN("近年新招")
}

data class ManualStep(
    val fromRow: Int,
    val fromCol: Int,
    val toRow: Int,
    val toCol: Int,
    val commentary: String
) {
    fun toMove(board: Board): Move {
        val from = Move.squareOf(fromRow, fromCol)
        val to = Move.squareOf(toRow, toCol)
        return Move(from, to, board.squares[to])
    }
}

data class ChessManual(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ManualCategory,
    val source: String,
    val era: String,
    val difficultyStars: Int,
    val summary: String,
    val practiceSide: Side,
    val initialFen: String = Board.INITIAL_FEN,
    val steps: List<ManualStep>
)
