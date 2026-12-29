package com.jonagram.tv.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jonagram.tv.data.VideoItem
import com.jonagram.tv.databinding.ItemVideoCardBinding
import com.jonagram.tv.util.FormatUtils

class VideoAdapter(
    private val showChatName: Boolean = false,
    private val onVideoClick: (VideoItem) -> Unit
) : RecyclerView.Adapter<VideoAdapter.VideoViewHolder>() {

    private val items = mutableListOf<VideoItem>()

    fun submitList(newItems: List<VideoItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class VideoViewHolder(
        private val binding: ItemVideoCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(video: VideoItem) {
            binding.tvVideoTitle.text = video.title
            binding.tvDuration.text = FormatUtils.formatDuration(video.durationSec)
            binding.tvResolution.text = video.resolutionLabel

            val sizeText = FormatUtils.formatFileSize(video.fileSizeBytes)
            binding.tvVideoMeta.text = if (showChatName) {
                "${video.chatTitle} • $sizeText"
            } else {
                "${video.fileName} • $sizeText"
            }

            // Miniatura ligera: tamaño exacto 360x202 en RGB_565 para proteger los 96 MB de heap
            binding.ivThumb.load(video.thumbnailUrl) {
                size(360, 202)
                bitmapConfig(Bitmap.Config.RGB_565)
                crossfade(false)
            }

            binding.root.setOnClickListener { onVideoClick(video) }
        }
    }
}
