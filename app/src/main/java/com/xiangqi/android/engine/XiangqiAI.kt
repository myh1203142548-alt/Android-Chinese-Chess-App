package com.xiangqi.android.engine

import kotlin.math.abs
import kotlin.random.Random

enum class Difficulty(
    val displayName: String,
    val description: String,
    val maxDepth: Int,
    val timeLimitMs: Long,
    val noise: Int
) {
    NOVICE("入门", "适合新手，偶尔失误", 2, 250L, 35),
    CASUAL("进阶", "布局合理，攻守均衡", 3, 600L, 10),
    HARD("高手", "深算战术，步步紧逼", 5, 1500L, 0),
    MASTER("大师", "全力搜寻，棋力强劲", 6, 3000L, 0)
}

class XiangqiAI {
    private class SearchAbortedException : RuntimeException()

    companion object {
        private const val TT_SIZE = 1 shl 16 // 65,536 entries
        private const val TT_MASK = TT_SIZE - 1
        private const val TT_EXACT = 0
        private const val TT_LOWER = 1
        private const val TT_UPPER = 2
        private const val INF = 100000
        private const val MAX_PLY = 32
        private const val MAX_QUIESCENCE_DEPTH = 4
    }

    private val ttHash = LongArray(TT_SIZE)
    private val ttDepth = IntArray(TT_SIZE)
    private val ttScore = IntArray(TT_SIZE)
    private val ttFlag = ByteArray(TT_SIZE)
    private val ttMoveFrom = IntArray(TT_SIZE) { -1 }
    private val ttMoveTo = IntArray(TT_SIZE) { -1 }

    private val killerFrom = Array(MAX_PLY) { IntArray(2) { -1 } }
    private val killerTo = Array(MAX_PLY) { IntArray(2) { -1 } }
    private val historyTable = Array(Move.BOARD_SIZE) { IntArray(Move.BOARD_SIZE) }

    private var deadlineMs = 0L
    private var stopCheck: (() -> Boolean)? = null
    private var nodes = 0

    fun findBestMove(
        board: Board,
        difficulty: Difficulty,
        shouldStop: () -> Boolean = { false }
    ): Move? {
        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (legalMoves.isEmpty()) return null
        if (legalMoves.size == 1) return legalMoves[0]

        // Use opening book on early plies for CASUAL+ difficulties
        if (difficulty != Difficulty.NOVICE && board.moveCount < 8) {
            OpeningBook.pickMove(board)?.let { return it }
        }

        clearSearchTables()
        stopCheck = shouldStop
        deadlineMs = System.currentTimeMillis() + difficulty.timeLimitMs
        nodes = 0

        var bestMove = legalMoves[0]
        var bestScore = -INF

        val rootMoves = legalMoves.toMutableList()
        sortMoves(board, rootMoves, 0, -1, -1)

        // Iterative deepening
        for (depth in 1..difficulty.maxDepth) {
            if (isTimeUp()) break
            try {
                var currentBest = rootMoves[0]
                var currentBestScore = -INF
                var alpha = -INF
                val beta = INF

                val scoredMoves = ArrayList<Pair<Move, Int>>(rootMoves.size)
                for ((index, move) in rootMoves.withIndex()) {
                    board.makeMove(move)
                    val score = if (difficulty.noise > 0) {
                        val searchAlpha = if (currentBestScore == -INF) {
                            -INF
                        } else {
                            (currentBestScore - difficulty.noise - 1).coerceAtLeast(-INF)
                        }
                        -negamax(board, depth - 1, -beta, -searchAlpha, 1, allowExtension = true)
                    } else if (index == 0) {
                        -negamax(board, depth - 1, -beta, -alpha, 1, allowExtension = true)
                    } else {
                        var s = -negamax(board, depth - 1, -alpha - 1, -alpha, 1, allowExtension = true)
                        if (s > alpha && s < beta) {
                            s = -negamax(board, depth - 1, -beta, -alpha, 1, allowExtension = true)
                        }
                        s
                    }
                    board.unmakeMove()

                    scoredMoves.add(move to score)
                    if (score > currentBestScore) {
                        currentBestScore = score
                        currentBest = move
                    }
                    if (score > alpha) {
                        alpha = score
                    }
                }

                // Novice / Casual controlled randomness among top moves (never randomize away forced mate)
                if (difficulty.noise > 0 && currentBestScore < Evaluator.MATE_THRESHOLD && scoredMoves.size > 1) {
                    val threshold = currentBestScore - difficulty.noise
                    val pool = scoredMoves.filter { it.second >= threshold }
                    if (pool.isNotEmpty()) {
                        val chosen = pool[Random.nextInt(pool.size)]
                        bestMove = chosen.first
                        bestScore = chosen.second
                    } else {
                        bestMove = currentBest
                        bestScore = currentBestScore
                    }
                } else {
                    bestMove = currentBest
                    bestScore = currentBestScore
                }

                // Put best move first for the next iteration
                rootMoves.sortByDescending { m ->
                    if (m == currentBest) INF else scoredMoves.firstOrNull { it.first == m }?.second ?: -INF
                }

                if (bestScore > Evaluator.MATE_THRESHOLD) {
                    break
                }
            } catch (_: SearchAbortedException) {
                break
            }
        }

        return bestMove
    }

