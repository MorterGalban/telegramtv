package com.jonagram.tv.data.tdlib

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

/**
 * DataSource de Media3 para streaming secuencial por rangos en TDLib.
 *
 * Usa `limit = 0` en `DownloadFile` para que TDLib descargue continuamente desde `position`
 * sin reiniciar `downloadOffset` cada pocos megabytes (eliminando tirones/lag al reproducir),
 * y cancela la descarga al cerrar para no malgastar recursos ni almacenamiento.
 */
@OptIn(UnstableApi::class)
class TdlibDataSource(
    private val repository: TdlibTelegramRepository
) : BaseDataSource(/* isNetwork = */ true) {

    private var uri: Uri? = null
    private var fileId: Int = 0
    private var totalSize: Long = C.LENGTH_UNSET.toLong()
    private var position: Long = 0L
    private var raf: RandomAccessFile? = null
    private var currentPath: String? = null
    private var opened: Boolean = false
    private var streamStartedAtOffset: Long = -1L

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        fileId = uri?.lastPathSegment?.toIntOrNull()
            ?: throw IOException("ID de archivo TDLib inválido: $uri")
        totalSize = uri?.getQueryParameter("size")?.toLongOrNull() ?: C.LENGTH_UNSET.toLong()
        position = dataSpec.position
        streamStartedAtOffset = -1L

        transferInitializing(dataSpec)
        ensureStreamingFrom(position)
        opened = true
        transferStarted(dataSpec)

        if (totalSize <= 0L) {
            val f = repository.getCachedFile(fileId)
            if (f != null && f.size > 0L) {
                totalSize = f.size
            }
        }

        return if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.length
        } else if (totalSize > 0L) {
            (totalSize - position).coerceAtLeast(0L)
        } else {
            C.LENGTH_UNSET.toLong()
        }
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (totalSize > 0L && position >= totalSize) return C.RESULT_END_OF_INPUT

        val deadline = System.currentTimeMillis() + 25_000L
        var lastRefresh = 0L

        while (System.currentTimeMillis() < deadline) {
            val file = repository.getCachedFile(fileId)
            val local = file?.local
            val localPath = local?.path

            if (local != null && !localPath.isNullOrBlank()) {
                val dlStart = local.downloadOffset
                val dlEnd = dlStart + local.downloadedPrefixSize
                val isCompleted = local.isDownloadingCompleted

                if (isCompleted || (position >= dlStart && position < dlEnd)) {
                    val access = ensureRandomAccessFile(localPath)
                    val fileLen = access.length()
                    if (position < fileLen) {
                        access.seek(position)
                        val available = if (isCompleted) {
                            (fileLen - position).coerceAtMost(length.toLong()).toInt()
                        } else {
                            (minOf(dlEnd, fileLen) - position).coerceAtMost(length.toLong()).toInt()
                        }
                        if (available > 0) {
                            val readBytes = access.read(buffer, offset, available)
                            if (readBytes > 0) {
                                position += readBytes
                                bytesTransferred(readBytes)
                                return readBytes
                            }
                        }
                    }
                } else if (position < dlStart || position > dlEnd + 512 * 1024L) {
                    ensureStreamingFrom(position)
                }
            } else {
                ensureStreamingFrom(position)
            }

            val now = System.currentTimeMillis()
            if (now - lastRefresh > 500L) {
                repository.refreshFileAsync(fileId)
                lastRefresh = now
            }

            try {
                Thread.sleep(15)
            } catch (_: InterruptedException) {
                throw IOException("Lectura de stream TDLib interrumpida")
            }
        }
        throw IOException("Tiempo de espera agotado descargando rango en TDLib (pos=$position)")
    }

    private fun ensureStreamingFrom(targetPos: Long) {
        if (streamStartedAtOffset == targetPos) return
        streamStartedAtOffset = targetPos
        // limit = 0: descarga secuencial continua desde targetPos sin reiniciar downloadOffset
        repository.requestFileRange(fileId, targetPos, 0L)
    }

    private fun ensureRandomAccessFile(path: String): RandomAccessFile {
        val existing = raf
        if (existing != null && currentPath == path) return existing
        existing?.close()
        val f = File(path)
        val openedRaf = RandomAccessFile(f, "r")
        raf = openedRaf
        currentPath = path
        return openedRaf
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val closingFileId = fileId
        uri = null
        currentPath = null
        streamStartedAtOffset = -1L
        try {
            raf?.close()
        } finally {
            raf = null
            if (opened) {
                opened = false
                if (closingFileId > 0) {
                    repository.cancelFileDownload(closingFileId)
                }
                transferEnded()
            }
        }
    }
}
