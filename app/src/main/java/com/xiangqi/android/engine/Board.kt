package com.xiangqi.android.engine

class Board private constructor() {
    val squares = IntArray(Move.BOARD_SIZE)
    var sideToMove: Side = Side.RED
        private set
    var zobristHash: Long = 0L
        private set
    var halfMoveClock: Int = 0
        private set
    var redKingSq: Int = -1
        private set
    var blackKingSq: Int = -1
        private set

    private data class MoveUndo(
        val move: Move,
        val prevHalfMoveClock: Int,
        val prevHash: Long
    )

    private val history = ArrayList<MoveUndo>(128)
    private val positionCounts = HashMap<Long, Int>(256)

    val moveCount: Int get() = history.size

    fun makeMove(move: Move) {
        val moving = squares[move.from]
        val captured = squares[move.to]
        history.add(MoveUndo(move.copy(captured = captured), halfMoveClock, zobristHash))

        var hash = zobristHash
        hash = hash xor Zobrist.pieceKey(moving, move.from)
        if (captured != Piece.EMPTY) {
            hash = hash xor Zobrist.pieceKey(captured, move.to)
        }
        hash = hash xor Zobrist.pieceKey(moving, move.to)
        hash = hash xor Zobrist.blackToMoveKey

        squares[move.from] = Piece.EMPTY
        squares[move.to] = moving

        if (moving == Piece.RED_KING) {
            redKingSq = move.to
        } else if (moving == Piece.BLACK_KING) {
            blackKingSq = move.to
        }

        halfMoveClock = if (captured != Piece.EMPTY) 0 else halfMoveClock + 1
        sideToMove = sideToMove.opposite()
        zobristHash = hash
        positionCounts[hash] = (positionCounts[hash] ?: 0) + 1
    }

    fun unmakeMove(): Move? {
        if (history.isEmpty()) return null
        val currentHash = zobristHash
        val count = positionCounts[currentHash] ?: 0
        if (count <= 1) {
            positionCounts.remove(currentHash)
        } else {
            positionCounts[currentHash] = count - 1
        }

        val undo = history.removeAt(history.size - 1)
        val move = undo.move
        val moving = squares[move.to]

        squares[move.from] = moving
        squares[move.to] = move.captured

        if (moving == Piece.RED_KING) {
            redKingSq = move.from
        } else if (moving == Piece.BLACK_KING) {
            blackKingSq = move.from
        }

        sideToMove = sideToMove.opposite()
        halfMoveClock = undo.prevHalfMoveClock
        zobristHash = undo.prevHash
        return move
    }

    fun repetitionCount(hash: Long = zobristHash): Int = positionCounts[hash] ?: 0

    fun isKingsFacing(): Boolean {
        if (redKingSq < 0 || blackKingSq < 0) return false
        val redCol = Move.colOf(redKingSq)
        val blackCol = Move.colOf(blackKingSq)
        if (redCol != blackCol) return false
        val startRow = Move.rowOf(blackKingSq) + 1
        val endRow = Move.rowOf(redKingSq)
        for (r in startRow until endRow) {
            if (squares[Move.squareOf(r, redCol)] != Piece.EMPTY) {
                return false
            }
        }
        return true
    }

    fun isInCheck(side: Side): Boolean {
        val kingSq = if (side == Side.RED) redKingSq else blackKingSq
        if (kingSq < 0) return false
        if (isKingsFacing()) return true

        val kr = Move.rowOf(kingSq)
        val kc = Move.colOf(kingSq)
        val enemyRook = Piece.makePiece(side.opposite(), PieceType.ROOK)
        val enemyCannon = Piece.makePiece(side.opposite(), PieceType.CANNON)
        val enemyHorse = Piece.makePiece(side.opposite(), PieceType.HORSE)
        val enemyPawn = Piece.makePiece(side.opposite(), PieceType.PAWN)

        // Orthogonal rays for Rook and Cannon
        for (dir in ORTHO_DIRS) {
            val dr = dir[0]
            val dc = dir[1]
            var r = kr + dr
            var c = kc + dc
            var screenSeen = false
            while (Move.inBounds(r, c)) {
                val p = squares[Move.squareOf(r, c)]
                if (p != Piece.EMPTY) {
                    if (!screenSeen) {
                        if (p == enemyRook) return true
                        screenSeen = true
                    } else {
                        if (p == enemyCannon) return true
                        break
                    }
                }
                r += dr
                c += dc
            }
        }

        // Knight attacks (with leg check at the knight's own leg position)
        for (jump in KNIGHT_JUMPS) {
            val nr = kr + jump[0]
            val nc = kc + jump[1]
            if (!Move.inBounds(nr, nc)) continue
            if (squares[Move.squareOf(nr, nc)] == enemyHorse) {
                val legR = kr + jump[2]
                val legC = kc + jump[3]
                if (squares[Move.squareOf(legR, legC)] == Piece.EMPTY) {
                    return true
                }
            }
        }

        // Pawn attacks
        val forwardFromEnemyRow = if (side == Side.RED) kr - 1 else kr + 1
        if (Move.inBounds(forwardFromEnemyRow, kc) &&
            squares[Move.squareOf(forwardFromEnemyRow, kc)] == enemyPawn
        ) {
            return true
        }
        if (Move.inBounds(kr, kc - 1) && squares[Move.squareOf(kr, kc - 1)] == enemyPawn) {
            return true
        }
        if (Move.inBounds(kr, kc + 1) && squares[Move.squareOf(kr, kc + 1)] == enemyPawn) {
            return true
        }

        return false
    }