    private fun negamax(
        board: Board,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        ply: Int,
        allowExtension: Boolean
    ): Int {
        nodes++
        if ((nodes and 1023) == 0 && isTimeUp()) {
            throw SearchAbortedException()
        }

        if (ply >= MAX_PLY) {
            return Evaluator.evaluate(board)
        }

        // Repetition handling: discourage repeating if ahead, encourage if behind
        if (ply > 0 && board.repetitionCount() >= 3) {
            val staticEval = Evaluator.evaluate(board)
            return if (staticEval > 50) -80 else if (staticEval < -50) 80 else 0
        }

        if (board.halfMoveClock >= 120) {
            return 0
        }

        var alpha = alphaInit
        var beta = betaInit
        val hash = board.zobristHash
        val ttIndex = (hash and TT_MASK.toLong()).toInt()
        var ttFrom = -1
        var ttTo = -1

        if (ttHash[ttIndex] == hash) {
            ttFrom = ttMoveFrom[ttIndex]
            ttTo = ttMoveTo[ttIndex]
            if (ttDepth[ttIndex] >= depth) {
                val cached = adjustMateFromTT(ttScore[ttIndex], ply)
                when (ttFlag[ttIndex].toInt()) {
                    TT_EXACT -> return cached
                    TT_LOWER -> if (cached > alpha) alpha = cached
                    TT_UPPER -> if (cached < beta) beta = cached
                }
                if (alpha >= beta) return cached
            }
        }

        val inCheck = board.isInCheck(board.sideToMove)
        val effectiveDepth = if (inCheck && allowExtension && depth <= 1 && ply < MAX_PLY - 4) {
            depth + 1
        } else {
            depth
        }

        if (effectiveDepth <= 0) {
            return quiescence(board, alpha, beta, ply, 0)
        }

        val legalMoves = MoveGenerator.generateLegalMoves(board)
        if (legalMoves.isEmpty()) {
            // Checkmate or stalemate: both lose in Xiangqi
            return -Evaluator.MATE_SCORE + ply
        }

        val ordered = legalMoves.toMutableList()
        sortMoves(board, ordered, ply, ttFrom, ttTo)

        var bestScore = -INF
        var bestMoveFrom = ordered[0].from
        var bestMoveTo = ordered[0].to
        val origAlpha = alpha

        for ((idx, move) in ordered.withIndex()) {
            board.makeMove(move)
            val score = if (idx == 0) {
                -negamax(board, effectiveDepth - 1, -beta, -alpha, ply + 1, allowExtension)
            } else {
                var s = -negamax(board, effectiveDepth - 1, -alpha - 1, -alpha, ply + 1, allowExtension)
                if (s > alpha && s < beta) {
                    s = -negamax(board, effectiveDepth - 1, -beta, -alpha, ply + 1, allowExtension)
                }
                s
            }
            board.unmakeMove()

            if (score > bestScore) {
                bestScore = score
                bestMoveFrom = move.from
                bestMoveTo = move.to
            }
            if (score > alpha) {
                alpha = score
                if (alpha >= beta) {
                    if (move.captured == Piece.EMPTY && ply < MAX_PLY) {
                        recordKiller(ply, move)
                        historyTable[move.from][move.to] += effectiveDepth * effectiveDepth
                    }
                    break
                }
            }
        }

        val flag = when {
            bestScore <= origAlpha -> TT_UPPER
            bestScore >= beta -> TT_LOWER
            else -> TT_EXACT
        }
        storeTT(ttIndex, hash, effectiveDepth, adjustMateForTT(bestScore, ply), flag.toByte(), bestMoveFrom, bestMoveTo)
        return bestScore
    }

