package com.jonagram.tv.data

/**
 * Contrato único de acceso a datos de Telegram para JonaGram.
 * Permite intercambiar MockTelegramRepository por TdlibTelegramRepository sin tocar la UI.
 */
interface TelegramRepository {
    suspend fun getChats(sortOrder: SortOrder, hideEmpty: Boolean): List<TelegramChat>
    suspend fun getChatVideos(chatId: Long): List<VideoItem>
    suspend fun searchVideos(query: String): List<VideoItem>
    fun getSourceLabel(): String
}
