package com.jonagram.tv.ui

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.jonagram.tv.data.ChannelWithVideos
import com.jonagram.tv.data.TelegramChat
import com.jonagram.tv.data.VideoItem
import com.jonagram.tv.databinding.ItemChannelRowBinding

class ChannelRowAdapter(
    private val onVideoClick: (List<VideoItem>, Int) -> Unit,
    private val onViewAllClick: (TelegramChat) -> Unit
) : RecyclerView.Adapter<ChannelRowAdapter.RowViewHolder>() {

    private val rows = mutableListOf<ChannelWithVideos>()
    private val sharedPool = RecyclerView.RecycledViewPool()

    fun submitList(newRows: List<ChannelWithVideos>) {
        rows.clear()
        rows.addAll(newRows)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowViewHolder {
        val binding = ItemChannelRowBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return RowViewHolder(binding)
    }

    override fun onBindViewHolder(holder: RowViewHolder, position: Int) {
        holder.bind(rows[position])
    }

    override fun getItemCount(): Int = rows.size

    inner class RowViewHolder(
        private val binding: ItemChannelRowBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val videoAdapter = HorizontalVideoAdapter(onVideoClick)

        init {
            binding.recyclerRowVideos.layoutManager = LinearLayoutManager(
                binding.root.context,
                LinearLayoutManager.HORIZONTAL,
                false
            )
            binding.recyclerRowVideos.setRecycledViewPool(sharedPool)
            binding.recyclerRowVideos.adapter = videoAdapter
        }

        fun bind(row: ChannelWithVideos) {
            val chat = row.chat
            binding.tvChannelTitle.text = chat.title
            binding.tvPinIcon.visibility = if (chat.isPinned) View.VISIBLE else View.GONE

            if (chat.avatarPath.isNotBlank()) {
                binding.ivChannelAvatar.load(chat.avatarPath) {
                    size(48, 48)
                    bitmapConfig(Bitmap.Config.RGB_565)
                    crossfade(false)
                }
            } else {
                binding.ivChannelAvatar.setImageDrawable(null)
            }

            binding.btnViewAll.text = if (chat.videoCount > 0) {
                "Ver todos (${chat.videoCount})"
            } else {
                "Ver todos"
            }
            binding.btnViewAll.setOnClickListener { onViewAllClick(chat) }
            videoAdapter.submitList(row.videos)
        }
    }
}
