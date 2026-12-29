package com.jonagram.tv.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jonagram.tv.data.PlaybackProgressStore
import com.jonagram.tv.data.VideoItem
import com.jonagram.tv.databinding.ItemVideoCardHorizontalBinding
import com.jonagram.tv.util.FormatUtils

class HorizontalVideoAdapter(
    private val onVideoClick: (List<VideoItem>, Int) -> Unit
) : RecyclerView.Adapter<HorizontalVideoAdapter.VideoViewHolder>() {

    private val items = mutableListOf<VideoItem>()

    fun submitList(newItems: List<VideoItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoCardHorizontalBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class VideoViewHolder(
        private val binding: ItemVideoCardHorizontalBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(video: VideoItem) {
            val ctx = binding.root.context
            binding.tvVideoTitle.text = video.title
            binding.tvDuration.text = FormatUtils.formatDuration(video.durationSec)

            val savedPos = PlaybackProgressStore.getSavedPosition(ctx, video.id)
            val savedDur = PlaybackProgressStore.getSavedDuration(ctx, video.id)
            if (savedPos > 3_000L && savedDur > 0L) {
                binding.progressResume.visibility = View.VISIBLE
                binding.progressResume.progress = ((savedPos * 100L) / savedDur).toInt().coerceIn(1, 100)
            } else {
                binding.progressResume.visibility = View.GONE
            }

            if (video.thumbnailUrl.isNotBlank()) {
                binding.ivThumb.load(video.thumbnailUrl) {
                    size(360, 202)
                    bitmapConfig(Bitmap.Config.RGB_565)
                    crossfade(false)
                }
            } else {
                binding.ivThumb.setImageDrawable(null)
            }

            binding.root.setOnClickListener {
                val pos = bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION) {
                    onVideoClick(items.toList(), pos)
                }
            }
        }
    }
}
