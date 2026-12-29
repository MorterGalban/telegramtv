package com.jonagram.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repositorio de prueba (Mock) con chats que mezclan texto, fotos, audios,
 * notas de voz, stickers, documentos y videos en el origen simulado.
 *
 * Demuestra el filtrado estricto estilo TeleV: la UI jamás recibe mensajes
 * que no sean VideoMessage.
 */
class MockTelegramRepository : TelegramRepository {

    private data class RawChat(
        val id: Long,
        val title: String,
        val subtitle: String,
        val kind: ChatKind,
        val lastActivityEpochSec: Long,
        val messages: List<RawMessage>
    )

    private val rawChats: List<RawChat> = listOf(
        RawChat(
            id = 1001L,
            title = "Cine & Cortos HD",
            subtitle = "Canal de cortos animados 720p",
            kind = ChatKind.CHANNEL,
            lastActivityEpochSec = 1735420800L,
            messages = listOf(
                RawMessage.TextMessage(1, 1735410000L, "Bienvenidos al canal de cortos. Hoy subimos clásicos."),
                RawMessage.PhotoMessage(2, 1735411000L, "Poster oficial", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg"),
                RawMessage.StickerMessage(3, 1735412000L, "🍿"),
                RawMessage.VideoMessage(
                    id = 4,
                    timestampSec = 1735420800L,
                    title = "Big Buck Bunny (720p)",
                    fileName = "BigBuckBunny_720p.mp4",
                    durationSec = 596,
                    fileSizeBytes = 158_008_374L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
                ),
                RawMessage.VoiceMessage(5, 1735420900L, 18),
                RawMessage.VideoMessage(
                    id = 6,
                    timestampSec = 1735419000L,
                    title = "Elephants Dream",
                    fileName = "ElephantsDream_720p.mp4",
                    durationSec = 653,
                    fileSizeBytes = 169_512_000L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ElephantsDream.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4"
                )
            )
        ),
        RawChat(
            id = 1002L,
            title = "Demos Chromecast & TV",
            subtitle = "Clips rápidos para probar streaming",
            kind = ChatKind.CHANNEL,
            lastActivityEpochSec = 1735415000L,
            messages = listOf(
                RawMessage.TextMessage(10, 1735400000L, "Lista de pruebas de bitrate."),
                RawMessage.DocumentMessage(11, 1735401000L, "guia_bitrate.pdf", "application/pdf"),
                RawMessage.VideoMessage(
                    id = 12,
                    timestampSec = 1735415000L,
                    title = "For Bigger Blazes",
                    fileName = "ForBiggerBlazes.mp4",
                    durationSec = 15,
                    fileSizeBytes = 2_498_560L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"
                ),
                RawMessage.AudioMessage(13, 1735415100L, "Banda sonora.mp3", 184),
                RawMessage.VideoMessage(
                    id = 14,
                    timestampSec = 1735414000L,
                    title = "For Bigger Escapes",
                    fileName = "ForBiggerEscapes.mp4",
                    durationSec = 15,
                    fileSizeBytes = 2_299_000L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4"
                )
            )
        ),
        RawChat(
            id = 1003L,
            title = "Familia & Viajes",
            subtitle = "Grupo privado",
            kind = ChatKind.GROUP,
            lastActivityEpochSec = 1735409000L,
            messages = listOf(
                RawMessage.PhotoMessage(20, 1735405000L, "Foto playa", "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerFun.jpg"),
                RawMessage.TextMessage(21, 1735406000L, "¿A qué hora llegan?"),
                RawMessage.VoiceMessage(22, 1735407000L, 42),
                RawMessage.VideoMessage(
                    id = 23,
                    timestampSec = 1735409000L,
                    title = "For Bigger Fun (Clip Familiar)",
                    fileName = "ForBiggerFun.mp4",
                    durationSec = 60,
                    fileSizeBytes = 12_850_000L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerFun.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4"
                )
            )
        ),
        RawChat(
            id = 1004L,
            title = "Mensajes Guardados",
            subtitle = "Tus videos reenviados",
            kind = ChatKind.PRIVATE,
            lastActivityEpochSec = 1735398000L,
            messages = listOf(
                RawMessage.TextMessage(30, 1735390000L, "Recordatorio: comprar pilas para el control"),
                RawMessage.DocumentMessage(31, 1735391000L, "backup_lista.txt", "text/plain"),
                RawMessage.VideoMessage(
                    id = 32,
                    timestampSec = 1735398000L,
                    title = "Big Buck Bunny (Copia Rápida)",
                    fileName = "BBB_guardado.mp4",
                    durationSec = 596,
                    fileSizeBytes = 158_008_374L,
                    width = 1280,
                    height = 720,
                    thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/BigBuckBunny.jpg",
                    streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4"
                )
            )
        ),
        RawChat(
            id = 1005L,
            title = "Noticias Solo Texto",
            subtitle = "Chat sin videos (se oculta o marca vacío)",
            kind = ChatKind.CHANNEL,
            lastActivityEpochSec = 1735422000L,
            messages = listOf(
                RawMessage.TextMessage(40, 1735421000L, "Titular del día: actualización de sistema."),
                RawMessage.PhotoMessage(41, 1735421500L, "Captura", "https://example.com/photo.jpg"),
                RawMessage.StickerMessage(42, 1735421800L, "📰"),
                RawMessage.VoiceMessage(43, 1735422000L, 12),
                RawMessage.DocumentMessage(44, 1735422000L, "boletin.pdf", "application/pdf")
            )
        )
    )

    override suspend fun getChats(sortOrder: SortOrder, hideEmpty: Boolean): List<TelegramChat> =
        withContext(Dispatchers.Default) {
            val mapped = rawChats.map { raw ->
                val videoCount = raw.messages.count { it is RawMessage.VideoMessage }
                TelegramChat(
                    id = raw.id,
                    title = raw.title,
                    subtitle = raw.subtitle,
                    kind = raw.kind,
                    lastActivityEpochSec = raw.lastActivityEpochSec,
                    videoCount = videoCount,
                    totalRawMessages = raw.messages.size
                )
            }.let { list ->
                if (hideEmpty) list.filter { !it.isEmpty } else list
            }

            when (sortOrder) {
                SortOrder.RECENT -> mapped.sortedByDescending { it.lastActivityEpochSec }
                SortOrder.ALPHABETICAL -> mapped.sortedBy { it.title.lowercase() }
            }
        }

    override suspend fun getChatVideos(chatId: Long): List<VideoItem> =
        withContext(Dispatchers.Default) {
            val chat = rawChats.find { it.id == chatId } ?: return@withContext emptyList()
            // Filtrado estricto estilo TeleV: solo VideoMessage
            chat.messages
                .filterIsInstance<RawMessage.VideoMessage>()
                .sortedByDescending { it.timestampSec }
                .map { msg -> msg.toVideoItem(chat.id, chat.title) }
        }

    override suspend fun searchVideos(query: String): List<VideoItem> =
        withContext(Dispatchers.Default) {
            val q = query.trim().lowercase()
            if (q.isEmpty()) return@withContext emptyList()
            rawChats.flatMap { chat ->
                chat.messages
                    .filterIsInstance<RawMessage.VideoMessage>()
                    .filter {
                        it.title.lowercase().contains(q) ||
                            it.fileName.lowercase().contains(q) ||
                            chat.title.lowercase().contains(q)
                    }
                    .map { it.toVideoItem(chat.id, chat.title) }
            }.sortedByDescending { it.timestampSec }
        }

    override fun getSourceLabel(): String = "Modo Demo (Mock)"

    private fun RawMessage.VideoMessage.toVideoItem(chatId: Long, chatTitle: String): VideoItem {
        val res = if (width > 0 && height > 0) "${height}p" else "Video"
        return VideoItem(
            id = id,
            chatId = chatId,
            chatTitle = chatTitle,
            title = title,
            fileName = fileName,
            durationSec = durationSec,
            fileSizeBytes = fileSizeBytes,
            resolutionLabel = res,
            thumbnailUrl = thumbnailUrl,
            streamUrl = streamUrl,
            timestampSec = timestampSec
        )
    }
}