    private fun quiescence(
        board: Board,
        alphaInit: Int,
        beta: Int,
        ply: Int,
        qDepth: Int
    ): Int {
        nodes++
        if ((nodes and 1023) == 0 && isTimeUp()) {
            throw SearchAbortedException()
        }

        val standPat = Evaluator.evaluate(board)
        if (standPat >= beta) return beta
        var alpha = if (standPat > alphaInit) standPat else alphaInit
        if (qDepth >= MAX_QUIESCENCE_DEPTH || ply >= MAX_PLY) {
            return alpha
        }

        val captures = MoveGenerator.generateCaptureMoves(board)
        if (captures.isEmpty()) return alpha

        val ordered = captures.sortedByDescending { mvvLva(board.squares[it.from], it.captured) }
        for (move in ordered) {
            board.makeMove(move)
            val score = -quiescence(board, -beta, -alpha, ply + 1, qDepth + 1)
            board.unmakeMove()
            if (score >= beta) return beta
            if (score > alpha) alpha = score
        }
        return alpha
    }

    private fun sortMoves(
        board: Board,
        moves: MutableList<Move>,
        ply: Int,
        ttFrom: Int,
        ttTo: Int
    ) {
        val k0From = if (ply < MAX_PLY) killerFrom[ply][0] else -1
        val k0To = if (ply < MAX_PLY) killerTo[ply][0] else -1
        val k1From = if (ply < MAX_PLY) killerFrom[ply][1] else -1
        val k1To = if (ply < MAX_PLY) killerTo[ply][1] else -1

        moves.sortByDescending { move ->
            when {
                move.from == ttFrom && move.to == ttTo -> 1_000_000
                move.captured != Piece.EMPTY -> 500_000 + mvvLva(board.squares[move.from], move.captured)
                move.from == k0From && move.to == k0To -> 400_000
                move.from == k1From && move.to == k1To -> 300_000
                else -> historyTable[move.from][move.to].coerceAtMost(200_000)
            }
        }
    }

    private fun mvvLva(attacker: Int, victim: Int): Int {
        val victimVal = Evaluator.pieceBaseValue(victim)
        val attackerVal = Evaluator.pieceBaseValue(attacker)
        return victimVal * 10 - attackerVal / 10
    }

    private fun recordKiller(ply: Int, move: Move) {
        if (killerFrom[ply][0] != move.from || killerTo[ply][0] != move.to) {
            killerFrom[ply][1] = killerFrom[ply][0]
            killerTo[ply][1] = killerTo[ply][0]
            killerFrom[ply][0] = move.from
            killerTo[ply][0] = move.to
        }
    }

    private fun storeTT(
        index: Int,
        hash: Long,
        depth: Int,
        score: Int,
        flag: Byte,
        moveFrom: Int,
        moveTo: Int
    ) {
        ttHash[index] = hash
        ttDepth[index] = depth
        ttScore[index] = score
        ttFlag[index] = flag
        ttMoveFrom[index] = moveFrom
        ttMoveTo[index] = moveTo
    }

    private fun adjustMateForTT(score: Int, ply: Int): Int = when {
        score > Evaluator.MATE_THRESHOLD -> score + ply
        score < -Evaluator.MATE_THRESHOLD -> score - ply
        else -> score
    }

    private fun adjustMateFromTT(score: Int, ply: Int): Int = when {
        score > Evaluator.MATE_THRESHOLD -> score - ply
        score < -Evaluator.MATE_THRESHOLD -> score + ply
        else -> score
    }

    private fun isTimeUp(): Boolean {
        if (System.currentTimeMillis() >= deadlineMs) return true
        return stopCheck?.invoke() == true
    }

    private fun clearSearchTables() {
        for (i in 0 until MAX_PLY) {
            killerFrom[i][0] = -1
            killerFrom[i][1] = -1
            killerTo[i][0] = -1
            killerTo[i][1] = -1
        }
        for (i in 0 until Move.BOARD_SIZE) {
            historyTable[i].fill(0)
        }
    }
}
