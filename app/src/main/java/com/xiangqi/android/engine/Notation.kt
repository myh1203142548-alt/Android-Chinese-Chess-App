package com.xiangqi.android.engine

object Notation {
    private val RED_NUMERALS = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九")
    private val BLACK_NUMERALS = arrayOf("1", "2", "3", "4", "5", "6", "7", "8", "9")

    /**
     * Formats [move] in standard Chinese Xiangqi notation given the [board] BEFORE the move is applied.
     */
    fun format(board: Board, move: Move): String {
        val piece = board.squares[move.from]
        val side = Piece.sideOf(piece) ?: return ""
        val type = Piece.typeOf(piece) ?: return ""
        val name = Piece.displayChar(piece)

        val fromRow = move.fromRow
        val fromCol = move.fromCol
        val toRow = move.toRow
        val toCol = move.toCol

        // Check for same-type friendly pieces on the same file for 前/后/中 disambiguation
        val sameFileRows = ArrayList<Int>(5)
        for (r in 0 until Move.NUM_ROWS) {
            if (board.squares[Move.squareOf(r, fromCol)] == piece) {
                sameFileRows.add(r)
            }
        }

        val prefix: String
        val useFileInFirstPart: Boolean
        if (sameFileRows.size <= 1 || type == PieceType.ADVISOR || type == PieceType.ELEPHANT || type == PieceType.KING) {
            prefix = name
            useFileInFirstPart = true
        } else {
            // Order from front (towards enemy side) to back (own side)
            val ordered = if (side == Side.RED) sameFileRows.sorted() else sameFileRows.sortedDescending()
            val idx = ordered.indexOf(fromRow)
            val label = when {
                ordered.size == 2 -> if (idx == 0) "前" else "后"
                ordered.size == 3 -> when (idx) {
                    0 -> "前"
                    1 -> "中"
                    else -> "后"
                }
                else -> when (idx) {
                    0 -> "前"
                    ordered.lastIndex -> "后"
                    else -> RED_NUMERALS[idx]
                }
            }
            prefix = "$label$name"
            useFileInFirstPart = false
        }

        val startFileStr = if (useFileInFirstPart) fileNumeral(fromCol, side) else ""

        val rowDelta = if (side == Side.RED) fromRow - toRow else toRow - fromRow
        val action = when {
            rowDelta > 0 -> "进"
            rowDelta < 0 -> "退"
            else -> "平"
        }

        val targetStr = when {
            action == "平" -> fileNumeral(toCol, side)
            type == PieceType.HORSE || type == PieceType.ELEPHANT || type == PieceType.ADVISOR ->
                fileNumeral(toCol, side)
            else -> stepNumeral(kotlin.math.abs(rowDelta), side)
        }

        return "$prefix$startFileStr$action$targetStr"
    }

    private fun fileNumeral(col: Int, side: Side): String {
        val index = if (side == Side.RED) 8 - col else col
        return if (side == Side.RED) RED_NUMERALS[index] else BLACK_NUMERALS[index]
    }

    private fun stepNumeral(steps: Int, side: Side): String {
        val idx = (steps - 1).coerceIn(0, 8)
        return if (side == Side.RED) RED_NUMERALS[idx] else BLACK_NUMERALS[idx]
    }
}
