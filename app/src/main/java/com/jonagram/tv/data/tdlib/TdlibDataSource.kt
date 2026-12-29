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
 * DataSource de Media3 para streaming por rangos de archivos TDLib.
 *
 * Corrige el cálculo de rango disponible usando:
 *   [downloadOffset, downloadOffset + downloadedPrefixSize)
 * lo cual es indispensable para que ExoPlayer lea el átomo `moov` de los MP4
 * y permita adelantar/retroceder/reanudar sin descargar el archivo completo.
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
    private var lastRequestedOffset: Long = -1L

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        fileId = uri?.lastPathSegment?.toIntOrNull()
            ?: throw IOException("ID de archivo TDLib inválido: $uri")
        totalSize = uri?.getQueryParameter("size")?.toLongOrNull() ?: C.LENGTH_UNSET.toLong()
        position = dataSpec.position
        lastRequestedOffset = -1L

        transferInitializing(dataSpec)
        requestRangeIfNeeded(position)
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
                    // Pre-fetch anticipado: si pasamos la mitad del bloque actual, pedimos el siguiente
                    if (!isCompleted && dlEnd - position < 1_500_000L) {
                        requestRangeIfNeeded(dlEnd)
                    }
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
                } else {
                    requestRangeIfNeeded(position)
                }
            } else {
                requestRangeIfNeeded(position)
            }

            val now = System.currentTimeMillis()
            if (now - lastRefresh > 200L) {
                repository.refreshFileAsync(fileId)
                lastRefresh = now
            }

            try {
                Thread.sleep(12)
            } catch (_: InterruptedException) {
                throw IOException("Lectura de stream TDLib interrumpida")
            }
        }
        throw IOException("Tiempo de espera agotado descargando rango en TDLib (pos=$position)")
    }

    private fun requestRangeIfNeeded(targetPos: Long) {
        if (lastRequestedOffset >= 0L &&
            targetPos >= lastRequestedOffset &&
            targetPos < lastRequestedOffset + 1_500_000L
        ) {
            return
        }
        lastRequestedOffset = targetPos
        // Descarga bloques de 4 MB desde targetPos con prioridad máxima (32)
        repository.requestFileRange(fileId, targetPos, 4 * 1024 * 1024L)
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
        uri = null
        currentPath = null
        lastRequestedOffset = -1L
        try {
            raf?.close()
        } finally {
            raf = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }
}
