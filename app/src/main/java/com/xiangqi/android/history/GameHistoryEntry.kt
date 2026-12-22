package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Difficulty
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Notation
import com.xiangqi.android.engine.Side
import com.xiangqi.android.game.GameMode

data class GameHistoryEntry(
    val id: String,
    val timestampMs: Long,
    val gameMode: GameMode,
    val playerSide: Side,
    val difficulty: Difficulty,
    val status: GameStatus,
    val initialFen: String = Board.INITIAL_FEN,
    val moves: List<Move>,
    val openingSummary: String = "",
    val customTitle: String = ""
)

fun computeOpeningSummary(initialFen: String, moves: List<Move>): String {
    if (moves.isEmpty()) {
        return if (initialFen != Board.INITIAL_FEN) "残局局面 · 尚未落子" else "尚未落子"
    }
    if (initialFen != Board.INITIAL_FEN) {
        return "残局实战 · 共 ${moves.size} 步"
    }

    val board = Board.initial()
    val notations = ArrayList<String>(4)
    val limit = minOf(4, moves.size)
    for (i in 0 until limit) {
        val target = moves[i]
        val matched = MoveGenerator.generateLegalMoves(board)
            .firstOrNull { it.from == target.from && it.to == target.to }
            ?: break
        notations.add(Notation.format(board, matched))
        board.makeMove(matched)
    }

    return if (notations.isNotEmpty()) {
        notations.joinToString(" · ")
    } else {
        "对局 · 共 ${moves.size} 步"
    }
}
