package com.jonagram.tv.data.tdlib

import android.content.Context
import com.jonagram.tv.data.ChannelWithVideos
import com.jonagram.tv.data.ChatKind
import com.jonagram.tv.data.SortOrder
import com.jonagram.tv.data.SplashMediaItem
import com.jonagram.tv.data.SplashMediaType
import com.jonagram.tv.data.TelegramChat
import com.jonagram.tv.data.TelegramRepository
import com.jonagram.tv.data.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

sealed class TdlibAuthState {
    object Connecting : TdlibAuthState()
    data class WaitQrScan(val qrLink: String) : TdlibAuthState()
    data class WaitPassword(val hint: String) : TdlibAuthState()
    object Ready : TdlibAuthState()
    data class Error(val message: String) : TdlibAuthState()
}

/**
 * Repositorio real de Telegram usando TDLib (com.github.tdlibx:td).
 * - Sesión persistente en `filesDir/tdlib_db`
 * - Login directo por QR (`RequestQrCodeAuthentication`)
 * - Chats fijados primero (`isPinned` + `mainOrder`)
 * - Filtrado estricto solo a videos (`MessageVideo` y documentos de tipo video)
 * - Streaming por rangos bajo demanda
 */
class TdlibTelegramRepository(
    private val context: Context
) : TelegramRepository {

    private val _authState = MutableStateFlow<TdlibAuthState>(TdlibAuthState.Connecting)
    val authState: StateFlow<TdlibAuthState> = _authState

    private val tdlibDbDir: File by lazy { File(context.filesDir, "tdlib_db") }
    private val tdlibFilesDir: File by lazy { File(context.cacheDir, "tdlib_files") }

    @Volatile
    private var client: Client? = null

    @Volatile
    var preloadedRows: List<ChannelWithVideos>? = null

    @Volatile
    var preloadedChats: List<TelegramChat>? = null

    private val fileCache = ConcurrentHashMap<Int, TdApi.File>()

    fun startClient() {
        if (client != null) return

        tdlibDbDir.mkdirs()
        tdlibFilesDir.mkdirs()
        _authState.value = TdlibAuthState.Connecting

        try {
            Client.execute(TdApi.SetLogVerbosityLevel(1))
        } catch (_: Throwable) {
        }

        client = Client.create(
            { obj -> handleUpdate(obj) },
            { err -> _authState.value = TdlibAuthState.Error(err.message ?: "Error TDLib") },
            { err -> _authState.value = TdlibAuthState.Error(err.message ?: "Error TDLib") }
        )
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(obj.authorizationState)
            is TdApi.UpdateFile -> {
                fileCache[obj.file.id] = obj.file
            }
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                val params = TdApi.SetTdlibParameters(
                    false,
                    tdlibDbDir.absolutePath,
                    tdlibFilesDir.absolutePath,
                    null,
                    true,
                    true,
                    true,
                    false,
                    TdlibConfig.API_ID,
                    TdlibConfig.API_HASH,
                    TdlibConfig.SYSTEM_LANGUAGE_CODE,
                    TdlibConfig.DEVICE_MODEL,
                    "Android TV",
                    TdlibConfig.APPLICATION_VERSION
                )
                client?.send(params) { res ->
                    if (res is TdApi.Error) {
                        _authState.value = TdlibAuthState.Error("${res.code}: ${res.message}")
                    }
                }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                client?.send(TdApi.RequestQrCodeAuthentication(longArrayOf())) { res ->
                    if (res is TdApi.Error) {
                        _authState.value = TdlibAuthState.Error("${res.code}: ${res.message}")
                    }
                }
            }
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> {
                _authState.value = TdlibAuthState.WaitQrScan(state.link)
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _authState.value = TdlibAuthState.WaitPassword(state.passwordHint)
            }
            is TdApi.AuthorizationStateReady -> {
                _authState.value = TdlibAuthState.Ready
            }
            is TdApi.AuthorizationStateClosed -> {
                client = null
            }
        }
    }

    fun submitTwoFactorPassword(password: String) {
        if (password.isBlank()) return
        client?.send(TdApi.CheckAuthenticationPassword(password)) { res ->
            if (res is TdApi.Error) {
                _authState.value = TdlibAuthState.Error(res.message)
            }
        }
    }

    fun logout() {
        client?.send(TdApi.LogOut()) {
            _authState.value = TdlibAuthState.Connecting
        }
    }

    fun isReady(): Boolean = _authState.value is TdlibAuthState.Ready

    private suspend fun sendAsync(function: TdApi.Function<*>): TdApi.Object? =
        suspendCancellableCoroutine { cont ->
            val c = client
            if (c == null) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            c.send(function) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }

    override suspend fun getChats(sortOrder: SortOrder, hideEmpty: Boolean): List<TelegramChat> =
        withContext(Dispatchers.IO) {
            if (!isReady()) return@withContext emptyList()

            sendAsync(TdApi.LoadChats(TdApi.ChatListMain(), 100))
            val chatsObj = sendAsync(TdApi.GetChats(TdApi.ChatListMain(), 100)) as? TdApi.Chats
                ?: return@withContext emptyList()

            val result = mutableListOf<TelegramChat>()
            for (chatId in chatsObj.chatIds) {
                val chat = sendAsync(TdApi.GetChat(chatId)) as? TdApi.Chat ?: continue
                val countObj = sendAsync(
                    TdApi.GetChatMessageCount(chatId, null, TdApi.SearchMessagesFilterVideo(), false)
                ) as? TdApi.Count
                val videoCount = countObj?.count ?: 0
                if (hideEmpty && videoCount == 0) continue

                val mainPos = chat.positions?.firstOrNull { it.list is TdApi.ChatListMain }
                val isPinned = mainPos?.isPinned == true
                val mainOrder = mainPos?.order ?: 0L

                val kind = when (val type = chat.type) {
                    is TdApi.ChatTypeSupergroup -> if (type.isChannel) ChatKind.CHANNEL else ChatKind.GROUP
                    is TdApi.ChatTypeBasicGroup -> ChatKind.GROUP
                    else -> ChatKind.PRIVATE
                }

                var avatarPath = ""
                val smallPhoto = chat.photo?.small
                if (smallPhoto != null) {
                    avatarPath = downloadSmallFilePath(smallPhoto)
                }

                result.add(
                    TelegramChat(
                        id = chat.id,
                        title = chat.title,
                        subtitle = when (kind) {
                            ChatKind.CHANNEL -> "Canal"
                            ChatKind.GROUP -> "Grupo"
                            ChatKind.PRIVATE -> "Chat"
                        },
                        kind = kind,
                        lastActivityEpochSec = (chat.lastMessage?.date ?: 0).toLong(),
                        videoCount = videoCount,
                        totalRawMessages = videoCount,
                        isPinned = isPinned,
                        mainOrder = mainOrder,
                        avatarPath = avatarPath
                    )
                )
            }

            when (sortOrder) {
                SortOrder.RECENT -> result.sortedWith(
                    compareByDescending<TelegramChat> { it.isPinned }
                        .thenByDescending { it.mainOrder }
                        .thenByDescending { it.lastActivityEpochSec }
                )
                SortOrder.ALPHABETICAL -> result.sortedWith(
                    compareByDescending<TelegramChat> { it.isPinned }
                        .thenBy { it.title.lowercase() }
                )
            }
        }

    /**
     * Carga los canales/chats con videos en orden (fijados primero) junto con
     * sus últimos videos para la pantalla principal estilo TeleV.
     */
    suspend fun getChannelsWithVideos(
        sortOrder: SortOrder = SortOrder.RECENT,
        hideEmpty: Boolean = true,
        maxChats: Int = Int.MAX_VALUE,
        videosPerChannel: Int = 30
    ): List<ChannelWithVideos> = withContext(Dispatchers.IO) {
        val chats = getChats(sortOrder, hideEmpty)
        val rows = mutableListOf<ChannelWithVideos>()
        for (chat in chats) {
            if (rows.size >= maxChats) break
            val videos = getChatVideos(chat.id, maxVideos = videosPerChannel)
            if (hideEmpty && videos.isEmpty()) continue
            rows.add(ChannelWithVideos(chat, videos))
        }
        rows
    }

    override suspend fun getChatVideos(chatId: Long): List<VideoItem> =
        getChatVideos(chatId, maxVideos = Int.MAX_VALUE)

    suspend fun getChatVideos(chatId: Long, maxVideos: Int): List<VideoItem> =
        withContext(Dispatchers.IO) {
            if (!isReady()) return@withContext emptyList()
            val chat = sendAsync(TdApi.GetChat(chatId)) as? TdApi.Chat
            val chatTitle = chat?.title ?: "Chat"

            val collected = mutableListOf<VideoItem>()
            var fromMessageId = 0L

            while (collected.size < maxVideos) {
                val batchSize = minOf(100, maxVideos - collected.size)
                val res = sendAsync(
                    TdApi.SearchChatMessages(
                        chatId,
                        null,
                        "",
                        null,
                        fromMessageId,
                        0,
                        batchSize,
                        TdApi.SearchMessagesFilterVideo()
                    )
                ) as? TdApi.FoundChatMessages ?: break

                val msgs = res.messages
                if (msgs.isEmpty()) break

                for (msg in msgs) {
                    mapMessageToVideoItem(msg, chatTitle)?.let { collected.add(it) }
                }

                val lastId = msgs.last().id
                if (lastId == fromMessageId) break
                fromMessageId = lastId
            }

            collected
        }

    override suspend fun searchVideos(query: String): List<VideoItem> =
        withContext(Dispatchers.IO) {
            if (!isReady() || query.isBlank()) return@withContext emptyList()
            val res = sendAsync(
                TdApi.SearchMessages(
                    null,
                    query,
                    "",
                    50,
                    TdApi.SearchMessagesFilterVideo(),
                    null,
                    0,
                    0
                )
            ) as? TdApi.FoundMessages ?: return@withContext emptyList()

            res.messages.mapNotNull { msg -> mapMessageToVideoItem(msg, "Búsqueda") }
        }

    private suspend fun mapMessageToVideoItem(msg: TdApi.Message, chatTitle: String): VideoItem? {
        when (val content = msg.content) {
            is TdApi.MessageVideo -> {
                val video = content.video
                val file = video.video
                fileCache[file.id] = file

                val thumbPath = video.thumbnail?.file?.let { downloadSmallFilePath(it) }.orEmpty()
                val captionTitle = content.caption?.text?.lineSequence()?.firstOrNull()?.trim()
                val displayTitle = if (!captionTitle.isNullOrBlank()) {
                    captionTitle
                } else {
                    video.fileName.ifBlank { "Video ${msg.id}" }
                }
                val resLabel = if (video.height > 0) "${video.height}p" else "Video"

                return VideoItem(
                    id = msg.id,
                    chatId = msg.chatId,
                    chatTitle = chatTitle,
                    title = displayTitle,
                    fileName = video.fileName,
                    durationSec = video.duration,
                    fileSizeBytes = file.size,
                    resolutionLabel = resLabel,
                    thumbnailUrl = thumbPath,
                    streamUrl = "tdlib://file/${file.id}?size=${file.size}",
                    timestampSec = msg.date.toLong()
                )
            }
            is TdApi.MessageDocument -> {
                val doc = content.document
                if (!doc.mimeType.startsWith("video/", ignoreCase = true)) return null
                val file = doc.document
                fileCache[file.id] = file

                val thumbPath = doc.thumbnail?.file?.let { downloadSmallFilePath(it) }.orEmpty()
                val captionTitle = content.caption?.text?.lineSequence()?.firstOrNull()?.trim()
                val displayTitle = if (!captionTitle.isNullOrBlank()) {
                    captionTitle
                } else {
                    doc.fileName.ifBlank { "Video ${msg.id}" }
                }

                return VideoItem(
                    id = msg.id,
                    chatId = msg.chatId,
                    chatTitle = chatTitle,
                    title = displayTitle,
                    fileName = doc.fileName,
                    durationSec = 0,
                    fileSizeBytes = file.size,
                    resolutionLabel = "Video",
                    thumbnailUrl = thumbPath,
                    streamUrl = "tdlib://file/${file.id}?size=${file.size}",
                    timestampSec = msg.date.toLong()
                )
            }
            else -> return null
        }
    }

    private suspend fun downloadSmallFilePath(file: TdApi.File): String {
        if (file.local.isDownloadingCompleted && file.local.path.isNotBlank()) {
            return "file://${file.local.path}"
        }
        val downloaded = sendAsync(TdApi.DownloadFile(file.id, 16, 0, 0, true)) as? TdApi.File
        return if (downloaded != null && downloaded.local.path.isNotBlank()) {
            "file://${downloaded.local.path}"
        } else {
            ""
        }
    }

    fun requestFileRange(fileId: Int, offset: Long, limit: Long) {
        client?.send(TdApi.DownloadFile(fileId, 32, offset, limit, false)) { res ->
            if (res is TdApi.File) {
                fileCache[fileId] = res
            }
        }
    }

    fun refreshFileAsync(fileId: Int) {
        client?.send(TdApi.GetFile(fileId)) { res ->
            if (res is TdApi.File) {
                fileCache[fileId] = res
            }
        }
    }

    fun getCachedFile(fileId: Int): TdApi.File? = fileCache[fileId]

    /**
     * Consulta ÚNICAMENTE "Mensajes guardados" (Saved Messages) vía TDLib y filtra
     * estrictamente imágenes y videos con duración menor a 10 segundos (< 10s).
     * Método aislado exclusivamente para "Modificar pantalla de carga".
     */
    suspend fun getSavedMessagesBackgroundMedia(): List<SplashMediaItem> =
        withContext(Dispatchers.IO) {
            if (!isReady()) return@withContext emptyList()
            val me = sendAsync(TdApi.GetMe()) as? TdApi.User ?: return@withContext emptyList()
            val savedChat = sendAsync(TdApi.CreatePrivateChat(me.id, false)) as? TdApi.Chat
                ?: return@withContext emptyList()

            val items = mutableListOf<SplashMediaItem>()
            var fromMessageId = 0L
            var pages = 0

            while (pages < 3 && items.size < 60) {
                val history = sendAsync(
                    TdApi.GetChatHistory(savedChat.id, fromMessageId, 0, 100, false)
                ) as? TdApi.Messages ?: break
                val msgs = history.messages
                if (msgs.isEmpty()) break

                for (msg in msgs) {
                    when (val content = msg.content) {
                        is TdApi.MessagePhoto -> {
                            val sizes = content.photo.sizes
                            val best = sizes.lastOrNull() ?: continue
                            val thumb = sizes.firstOrNull()?.photo ?: best.photo
                            val thumbPath = downloadSmallFilePath(thumb)
                            items.add(
                                SplashMediaItem(
                                    chatId = savedChat.id,
                                    messageId = msg.id,
                                    fileId = best.photo.id,
                                    type = SplashMediaType.IMAGE,
                                    durationSec = 0,
                                    thumbnailUrl = thumbPath,
                                    title = "Imagen"
                                )
                            )
                        }
                        is TdApi.MessageVideo -> {
                            val v = content.video
                            if (v.duration in 1..9) {
                                val thumbPath = v.thumbnail?.file?.let { downloadSmallFilePath(it) }.orEmpty()
                                items.add(
                                    SplashMediaItem(
                                        chatId = savedChat.id,
                                        messageId = msg.id,
                                        fileId = v.video.id,
                                        type = SplashMediaType.VIDEO,
                                        durationSec = v.duration,
                                        thumbnailUrl = thumbPath,
                                        title = "Video ${v.duration}s"
                                    )
                                )
                            }
                        }
                    }
                }

                val lastId = msgs.last().id
                if (lastId == fromMessageId) break
                fromMessageId = lastId
                pages++
            }
            items
        }

    suspend fun downloadSplashMediaFile(fileId: Int): File? = withContext(Dispatchers.IO) {
        if (!isReady()) return@withContext null
        val file = sendAsync(TdApi.DownloadFile(fileId, 32, 0, 0, true)) as? TdApi.File
        val path = file?.local?.path
        if (!path.isNullOrBlank()) File(path) else null
    }

    override fun getSourceLabel(): String =
        if (isReady()) "Connected" else "Connecting..."
}
