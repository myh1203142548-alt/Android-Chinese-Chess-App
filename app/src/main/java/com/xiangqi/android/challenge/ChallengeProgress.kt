package com.xiangqi.android.challenge

fun computeChallengeStars(undosUsed: Int, hintsUsed: Int): Int = when {
    undosUsed == 0 && hintsUsed == 0 -> 3
    undosUsed <= 1 && hintsUsed <= 1 -> 2
    else -> 1
}

fun highestUnlockedStage(starsByStage: Map<Int, Int>): Int {
    val maxCleared = starsByStage.keys.maxOrNull() ?: 0
    return (maxCleared + 1).coerceIn(1, ChallengeRepository.allStages.size)
}

fun isStageUnlocked(stageNumber: Int, starsByStage: Map<Int, Int>): Boolean {
    return stageNumber == 1 || (stageNumber - 1) in starsByStage
}

fun rankTitleForClearedCount(clearedCount: Int): String = when {
    clearedCount <= 0 -> "初学棋童"
    clearedCount <= 2 -> "业余入门"
    clearedCount <= 4 -> "棋坛新秀"
    clearedCount <= 6 -> "弈林好手"
    clearedCount <= 8 -> "地方名手"
    clearedCount == 9 -> "象棋大师"
    else -> "一代宗师"
}

object ChallengeProgressCodec {
    fun encode(stars: Map<Int, Int>): String {
        if (stars.isEmpty()) return ""
        return stars.entries
            .sortedBy { it.key }
            .joinToString(";") { "${it.key}:${it.value}" }
    }

    fun decode(raw: String): Map<Int, Int> {
        if (raw.isBlank()) return emptyMap()
        val maxStage = ChallengeRepository.allStages.size
        val result = LinkedHashMap<Int, Int>()
        for (token in raw.split(';')) {
            val colon = token.indexOf(':')
            if (colon <= 0 || colon >= token.lastIndex) continue
            val stage = token.substring(0, colon).toIntOrNull() ?: continue
            val stars = token.substring(colon + 1).toIntOrNull() ?: continue
            if (stage in 1..maxStage && stars in 1..3) {
                val existing = result[stage] ?: 0
                if (stars > existing) {
                    result[stage] = stars
                }
            }
        }
        return result
    }
}
