package com.xiangqi.android.engine

import kotlin.random.Random

object OpeningBook {
    private data class BookEntry(
        val fromRow: Int,
        val fromCol: Int,
        val toRow: Int,
        val toCol: Int,
        val weight: Int
    )

    private val book: Map<String, List<BookEntry>> = mapOf(
        // Initial Red opening choices: 炮二平五, 炮八平五, 兵七进一, 相三进五, 马二进三
        "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR w" to listOf(
            BookEntry(7, 7, 7, 4, 40), // 炮二平五
            BookEntry(7, 1, 7, 4, 25), // 炮八平五
            BookEntry(6, 2, 5, 2, 15), // 兵七进一 (仙人指路)
            BookEntry(9, 6, 7, 4, 12), // 相三进五 (飞相局)
            BookEntry(9, 7, 7, 6, 8)   // 马二进三 (起马局)
        ),
        // After Red 炮二平五: Black replies 屏风马 (马8进7), 顺炮 (炮8平5), 反宫马 (马2进3), 卒底炮
        "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C2C4/9/RNBAKABNR b" to listOf(
            BookEntry(0, 7, 2, 6, 45), // 马8进7
            BookEntry(0, 1, 2, 2, 25), // 马2进3
            BookEntry(2, 7, 2, 4, 18), // 炮8平5 (顺炮)
            BookEntry(2, 1, 2, 4, 12)  // 炮2平5 (列炮)
        ),
        // After Red 炮八平五: Black replies 马2进3, 马8进7, 炮2平5, 炮8平5
        "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/4C2C1/9/RNBAKABNR b" to listOf(
            BookEntry(0, 1, 2, 2, 45), // 马2进3
            BookEntry(0, 7, 2, 6, 25), // 马8进7
            BookEntry(2, 1, 2, 4, 18), // 炮2平5
            BookEntry(2, 7, 2, 4, 12)  // 炮8平5
        ),
        // After Red 炮二平五, Black 马8进7: Red 马二进三 or 马八进七
        "rnbakab1r/9/1c4nc1/p1p1p1p1p/9/9/P1P1P1P1P/1C2C4/9/RNBAKABNR w" to listOf(
            BookEntry(9, 7, 7, 6, 65), // 马二进三
            BookEntry(9, 1, 7, 2, 35)  // 马八进七
        ),
        // After Red 炮二平五, 马8进7, 马二进三: Black 卒7进1 or 车9平8
        "rnbakab1r/9/1c4nc1/p1p1p1p1p/9/9/P1P1P1P1P/1C2C1N2/9/RNBAKAB1R b" to listOf(
            BookEntry(3, 6, 4, 6, 55), // 卒7进1
            BookEntry(0, 8, 0, 7, 45)  // 车9平8
        ),
        // After Red 仙人指路 (兵七进一): Black 卒底炮 (炮2平3) or 卒7进1 or 飞象
        "rnbakabnr/9/1c5c1/p1p1p1p1p/9/2P6/P3P1P1P/1C5C1/9/RNBAKABNR b" to listOf(
            BookEntry(2, 1, 2, 2, 45), // 炮2平3 (卒底炮)
            BookEntry(3, 6, 4, 6, 30), // 卒7进1 (对挺卒)
            BookEntry(0, 2, 2, 4, 25)  // 象3进5 (飞象)
        ),
        // After Red 飞相局 (相三进五): Black 过宫炮 or 左中炮 or 进卒
        "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C2B2C1/9/RNBAKA1NR b" to listOf(
            BookEntry(2, 1, 2, 4, 40), // 炮2平5
            BookEntry(2, 7, 2, 3, 30), // 炮8平4 (过宫炮)
            BookEntry(3, 2, 4, 2, 30)  // 卒3进1
        )
    )

    fun pickMove(board: Board, random: Random = Random.Default): Move? {
        val entries = book[board.positionKey()] ?: return null
        val legal = MoveGenerator.generateLegalMoves(board)
        val candidates = ArrayList<Pair<Move, Int>>(entries.size)
        var totalWeight = 0

        for (entry in entries) {
            val fromSq = Move.squareOf(entry.fromRow, entry.fromCol)
            val toSq = Move.squareOf(entry.toRow, entry.toCol)
            val matched = legal.firstOrNull { it.from == fromSq && it.to == toSq }
            if (matched != null) {
                candidates.add(matched to entry.weight)
                totalWeight += entry.weight
            }
        }
        if (candidates.isEmpty() || totalWeight <= 0) return null

        var roll = random.nextInt(totalWeight)
        for ((move, weight) in candidates) {
            roll -= weight
            if (roll < 0) return move
        }
        return candidates.first().first
    }
}
