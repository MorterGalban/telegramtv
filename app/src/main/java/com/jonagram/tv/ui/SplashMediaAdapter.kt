package com.jonagram.tv.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jonagram.tv.data.SplashMediaItem
import com.jonagram.tv.data.SplashMediaType
import com.jonagram.tv.databinding.ItemVideoCardBinding

class SplashMediaAdapter(
    private val onItemClick: (SplashMediaItem) -> Unit
) : RecyclerView.Adapter<SplashMediaAdapter.MediaViewHolder>() {

    private val items = mutableListOf<SplashMediaItem>()

    fun submitList(newItems: List<SplashMediaItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaViewHolder {
        val binding = ItemVideoCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return MediaViewHolder(binding)
    }

    override fun onBindViewHolder(holder: MediaViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class MediaViewHolder(
        private val binding: ItemVideoCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: SplashMediaItem) {
            binding.tvVideoTitle.text = item.title
            binding.tvResolution.text = if (item.type == SplashMediaType.VIDEO) "VIDEO" else "IMAGEN"
            binding.tvDuration.text = if (item.type == SplashMediaType.VIDEO) {
                "${item.durationSec}s"
            } else {
                "IMG"
            }
            binding.tvVideoMeta.text = "Mensajes guardados"

            if (item.thumbnailUrl.isNotBlank()) {
                binding.ivThumb.load(item.thumbnailUrl) {
                    size(360, 202)
                    bitmapConfig(Bitmap.Config.RGB_565)
                    crossfade(false)
                }
            } else {
                binding.ivThumb.setImageDrawable(null)
            }

            binding.root.setOnClickListener { onItemClick(item) }
        }
    }
}
