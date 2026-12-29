package com.jonagram.tv.ui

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
    }

    private lateinit var binding: ActivityChatVideosBinding
    private var loadedVideos: List<VideoItem> = emptyList()
    private val videoAdapter = VideoAdapter(showChatName = false) { video ->
        val idx = loadedVideos.indexOfFirst { it.id == video.id }.coerceAtLeast(0)
        PlaybackPlaylist.setQueue(loadedVideos, idx)
        playVideo(video)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChatVideosBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val chatId = intent.getLongExtra(EXTRA_CHAT_ID, -1L)
        val chatTitle = intent.getStringExtra(EXTRA_CHAT_TITLE).orEmpty()

        binding.tvChatHeaderTitle.text = chatTitle
        binding.btnBack.setOnClickListener { finish() }

        binding.recyclerVideos.layoutManager = GridLayoutManager(this, 3)
        binding.recyclerVideos.adapter = videoAdapter

        val repository = (application as JonaGramApp).tdlibRepository
        lifecycleScope.launch {
            val videos = repository.getChatVideos(chatId)
            loadedVideos = videos
            videoAdapter.submitList(videos)
            binding.tvVideoOnlyBadge.text = "Solo videos • ${videos.size} archivos"
            binding.tvVideosEmpty.visibility = if (videos.isEmpty()) View.VISIBLE else View.GONE
            if (videos.isNotEmpty()) {
                binding.recyclerVideos.post {
                    binding.recyclerVideos.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
                }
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
