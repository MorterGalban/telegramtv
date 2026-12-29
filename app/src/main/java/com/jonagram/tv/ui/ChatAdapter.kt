package com.jonagram.tv.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.jonagram.tv.R
import com.jonagram.tv.data.ChatKind
import com.jonagram.tv.data.TelegramChat
import com.jonagram.tv.databinding.ItemChatCardBinding

class ChatAdapter(
    private val onChatClick: (TelegramChat) -> Unit
) : RecyclerView.Adapter<ChatAdapter.ChatViewHolder>() {

    private val items = mutableListOf<TelegramChat>()

    fun submitList(newItems: List<TelegramChat>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChatViewHolder {
        val binding = ItemChatCardBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ChatViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ChatViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class ChatViewHolder(
        private val binding: ItemChatCardBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(chat: TelegramChat) {
            val ctx = binding.root.context
            binding.tvChatKind.text = when (chat.kind) {
                ChatKind.CHANNEL -> "CANAL"
                ChatKind.GROUP -> "GRUPO"
                ChatKind.PRIVATE -> "PRIVADO"
            }
            binding.tvChatTitle.text = chat.title
            binding.tvChatSubtitle.text = chat.subtitle

            if (chat.isEmpty) {
                binding.tvVideoCount.text = ctx.getString(R.string.empty_chat_badge)
                binding.tvVideoCount.setTextColor(
                    ContextCompat.getColor(ctx, R.color.tv_text_secondary)
                )
                binding.tvFilterSummary.text =
                    "0 videos (${chat.totalRawMessages} mensajes filtrados)"
            } else {
                val label = if (chat.videoCount == 1) "1 video" else "${chat.videoCount} videos"
                binding.tvVideoCount.text = label
                binding.tvVideoCount.setTextColor(
                    ContextCompat.getColor(ctx, R.color.tv_accent)
                )
                binding.tvFilterSummary.text =
                    "Solo videos: ${chat.videoCount} de ${chat.totalRawMessages} msgs"
            }

            binding.root.setOnClickListener { onChatClick(chat) }
        }
    }
}
