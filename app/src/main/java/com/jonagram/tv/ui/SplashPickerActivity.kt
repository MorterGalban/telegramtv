package com.jonagram.tv.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.data.SplashBackgroundStore
import com.jonagram.tv.data.SplashMediaItem
import com.jonagram.tv.databinding.ActivitySplashPickerBinding
import kotlinx.coroutines.launch

/**
 * Selector de fondo de pantalla de carga desde "Mensajes guardados" (Saved Messages).
 * Lista únicamente imágenes y videos con duración < 10 segundos.
 */
class SplashPickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashPickerBinding
    private val adapter = SplashMediaAdapter { item -> selectSplashMedia(item) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashPickerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBackPicker.setOnClickListener { finish() }
        binding.btnResetSplash.setOnClickListener {
            SplashBackgroundStore.resetToDefault(this)
            Toast.makeText(this, "Pantalla de carga restablecida", Toast.LENGTH_SHORT).show()
            finish()
        }

        binding.recyclerSplashMedia.layoutManager = GridLayoutManager(this, 3)
        binding.recyclerSplashMedia.adapter = adapter

        val repo = (application as JonaGramApp).tdlibRepository
        lifecycleScope.launch {
            val items = repo.getSavedMessagesBackgroundMedia()
            adapter.submitList(items)
            if (items.isEmpty()) {
                binding.tvPickerEmpty.text =
                    "No se encontraron imágenes ni videos (< 10s) en Mensajes guardados."
                binding.tvPickerEmpty.visibility = View.VISIBLE
            } else {
                binding.tvPickerEmpty.visibility = View.GONE
                binding.recyclerSplashMedia.post {
                    binding.recyclerSplashMedia.findViewHolderForAdapterPosition(0)?.itemView?.requestFocus()
                }
            }
        }
    }

    private fun selectSplashMedia(item: SplashMediaItem) {
        Toast.makeText(this, "Aplicando fondo...", Toast.LENGTH_SHORT).show()
        val repo = (application as JonaGramApp).tdlibRepository
        lifecycleScope.launch {
            val downloadedFile = repo.downloadSplashMediaFile(item.fileId)
            if (downloadedFile != null && downloadedFile.exists()) {
                val saved = SplashBackgroundStore.saveSelection(
                    context = this@SplashPickerActivity,
                    chatId = item.chatId,
                    messageId = item.messageId,
                    type = item.type,
                    durationSec = item.durationSec,
                    sourceFile = downloadedFile
                )
                if (saved) {
                    Toast.makeText(
                        this@SplashPickerActivity,
                        "Fondo de pantalla de carga actualizado",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                    return@launch
                }
            }
            Toast.makeText(
                this@SplashPickerActivity,
                "No se pudo guardar el archivo seleccionado",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