    fun hasInsufficientMaterial(): Boolean {
        for (p in squares) {
            when (kotlin.math.abs(p)) {
                Piece.RED_ROOK,
                Piece.RED_CANNON,
                Piece.RED_HORSE,
                Piece.RED_PAWN -> return false
            }
        }
        return true
    }

    fun toFen(): String {
        val sb = StringBuilder(96)
        for (r in 0 until Move.NUM_ROWS) {
            var emptyRun = 0
            for (c in 0 until Move.NUM_COLS) {
                val p = squares[Move.squareOf(r, c)]
                if (p == Piece.EMPTY) {
                    emptyRun++
                } else {
                    if (emptyRun > 0) {
                        sb.append(emptyRun)
                        emptyRun = 0
                    }
                    sb.append(Piece.fenChar(p))
                }
            }
            if (emptyRun > 0) sb.append(emptyRun)
            if (r < Move.NUM_ROWS - 1) sb.append('/')
        }
        sb.append(if (sideToMove == Side.RED) " w" else " b")
        sb.append(" - - ")
        sb.append(halfMoveClock)
        sb.append(' ')
        sb.append((history.size / 2) + 1)
        return sb.toString()
    }

    /** Board-only FEN key without move counters, used for opening book lookups. */
    fun positionKey(): String {
        val sb = StringBuilder(80)
        for (r in 0 until Move.NUM_ROWS) {
            var emptyRun = 0
            for (c in 0 until Move.NUM_COLS) {
                val p = squares[Move.squareOf(r, c)]
                if (p == Piece.EMPTY) {
                    emptyRun++
                } else {
                    if (emptyRun > 0) {
                        sb.append(emptyRun)
                        emptyRun = 0
                    }
                    sb.append(Piece.fenChar(p))
                }
            }
            if (emptyRun > 0) sb.append(emptyRun)
            if (r < Move.NUM_ROWS - 1) sb.append('/')
        }
        sb.append(if (sideToMove == Side.RED) " w" else " b")
        return sb.toString()
    }

    fun copy(): Board {
        val clone = Board()
        squares.copyInto(clone.squares)
        clone.sideToMove = sideToMove
        clone.zobristHash = zobristHash
        clone.halfMoveClock = halfMoveClock
        clone.redKingSq = redKingSq
        clone.blackKingSq = blackKingSq
        clone.history.addAll(history)
        clone.positionCounts.putAll(positionCounts)
        return clone
    }

    fun moveHistoryList(): List<Move> = history.map { it.move }

    private fun recomputeState() {
        var hash = 0L
        redKingSq = -1
        blackKingSq = -1
        for (sq in 0 until Move.BOARD_SIZE) {
            val p = squares[sq]
            if (p != Piece.EMPTY) {
                hash = hash xor Zobrist.pieceKey(p, sq)
                if (p == Piece.RED_KING) redKingSq = sq
                else if (p == Piece.BLACK_KING) blackKingSq = sq
            }
        }
        if (sideToMove == Side.BLACK) {
            hash = hash xor Zobrist.blackToMoveKey
        }
        zobristHash = hash
        positionCounts.clear()
        positionCounts[hash] = 1
    }

    companion object {
        const val INITIAL_FEN =
            "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w - - 0 1"

        private val ORTHO_DIRS = arrayOf(
            intArrayOf(-1, 0),
            intArrayOf(1, 0),
            intArrayOf(0, -1),
            intArrayOf(0, 1)
        )

        // (drToKnight, dcToKnight, drToLeg, dcToLeg) relative to king
        private val KNIGHT_JUMPS = arrayOf(
            intArrayOf(-2, -1, -1, -1),
            intArrayOf(-2, 1, -1, 1),
            intArrayOf(2, -1, 1, -1),
            intArrayOf(2, 1, 1, 1),
            intArrayOf(-1, -2, -1, -1),
            intArrayOf(1, -2, 1, -1),
            intArrayOf(-1, 2, -1, 1),
            intArrayOf(1, 2, 1, 1)
        )

        fun initial(): Board = fromFen(INITIAL_FEN)

        fun fromFen(fen: String): Board {
            val board = Board()
            val parts = fen.trim().split(Regex("\\s+"))
            require(parts.isNotEmpty()) { "Empty FEN" }
            val rows = parts[0].split('/')
            require(rows.size == Move.NUM_ROWS) { "Invalid FEN row count: ${rows.size}" }

            for (r in 0 until Move.NUM_ROWS) {
                var c = 0
                for (ch in rows[r]) {
                    if (ch in '1'..'9') {
                        c += (ch - '0')
                    } else {
                        require(c < Move.NUM_COLS) { "FEN row $r overflow" }
                        val piece = Piece.fromFenChar(ch)
                        require(piece != Piece.EMPTY) { "Unknown FEN piece char: $ch" }
                        board.squares[Move.squareOf(r, c)] = piece
                        c++
                    }
                }
                require(c == Move.NUM_COLS) { "FEN row $r length $c != 9" }
            }

            board.sideToMove = if (parts.size > 1 && (parts[1] == "b" || parts[1] == "B")) {
                Side.BLACK
            } else {
                Side.RED
            }
            board.halfMoveClock = parts.getOrNull(4)?.toIntOrNull() ?: 0
            board.recomputeState()
            return board
        }
    }
}
