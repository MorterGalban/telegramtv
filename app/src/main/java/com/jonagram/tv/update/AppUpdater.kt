package com.jonagram.tv.update

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.jonagram.tv.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String
)

/**
 * Sistema de auto-actualización sin Google Play.
 *
 * Para publicar nuevas versiones, apunta [VERSION_JSON_URL] a tu servidor fijo
 * o GitHub Releases (ej: https://raw.githubusercontent.com/<usuario>/<repo>/main/version.json).
 */
object AppUpdater {

    // URL fija de actualizaciones automáticas en GitHub Releases:
    const val VERSION_JSON_URL: String =
        "https://github.com/MorterGalban/telegramtv/releases/download/latest/version.json"

    suspend fun checkForUpdate(): UpdateInfo? = withContext(Dispatchers.IO) {
        if (VERSION_JSON_URL.isBlank()) return@withContext null
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(VERSION_JSON_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                requestMethod = "GET"
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", 0)
            val remoteName = json.optString("versionName", "")
            val apkUrl = json.optString("apkUrl", "")
            val notes = json.optString("notes", "Nueva versión disponible.")
            if (remoteCode > BuildConfig.VERSION_CODE && apkUrl.isNotBlank()) {
                UpdateInfo(remoteCode, remoteName, apkUrl, notes)
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        apkUrl: String,
        onProgress: suspend (Int) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply {
            if (exists()) deleteRecursively()
            mkdirs()
        }
        val apkFile = File(updatesDir, "jonagram-update.apk")

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(apkUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 15000
                instanceFollowRedirects = true
            }
            if (conn.responseCode !in 200..299) return@withContext false
            val total = conn.contentLength.toLong()
            var downloaded = 0L
            var lastPercent = -1

            conn.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                            if (pct != lastPercent) {
                                lastPercent = pct
                                withContext(Dispatchers.Main) { onProgress(pct) }
                            }
                        }
                    }
                }
            }

            if (!apkFile.exists() || apkFile.length() < 100_000L) return@withContext false

            // 1) Intento silencioso en builds userdebug con acceso su
            if (trySilentRootInstall(apkFile.absolutePath)) {
                return@withContext true
            }

            // 2) Fallback estándar: abre el instalador de Android TV (1 clic en Instalar)
            withContext(Dispatchers.Main) {
                launchStandardInstaller(context, apkFile)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun trySilentRootInstall(apkPath: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("su", "-c", "pm install -r \"$apkPath\""))
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (_: Throwable) {
            false
        }
    }

    private fun launchStandardInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
    }
}
