package com.jonagram.tv.data

import android.content.Context
import java.io.File

enum class SplashMediaType {
    DEFAULT,
    IMAGE,
    VIDEO
}

data class SplashMediaItem(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val type: SplashMediaType,
    val durationSec: Int,
    val thumbnailUrl: String,
    val title: String
)

data class SplashSelection(
    val chatId: Long,
    val messageId: Long,
    val type: SplashMediaType,
    val durationSec: Int,
    val localPath: String
)

/**
 * Almacena la selección local del fondo de la pantalla de carga.
 * Aislado completamente de las listas de chats y videos.
 */
object SplashBackgroundStore {
    private const val PREFS_NAME = "jonagram_splash_prefs"
    private const val KEY_CHAT_ID = "splash_chat_id"
    private const val KEY_MSG_ID = "splash_msg_id"
    private const val KEY_TYPE = "splash_type"
    private const val KEY_DURATION = "splash_duration"
    private const val KEY_LOCAL_PATH = "splash_local_path"

    fun saveSelection(
        context: Context,
        chatId: Long,
        messageId: Long,
        type: SplashMediaType,
        durationSec: Int,
        sourceFile: File
    ): Boolean {
        val dir = File(context.filesDir, "splash_custom").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val ext = if (type == SplashMediaType.VIDEO) "mp4" else "jpg"
        val destFile = File(dir, "custom_splash_${messageId}.$ext")
        return try {
            sourceFile.copyTo(destFile, overwrite = true)
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_CHAT_ID, chatId)
                .putLong(KEY_MSG_ID, messageId)
                .putString(KEY_TYPE, type.name)
                .putInt(KEY_DURATION, durationSec)
                .putString(KEY_LOCAL_PATH, destFile.absolutePath)
                .apply()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun getSelection(context: Context): SplashSelection {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val typeName = prefs.getString(KEY_TYPE, SplashMediaType.DEFAULT.name)
        val type = runCatching { SplashMediaType.valueOf(typeName ?: "") }
            .getOrDefault(SplashMediaType.DEFAULT)
        val path = prefs.getString(KEY_LOCAL_PATH, "").orEmpty()
        if (type != SplashMediaType.DEFAULT && (path.isBlank() || !File(path).exists())) {
            return SplashSelection(0L, 0L, SplashMediaType.DEFAULT, 0, "")
        }
        return SplashSelection(
            chatId = prefs.getLong(KEY_CHAT_ID, 0L),
            messageId = prefs.getLong(KEY_MSG_ID, 0L),
            type = type,
            durationSec = prefs.getInt(KEY_DURATION, 0),
            localPath = path
        )
    }

    fun resetToDefault(context: Context) {
        File(context.filesDir, "splash_custom").deleteRecursively()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }
}
