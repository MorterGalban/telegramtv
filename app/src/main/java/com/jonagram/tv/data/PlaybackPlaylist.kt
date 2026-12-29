package com.jonagram.tv.data

/**
 * Cola en memoria para auto-reproducir el siguiente video del mismo chat al terminar el actual.
 */
object PlaybackPlaylist {
    private var queue: List<VideoItem> = emptyList()
    private var currentIndex: Int = -1

    fun setQueue(videos: List<VideoItem>, startIndex: Int) {
        queue = videos
        currentIndex = startIndex
    }

    fun nextOrNull(): VideoItem? {
        val nextIdx = currentIndex + 1
        return if (nextIdx in queue.indices) {
            currentIndex = nextIdx
            queue[nextIdx]
        } else {
            null
        }
    }
}
