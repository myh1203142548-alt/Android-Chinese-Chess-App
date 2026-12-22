package com.xiangqi.android.engine

object MoveGenerator {
    private val ORTHO_DIRS = arrayOf(
        intArrayOf(-1, 0),
        intArrayOf(1, 0),
        intArrayOf(0, -1),
        intArrayOf(0, 1)
    )

    private val DIAG_DIRS = arrayOf(
        intArrayOf(-1, -1),
        intArrayOf(-1, 1),
        intArrayOf(1, -1),
        intArrayOf(1, 1)
    )

    // (dr, dc, legDr, legDc)
    private val HORSE_STEPS = arrayOf(
        intArrayOf(-2, -1, -1, 0),
        intArrayOf(-2, 1, -1, 0),
        intArrayOf(2, -1, 1, 0),
        intArrayOf(2, 1, 1, 0),
        intArrayOf(-1, -2, 0, -1),
        intArrayOf(1, -2, 0, -1),
        intArrayOf(-1, 2, 0, 1),
        intArrayOf(1, 2, 0, 1)
    )

    fun generateLegalMoves(board: Board): List<Move> {
        val pseudo = generatePseudoLegalMoves(board, capturesOnly = false)
        val legal = ArrayList<Move>(pseudo.size)
        val mover = board.sideToMove
        for (move in pseudo) {
            board.makeMove(move)
            if (!board.isInCheck(mover)) {
                legal.add(move)
            }
            board.unmakeMove()
        }
        return legal
    }

    fun generateLegalMovesFrom(board: Board, fromSq: Int): List<Move> {
        val piece = board.squares[fromSq]
        if (!Piece.belongsTo(piece, board.sideToMove)) return emptyList()
        val pseudo = ArrayList<Move>(18)
        generatePieceMoves(board, fromSq, piece, capturesOnly = false, out = pseudo)
        val legal = ArrayList<Move>(pseudo.size)
        val mover = board.sideToMove
        for (move in pseudo) {
            board.makeMove(move)
            if (!board.isInCheck(mover)) {
                legal.add(move)
            }
            board.unmakeMove()
        }
        return legal
    }

    fun generateCaptureMoves(board: Board): List<Move> {
        val pseudo = generatePseudoLegalMoves(board, capturesOnly = true)
        val legal = ArrayList<Move>(pseudo.size)
        val mover = board.sideToMove
        for (move in pseudo) {
            board.makeMove(move)
            if (!board.isInCheck(mover)) {
                legal.add(move)
            }
            board.unmakeMove()
        }
        return legal
    }

    fun hasAnyLegalMove(board: Board): Boolean {
        val pseudo = generatePseudoLegalMoves(board, capturesOnly = false)
        val mover = board.sideToMove
        for (move in pseudo) {
            board.makeMove(move)
            val safe = !board.isInCheck(mover)
            board.unmakeMove()
            if (safe) return true
        }
        return false
    }

    private fun generatePseudoLegalMoves(board: Board, capturesOnly: Boolean): ArrayList<Move> {
        val out = ArrayList<Move>(48)
        val side = board.sideToMove
        for (sq in 0 until Move.BOARD_SIZE) {
            val piece = board.squares[sq]
            if (Piece.belongsTo(piece, side)) {
                generatePieceMoves(board, sq, piece, capturesOnly, out)
            }
        }
        return out
    }

