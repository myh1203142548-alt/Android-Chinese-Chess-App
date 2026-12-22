package com.xiangqi.android.challenge

import android.content.Context

class ChallengeStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadStars(): Map<Int, Int> {
        val raw = prefs.getString(KEY_STAGE_STARS, "") ?: ""
        return ChallengeProgressCodec.decode(raw)
    }

    fun recordClear(stageNumber: Int, stars: Int): Map<Int, Int> {
        val clampedStars = stars.coerceIn(1, 3)
        val current = loadStars().toMutableMap()
        val existing = current[stageNumber] ?: 0
        if (clampedStars > existing) {
            current[stageNumber] = clampedStars
            prefs.edit().putString(KEY_STAGE_STARS, ChallengeProgressCodec.encode(current)).apply()
        }
        return current
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_challenge_prefs"
        private const val KEY_STAGE_STARS = "stage_stars_v1"
    }
}
