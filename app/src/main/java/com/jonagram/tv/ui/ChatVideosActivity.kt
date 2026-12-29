package com.jonagram.tv.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.data.PlaybackPlaylist
import com.jonagram.tv.data.VideoItem
import com.jonagram.tv.databinding.ActivityChatVideosBinding
import kotlinx.coroutines.launch

class ChatVideosActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_CHAT_ID = "extra_chat_id"
        const val EXTRA_CHAT_TITLE = "extra_chat_title"
        private const val PREFS_CHAT_SORT = "jonagram_chat_sort_prefs"
        private const val KEY_PREFIX_OLDEST = "oldest_first_"
    }

    private lateinit var binding: ActivityChatVideosBinding
    private var chatId: Long = -1L
    private var oldestFirst: Boolean = true
    private var rawVideos: List<VideoItem> = emptyList()
    private var orderedVideos: List<VideoItem> = emptyList()

    private val videoAdapter = VideoAdapter(showChatName = false) { video ->
        val idx = orderedVideos.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        PlaybackPlaylist.setQueue(orderedVideos, idx)
        playVideo(video)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        chatId = intent.getLongExtra(EXTRA_CHAT_ID, -1L)
        val chatTitle = intent.getStringExtra(EXTRA_CHAT_TITLE).orEmpty()

        val prefs = getSharedPreferences(PREFS_CHAT_SORT, Context.MODE_PRIVATE)
        oldestFirst = prefs.getBoolean(KEY_PREFIX_OLDEST + chatId, true)

        binding.tvChatHeaderTitle.text = chatTitle
        binding.btnBack.setOnClickListener { finish() }
        updateSortButtonLabel()

        binding.btnSortOrder.setOnClickListener {
            oldestFirst = !oldestFirst
            prefs.edit().putBoolean(KEY_PREFIX_OLDEST + chatId, oldestFirst).apply()
            updateSortButtonLabel()
            applySortAndSubmit(focusFirst = false)
        }

        binding.recyclerVideos.layoutManager = GridLayoutManager(this, 3)
        binding.recyclerVideos.adapter = videoAdapter

        val repository = (application as JonaGramApp).tdlibRepository
        lifecycleScope.launch {
            rawVideos = repository.getChatVideos(chatId)
            applySortAndSubmit(focusFirst = true)
        }
    }

    private fun updateSortButtonLabel() {
        binding.btnSortOrder.text = if (oldestFirst) {
            "Orden: Más antiguos"
        } else {
            "Orden: Más recientes"
        }
    }

    private fun applySortAndSubmit(focusFirst: Boolean) {
        orderedVideos = if (oldestFirst) {
            rawVideos.sortedWith(compareBy<VideoItem> { it.timestampSec }.thenBy { it.id })
        } else {
            rawVideos.sortedWith(compareByDescending<VideoItem> { it.timestampSec }.thenByDescending { it.id })
        }
        videoAdapter.submitList(orderedVideos)
        binding.tvVideoOnlyBadge.text = "Solo videos • ${orderedVideos.size} archivos"
        binding.tvVideosEmpty.visibility = if (orderedVideos.isEmpty()) View.VISIBLE else View.GONE
        if (focusFirst && orderedVideos.isNotEmpty()) {
            binding.recyclerVideos.post {
                binding.recyclerVideos.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
            }
        }
    }

    private fun playVideo(video: VideoItem) {
        val intent = Intent(this, PlayerActivity::class.java).apply {
            putExtra(PlayerActivity.EXTRA_VIDEO_ID, video.id)
            putExtra(PlayerActivity.EXTRA_VIDEO_URL, video.streamUrl)
            putExtra(PlayerActivity.EXTRA_VIDEO_TITLE, video.title)
        }
        startActivity(intent)
    }
}