    private fun generatePieceMoves(
        board: Board,
        sq: Int,
        piece: Int,
        capturesOnly: Boolean,
        out: MutableList<Move>
    ) {
        val side = board.sideToMove
        val r = Move.rowOf(sq)
        val c = Move.colOf(sq)
        when (Piece.typeOf(piece)) {
            PieceType.KING -> {
                for (d in ORTHO_DIRS) {
                    val nr = r + d[0]
                    val nc = c + d[1]
                    if (inPalace(nr, nc, side)) {
                        addIfValid(board, sq, nr, nc, side, capturesOnly, out)
                    }
                }
            }

            PieceType.ADVISOR -> {
                for (d in DIAG_DIRS) {
                    val nr = r + d[0]
                    val nc = c + d[1]
                    if (inPalace(nr, nc, side)) {
                        addIfValid(board, sq, nr, nc, side, capturesOnly, out)
                    }
                }
            }

            PieceType.ELEPHANT -> {
                for (d in DIAG_DIRS) {
                    val nr = r + d[0] * 2
                    val nc = c + d[1] * 2
                    if (!Move.inBounds(nr, nc) || !onOwnSideOfRiver(nr, side)) continue
                    val eyeSq = Move.squareOf(r + d[0], c + d[1])
                    if (board.squares[eyeSq] == Piece.EMPTY) {
                        addIfValid(board, sq, nr, nc, side, capturesOnly, out)
                    }
                }
            }

            PieceType.HORSE -> {
                for (s in HORSE_STEPS) {
                    val nr = r + s[0]
                    val nc = c + s[1]
                    if (!Move.inBounds(nr, nc)) continue
                    val legSq = Move.squareOf(r + s[2], c + s[3])
                    if (board.squares[legSq] == Piece.EMPTY) {
                        addIfValid(board, sq, nr, nc, side, capturesOnly, out)
                    }
                }
            }

            PieceType.ROOK -> {
                for (d in ORTHO_DIRS) {
                    var nr = r + d[0]
                    var nc = c + d[1]
                    while (Move.inBounds(nr, nc)) {
                        val targetSq = Move.squareOf(nr, nc)
                        val targetPiece = board.squares[targetSq]
                        if (targetPiece == Piece.EMPTY) {
                            if (!capturesOnly) {
                                out.add(Move(sq, targetSq, Piece.EMPTY))
                            }
                        } else {
                            if (Piece.isEnemy(targetPiece, side)) {
                                out.add(Move(sq, targetSq, targetPiece))
                            }
                            break
                        }
                        nr += d[0]
                        nc += d[1]
                    }
                }
            }

            PieceType.CANNON -> {
                for (d in ORTHO_DIRS) {
                    var nr = r + d[0]
                    var nc = c + d[1]
                    var screenFound = false
                    while (Move.inBounds(nr, nc)) {
                        val targetSq = Move.squareOf(nr, nc)
                        val targetPiece = board.squares[targetSq]
                        if (!screenFound) {
                            if (targetPiece == Piece.EMPTY) {
                                if (!capturesOnly) {
                                    out.add(Move(sq, targetSq, Piece.EMPTY))
                                }
                            } else {
                                screenFound = true
                            }
                        } else {
                            if (targetPiece != Piece.EMPTY) {
                                if (Piece.isEnemy(targetPiece, side)) {
                                    out.add(Move(sq, targetSq, targetPiece))
                                }
                                break
                            }
                        }
                        nr += d[0]
                        nc += d[1]
                    }
                }
            }

            PieceType.PAWN -> {
                val forwardDr = if (side == Side.RED) -1 else 1
                val fr = r + forwardDr
                if (Move.inBounds(fr, c)) {
                    addIfValid(board, sq, fr, c, side, capturesOnly, out)
                }
                if (hasCrossedRiver(r, side)) {
                    if (Move.inBounds(r, c - 1)) {
                        addIfValid(board, sq, r, c - 1, side, capturesOnly, out)
                    }
                    if (Move.inBounds(r, c + 1)) {
                        addIfValid(board, sq, r, c + 1, side, capturesOnly, out)
                    }
                }
            }

            null -> Unit
        }
    }

    private fun addIfValid(
        board: Board,
        fromSq: Int,
        toRow: Int,
        toCol: Int,
        side: Side,
        capturesOnly: Boolean,
        out: MutableList<Move>
    ) {
        val toSq = Move.squareOf(toRow, toCol)
        val target = board.squares[toSq]
        if (target == Piece.EMPTY) {
            if (!capturesOnly) {
                out.add(Move(fromSq, toSq, Piece.EMPTY))
            }
        } else if (Piece.isEnemy(target, side)) {
            out.add(Move(fromSq, toSq, target))
        }
    }

    private fun inPalace(row: Int, col: Int, side: Side): Boolean {
        if (col !in 3..5) return false
        return if (side == Side.RED) row in 7..9 else row in 0..2
    }

    private fun onOwnSideOfRiver(row: Int, side: Side): Boolean =
        if (side == Side.RED) row >= 5 else row <= 4

    private fun hasCrossedRiver(row: Int, side: Side): Boolean =
        if (side == Side.RED) row <= 4 else row >= 5
}
