package com.xiangqi.android.history

import android.content.Context

class GameHistoryStorage(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<GameHistoryEntry> {
        val raw = prefs.getString(KEY_ENTRIES, "") ?: ""
        return GameHistoryCodec.decode(raw)
            .sortedByDescending { it.timestampMs }
            .take(MAX_ENTRIES)
    }

    fun upsert(entry: GameHistoryEntry): List<GameHistoryEntry> {
        val current = loadAll().filterNot { it.id == entry.id }.toMutableList()
        current.add(0, entry)
        val trimmed = current.sortedByDescending { it.timestampMs }.take(MAX_ENTRIES)
        saveAll(trimmed)
        return trimmed
    }

    fun delete(id: String): List<GameHistoryEntry> {
        val updated = loadAll().filterNot { it.id == id }
        saveAll(updated)
        return updated
    }

    fun clearAll(): List<GameHistoryEntry> {
        prefs.edit().remove(KEY_ENTRIES).apply()
        return emptyList()
    }

    fun replaceAll(entries: List<GameHistoryEntry>): List<GameHistoryEntry> {
        val normalized = entries
            .sortedByDescending { it.timestampMs }
            .take(MAX_ENTRIES)
        saveAll(normalized)
        return normalized
    }

    private fun saveAll(entries: List<GameHistoryEntry>) {
        prefs.edit().putString(KEY_ENTRIES, GameHistoryCodec.encode(entries)).apply()
    }

    companion object {
        private const val PREFS_NAME = "xiangqi_history_prefs"
        private const val KEY_ENTRIES = "entries_v1"
        const val MAX_ENTRIES = 200
    }
}
