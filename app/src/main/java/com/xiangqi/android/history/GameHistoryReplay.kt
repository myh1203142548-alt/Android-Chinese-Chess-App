package com.xiangqi.android.history

import com.xiangqi.android.engine.Board
import com.xiangqi.android.engine.Evaluator
import com.xiangqi.android.engine.GameStatus
import com.xiangqi.android.engine.Move
import com.xiangqi.android.engine.MoveGenerator
import com.xiangqi.android.engine.Notation
import com.xiangqi.android.engine.Piece
import com.xiangqi.android.engine.Side

data class ReplayFrame(
    val stepIndex: Int,
    val squares: List<Int>,
    val sideToMove: Side,
    val lastMove: Move?,
    val lastMover: Side?,
    val notation: String?,
    val isCapture: Boolean,
    val isCheck: Boolean,
    val checkedKingSquare: Int?,
    val fen: String,
    val redAdvantageCp: Int
)

fun buildReplayFrames(entry: GameHistoryEntry): List<ReplayFrame> {
    val board = runCatching { Board.fromFen(entry.initialFen) }.getOrElse { Board.initial() }
    val frames = ArrayList<ReplayFrame>(entry.moves.size + 1)

    fun checkedKingSq(b: Board): Int? =
        if (b.isInCheck(b.sideToMove)) {
            if (b.sideToMove == Side.RED) b.redKingSq else b.blackKingSq
        } else null

    fun evaluateRedAdvantage(b: Board): Int {
        val status = GameStatus.evaluate(b)
        return when (status) {
            GameStatus.RED_WIN_CHECKMATE, GameStatus.RED_WIN_STALEMATE -> Evaluator.MATE_SCORE
            GameStatus.BLACK_WIN_CHECKMATE, GameStatus.BLACK_WIN_STALEMATE -> -Evaluator.MATE_SCORE
            else -> {
                val raw = Evaluator.evaluate(b)
                if (b.sideToMove == Side.RED) raw else -raw
            }
        }
    }

    frames.add(
        ReplayFrame(
            stepIndex = 0,
            squares = board.squares.toList(),
            sideToMove = board.sideToMove,
            lastMove = null,
            lastMover = null,
            notation = null,
            isCapture = false,
            isCheck = board.isInCheck(board.sideToMove),
            checkedKingSquare = checkedKingSq(board),
            fen = board.toFen(),
            redAdvantageCp = evaluateRedAdvantage(board)
        )
    )

    for ((idx, targetMove) in entry.moves.withIndex()) {
        val legal = MoveGenerator.generateLegalMoves(board)
        val matched = legal.firstOrNull { it.from == targetMove.from && it.to == targetMove.to }
            ?: break
        val mover = board.sideToMove
        val notation = Notation.format(board, matched)
        val isCapture = matched.captured != Piece.EMPTY
        board.makeMove(matched)
        val isCheck = board.isInCheck(board.sideToMove)

        frames.add(
            ReplayFrame(
                stepIndex = idx + 1,
                squares = board.squares.toList(),
                sideToMove = board.sideToMove,
                lastMove = matched,
                lastMover = mover,
                notation = notation,
                isCapture = isCapture,
                isCheck = isCheck,
                checkedKingSquare = checkedKingSq(board),
                fen = board.toFen(),
                redAdvantageCp = evaluateRedAdvantage(board)
            )
        )
    }

    return frames
}
