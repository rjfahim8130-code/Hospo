package com.vixo.tv

import android.content.Context

object WatchHistoryManager {
    private const val PREFS = "vixo_progress"

    fun savePosition(context: Context, videoId: Long, positionMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putLong("pos_$videoId", positionMs).apply()
    }

    fun getPosition(context: Context, videoId: Long): Long {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("pos_$videoId", 0L)
    }

    fun getProgressPercent(context: Context, videoId: Long, durationMs: Long): Int {
        if (durationMs <= 0) return 0
        val pos = getPosition(context, videoId)
        return ((pos.toFloat() / durationMs) * 100).toInt().coerceIn(0, 100)
    }

    fun isPartiallyWatched(context: Context, videoId: Long, durationMs: Long): Boolean {
        val pos = getPosition(context, videoId)
        return pos > 5000 && pos < durationMs - 10000
    }

    fun clearPosition(context: Context, videoId: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove("pos_$videoId").apply()
    }
}