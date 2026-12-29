package com.jonagram.tv.data

import android.content.Context

/**
 * Persiste el progreso de reproducción de cada video en SharedPreferences
 * para reanudar automáticamente tras salir de la app o un corte de energía.
 */
object PlaybackProgressStore {
    private const val PREFS_NAME = "jonagram_playback_progress"
    private const val KEY_POS_PREFIX = "pos_"
    private const val KEY_DUR_PREFIX = "dur_"

    fun saveProgress(context: Context, videoId: Long, positionMs: Long, durationMs: Long) {
        if (videoId == 0L || positionMs < 3_000L) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (durationMs > 0 && positionMs >= (durationMs * 0.95).toLong()) {
            // Video prácticamente terminado: reinicia para la próxima vez
            prefs.edit()
                .remove(KEY_POS_PREFIX + videoId)
                .remove(KEY_DUR_PREFIX + videoId)
                .apply()
        } else {
            prefs.edit()
                .putLong(KEY_POS_PREFIX + videoId, positionMs)
                .putLong(KEY_DUR_PREFIX + videoId, durationMs)
                .apply()
        }
    }

    fun getSavedPosition(context: Context, videoId: Long): Long {
        if (videoId == 0L) return 0L
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_POS_PREFIX + videoId, 0L)
    }

    fun getSavedDuration(context: Context, videoId: Long): Long {
        if (videoId == 0L) return 0L
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong(KEY_DUR_PREFIX + videoId, 0L)
    }
}
