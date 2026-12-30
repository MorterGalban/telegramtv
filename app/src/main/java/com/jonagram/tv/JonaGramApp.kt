package com.jonagram.tv

import android.app.Application
import android.content.ComponentCallbacks2
import android.graphics.Bitmap
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.jonagram.tv.data.tdlib.TdlibTelegramRepository
import java.io.File

/**
 * Aplicación principal de JonaGram.
 *
 * Inicia TDLib directamente con sesión persistente y configura Coil con límites
 * estrictos de memoria (8 MB RAM, RGB_565, sin crossfade) para heap de 96 MB.
 */
class JonaGramApp : Application(), ImageLoaderFactory {

    companion object {
        private const val MAX_TDLIB_CACHE_BYTES = 180L * 1024L * 1024L
        private const val TARGET_TDLIB_CACHE_BYTES = 120L * 1024L * 1024L
    }

    val tdlibRepository: TdlibTelegramRepository by lazy { TdlibTelegramRepository(this) }

    lateinit var imageLoaderInstance: ImageLoader
        private set

    override fun onCreate() {
        super.onCreate()
        tdlibRepository.startClient()
        Thread { enforceCacheLimitIfNeeded() }.start()
    }

    override fun newImageLoader(): ImageLoader {
        val loader = ImageLoader.Builder(this)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .allowHardware(false)
            .crossfade(false)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(5 * 1024 * 1024) // 5 MB máximo en RAM (protege heap de 96 MB)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "thumb_cache"))
                    .maxSizeBytes(32 * 1024 * 1024) // 32 MB máximo en disco
                    .build()
            }
            .build()
        imageLoaderInstance = loader
        return loader
    }

    fun clearMemoryOnly() {
        if (::imageLoaderInstance.isInitialized) {
            imageLoaderInstance.memoryCache?.clear()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
        ) {
            clearMemoryOnly()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        clearMemoryOnly()
    }

    fun clearMemoryAndVideoBuffer() {
        if (::imageLoaderInstance.isInitialized) {
            imageLoaderInstance.memoryCache?.clear()
        }
        val bufferDir = File(cacheDir, "video_buffer")
        if (bufferDir.exists()) {
            bufferDir.deleteRecursively()
        }
        Thread { enforceCacheLimitIfNeeded() }.start()
    }

    /**
     * Si la caché temporal de TDLib supera 180 MB, elimina los archivos más antiguos
     * hasta bajar a 120 MB sin tocar la sesión persistente (filesDir/tdlib_db).
     */
    fun enforceCacheLimitIfNeeded() {
        val tdlibFilesDir = File(cacheDir, "tdlib_files")
        if (!tdlibFilesDir.exists()) return
        var currentSize = dirSize(tdlibFilesDir)
        if (currentSize <= MAX_TDLIB_CACHE_BYTES) return

        val files = tdlibFilesDir.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.lastModified() }
            .toList()

        for (file in files) {
            if (currentSize <= TARGET_TDLIB_CACHE_BYTES) break
            val len = file.length()
            if (file.delete()) {
                currentSize -= len
            }
        }
    }

    fun clearAllCaches(): Long {
        var freedBytes = 0L
        if (::imageLoaderInstance.isInitialized) {
            imageLoaderInstance.memoryCache?.clear()
        }
        val dirs = listOf(
            File(cacheDir, "thumb_cache"),
            File(cacheDir, "video_buffer"),
            File(cacheDir, "tdlib_files")
        )
        for (dir in dirs) {
            if (dir.exists()) {
                freedBytes += dirSize(dir)
                dir.deleteRecursively()
                dir.mkdirs()
            }
        }
        return freedBytes
    }

    private fun dirSize(file: File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
