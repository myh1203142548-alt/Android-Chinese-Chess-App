package com.xiangqi.android.study

import android.content.Context

class StudyProgressStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMasteredIds(): Set<String> {
        return prefs.getStringSet(KEY_MASTERED, emptySet())?.toSet() ?: emptySet()
    }

    fun markMastered(manualId: String): Set<String> {
        val updated = loadMasteredIds().toMutableSet().apply { add(manualId) }
        prefs.edit().putStringSet(KEY_MASTERED, updated).apply()
        return updated
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_study_prefs"
        private const val KEY_MASTERED = "mastered_manual_ids"
    }
}
