package com.jonagram.tv.data

/**
 * Modelos de dominio de JonaGram.
 *
 * La capa de datos recibe mensajes heterogéneos (RawMessage) y los filtra
 * estrictamente para exponer únicamente VideoItem hacia la interfaz de usuario.
 */
enum class ChatKind {
    CHANNEL,
    GROUP,
    PRIVATE
}

enum class SortOrder {
    RECENT,
    ALPHABETICAL
}

/**
 * Representa cualquier mensaje crudo en el historial de un chat de Telegram.
 * Todo lo que no sea VideoMessage se descarta en el repositorio.
 */
sealed class RawMessage {
    abstract val id: Long
    abstract val timestampSec: Long

    data class TextMessage(
        override val id: Long,
        override val timestampSec: Long,
        val text: String
    ) : RawMessage()

    data class PhotoMessage(
        override val id: Long,
        override val timestampSec: Long,
        val caption: String,
        val imageUrl: String
    ) : RawMessage()

    data class AudioMessage(
        override val id: Long,
        override val timestampSec: Long,
        val title: String,
        val durationSec: Int
    ) : RawMessage()

    data class VoiceMessage(
        override val id: Long,
        override val timestampSec: Long,
        val durationSec: Int
    ) : RawMessage()

    data class StickerMessage(
        override val id: Long,
        override val timestampSec: Long,
        val emoji: String
    ) : RawMessage()

    data class DocumentMessage(
        override val id: Long,
        override val timestampSec: Long,
        val fileName: String,
        val mimeType: String
    ) : RawMessage()

    data class VideoMessage(
        override val id: Long,
        override val timestampSec: Long,
        val title: String,
        val fileName: String,
        val durationSec: Int,
        val fileSizeBytes: Long,
        val width: Int,
        val height: Int,
        val thumbnailUrl: String,
        val streamUrl: String
    ) : RawMessage()
}

data class TelegramChat(
    val id: Long,
    val title: String,
    val subtitle: String,
    val kind: ChatKind,
    val lastActivityEpochSec: Long,
    val videoCount: Int,
    val totalRawMessages: Int,
    val isPinned: Boolean = false,
    val mainOrder: Long = 0L,
    val avatarPath: String = ""
) {
    val isEmpty: Boolean get() = videoCount == 0
}

data class ChannelWithVideos(
    val chat: TelegramChat,
    val videos: List<VideoItem>
)

data class VideoItem(
    val id: Long,
    val chatId: Long,
    val chatTitle: String,
    val title: String,
    val fileName: String,
    val durationSec: Int,
    val fileSizeBytes: Long,
    val resolutionLabel: String,
    val thumbnailUrl: String,
    val streamUrl: String,
    val timestampSec: Long
)
