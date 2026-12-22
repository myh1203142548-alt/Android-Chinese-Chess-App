package com.xiangqi.android.engine

enum class Side {
    RED,
    BLACK;

    fun opposite(): Side = if (this == RED) BLACK else RED
}

enum class PieceType {
    KING,
    ADVISOR,
    ELEPHANT,
    HORSE,
    ROOK,
    CANNON,
    PAWN
}

object Piece {
    const val EMPTY = 0

    const val RED_KING = 1
    const val RED_ADVISOR = 2
    const val RED_ELEPHANT = 3
    const val RED_HORSE = 4
    const val RED_ROOK = 5
    const val RED_CANNON = 6
    const val RED_PAWN = 7

    const val BLACK_KING = -1
    const val BLACK_ADVISOR = -2
    const val BLACK_ELEPHANT = -3
    const val BLACK_HORSE = -4
    const val BLACK_ROOK = -5
    const val BLACK_CANNON = -6
    const val BLACK_PAWN = -7

    fun isRed(piece: Int): Boolean = piece > 0

    fun isBlack(piece: Int): Boolean = piece < 0

    fun isEmpty(piece: Int): Boolean = piece == EMPTY

    fun sideOf(piece: Int): Side? = when {
        piece > 0 -> Side.RED
        piece < 0 -> Side.BLACK
        else -> null
    }

    fun belongsTo(piece: Int, side: Side): Boolean = when (side) {
        Side.RED -> piece > 0
        Side.BLACK -> piece < 0
    }

    fun isEnemy(piece: Int, side: Side): Boolean = when (side) {
        Side.RED -> piece < 0
        Side.BLACK -> piece > 0
    }

    fun typeOf(piece: Int): PieceType? = when (kotlin.math.abs(piece)) {
        1 -> PieceType.KING
        2 -> PieceType.ADVISOR
        3 -> PieceType.ELEPHANT
        4 -> PieceType.HORSE
        5 -> PieceType.ROOK
        6 -> PieceType.CANNON
        7 -> PieceType.PAWN
        else -> null
    }

    fun makePiece(side: Side, type: PieceType): Int {
        val abs = when (type) {
            PieceType.KING -> 1
            PieceType.ADVISOR -> 2
            PieceType.ELEPHANT -> 3
            PieceType.HORSE -> 4
            PieceType.ROOK -> 5
            PieceType.CANNON -> 6
            PieceType.PAWN -> 7
        }
        return if (side == Side.RED) abs else -abs
    }

    fun displayChar(piece: Int): String = when (piece) {
        RED_KING -> "帥"
        RED_ADVISOR -> "仕"
        RED_ELEPHANT -> "相"
        RED_HORSE -> "傌"
        RED_ROOK -> "俥"
        RED_CANNON -> "炮"
        RED_PAWN -> "兵"
        BLACK_KING -> "將"
        BLACK_ADVISOR -> "士"
        BLACK_ELEPHANT -> "象"
        BLACK_HORSE -> "馬"
        BLACK_ROOK -> "車"
        BLACK_CANNON -> "砲"
        BLACK_PAWN -> "卒"
        else -> ""
    }

    fun fenChar(piece: Int): Char = when (piece) {
        RED_KING -> 'K'
        RED_ADVISOR -> 'A'
        RED_ELEPHANT -> 'B'
        RED_HORSE -> 'N'
        RED_ROOK -> 'R'
        RED_CANNON -> 'C'
        RED_PAWN -> 'P'
        BLACK_KING -> 'k'
        BLACK_ADVISOR -> 'a'
        BLACK_ELEPHANT -> 'b'
        BLACK_HORSE -> 'n'
        BLACK_ROOK -> 'r'
        BLACK_CANNON -> 'c'
        BLACK_PAWN -> 'p'
        else -> ' '
    }

    fun fromFenChar(ch: Char): Int = when (ch) {
        'K' -> RED_KING
        'A' -> RED_ADVISOR
        'B', 'E' -> RED_ELEPHANT
        'N', 'H' -> RED_HORSE
        'R' -> RED_ROOK
        'C' -> RED_CANNON
        'P' -> RED_PAWN
        'k' -> BLACK_KING
        'a' -> BLACK_ADVISOR
        'b', 'e' -> BLACK_ELEPHANT
        'n', 'h' -> BLACK_HORSE
        'r' -> BLACK_ROOK
        'c' -> BLACK_CANNON
        'p' -> BLACK_PAWN
        else -> EMPTY
    }

    /** Maps piece in [-7..7] excluding 0 to index [0..13] for Zobrist hashing. */
    fun zobristIndex(piece: Int): Int = if (piece > 0) piece - 1 else 7 + (-piece - 1)
}
