package com.jonagram.tv.data.tdlib

import android.content.Context

/**
 * Configuración de credenciales de Telegram API (TDLib) preconfigurada para JonaGram TV.
 */
object TdlibConfig {
    const val API_ID: Int = 35200187
    const val API_HASH: String = "97678ac8d17ed6664e5cc8573392b402"

    const val SYSTEM_LANGUAGE_CODE: String = "es"
    const val DEVICE_MODEL: String = "JonaGram TV (armeabi-v7a)"
    const val APPLICATION_VERSION: String = "1.0.0"

    fun getApiId(@Suppress("UNUSED_PARAMETER") context: Context): Int = API_ID

    fun getApiHash(@Suppress("UNUSED_PARAMETER") context: Context): String = API_HASH

    fun isConfigured(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true
}
