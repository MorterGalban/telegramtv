package com.jonagram.tv.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.data.PlaybackPlaylist
import com.jonagram.tv.data.SortOrder
import com.jonagram.tv.data.TelegramChat
import com.jonagram.tv.data.VideoItem
import com.jonagram.tv.data.tdlib.TdlibAuthState
import com.jonagram.tv.data.tdlib.TdlibTelegramRepository
import com.jonagram.tv.databinding.ActivityMainBinding
import com.jonagram.tv.update.AppUpdater
import com.jonagram.tv.update.UpdateInfo
import com.jonagram.tv.util.FormatUtils
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var tdlibRepo: TdlibTelegramRepository

    private var isSearchMode: Boolean = false
    private var qrLaunched: Boolean = false
    private var updateChecked: Boolean = false

    private val channelRowAdapter = ChannelRowAdapter(
        onVideoClick = { videos, index ->
            PlaybackPlaylist.setQueue(videos, index)
            playVideo(videos[index])
        },
        onViewAllClick = { chat -> openChat(chat) }
    )
    private val searchVideoAdapter = VideoAdapter(showChatName = true) { video ->
        PlaybackPlaylist.setQueue(listOf(video), 0)
        playVideo(video)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tdlibRepo = (application as JonaGramApp).tdlibRepository
        tdlibRepo.startClient()

        binding.recyclerMain.layoutManager = LinearLayoutManager(this)
        binding.recyclerMain.adapter = channelRowAdapter

        setupSidebar()
        observeAuthAndLoad()
        checkUpdatesOnce()
    }

    private fun checkUpdatesOnce() {
        if (updateChecked) return
        updateChecked = true
        lifecycleScope.launch {
            val info = AppUpdater.checkForUpdate()
            if (info != null && !isFinishing) {
                showUpdateDialog(info)
            }
        }
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val title = if (info.versionName.isNotBlank()) {
            "Actualización disponible (v${info.versionName})"
        } else {
            "Actualización disponible"
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(info.notes)
            .setPositiveButton("Actualizar ahora") { _, _ ->
                startUpdateDownload(info.apkUrl)
            }
            .setNegativeButton("Más tarde", null)
            .show()
    }

    private fun startUpdateDownload(apkUrl: String) {
        val progressDialog = AlertDialog.Builder(this)
            .setTitle("Descargando actualización...")
            .setMessage("0%")
            .setCancelable(false)
            .create()
        progressDialog.show()

        lifecycleScope.launch {
            val ok = AppUpdater.downloadAndInstall(this@MainActivity, apkUrl) { pct ->
                progressDialog.setMessage("Descargando: $pct%")
            }
            if (!isFinishing) {
                progressDialog.dismiss()
                if (!ok) {
                    Toast.makeText(
                        this@MainActivity,
                        "No se pudo descargar la actualización",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        qrLaunched = false
        if (tdlibRepo.isReady() && !isSearchMode && channelRowAdapter.itemCount == 0) {
            loadChannelRows()
        }
    }

    private fun observeAuthAndLoad() {
        lifecycleScope.launch {
            tdlibRepo.authState.collectLatest { state ->
                when (state) {
                    is TdlibAuthState.Connecting -> {
                        binding.tvSourceLabel.text = "Connecting..."
                        binding.tvEmptyState.text = "Conectando con Telegram..."
                        binding.tvEmptyState.visibility = View.VISIBLE
                    }
                    is TdlibAuthState.WaitQrScan,
                    is TdlibAuthState.WaitPassword -> {
                        binding.tvSourceLabel.text = "Sin vincular"
                        if (!qrLaunched) {
                            qrLaunched = true
                            startActivity(Intent(this@MainActivity, QrLoginActivity::class.java))
                        }
                    }
                    is TdlibAuthState.Ready -> {
                        binding.tvSourceLabel.text = "Connected"
                        if (!isSearchMode) {
                            loadChannelRows()
                        }
                    }
                    is TdlibAuthState.Error -> {
                        binding.tvSourceLabel.text = "Error"
                        binding.tvEmptyState.text = state.message
                        binding.tvEmptyState.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun setupSidebar() {
        binding.btnChannels.setOnClickListener {
            isSearchMode = false
            binding.searchContainer.visibility = View.GONE
            binding.recyclerMain.layoutManager = LinearLayoutManager(this)
            binding.recyclerMain.adapter = channelRowAdapter
            loadChannelRows()
        }

        binding.btnSearch.setOnClickListener {
            isSearchMode = !isSearchMode
            if (isSearchMode) {
                binding.searchContainer.visibility = View.VISIBLE
                binding.recyclerMain.layoutManager = GridLayoutManager(this, 3)
                binding.recyclerMain.adapter = searchVideoAdapter
                binding.etSearch.requestFocus()
            } else {
                binding.searchContainer.visibility = View.GONE
                binding.recyclerMain.layoutManager = LinearLayoutManager(this)
                binding.recyclerMain.adapter = channelRowAdapter
                loadChannelRows()
            }
        }

        binding.btnClearCache.setOnClickListener {
            val freed = (application as JonaGramApp).clearAllCaches()
            Toast.makeText(
                this,
                "Caché limpiada (${FormatUtils.formatFileSize(freed)} liberados)",
                Toast.LENGTH_SHORT
            ).show()
        }

        binding.btnAccount.setOnClickListener {
            startActivity(Intent(this, QrLoginActivity::class.java))
        }

        binding.btnRunSearch.setOnClickListener { runSearch() }
        binding.etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                runSearch()
                true
            } else {
                false
            }
        }
    }

    private fun loadChannelRows() {
        if (!tdlibRepo.isReady()) return
        val preloaded = tdlibRepo.preloadedRows
        if (preloaded != null) {
            tdlibRepo.preloadedRows = null
            channelRowAdapter.submitList(preloaded)
            binding.tvEmptyState.visibility = if (preloaded.isEmpty()) View.VISIBLE else View.GONE
            return
        }

        binding.tvEmptyState.text = "Cargando canales de video..."
        binding.tvEmptyState.visibility = View.VISIBLE
        lifecycleScope.launch {
            val rows = tdlibRepo.getChannelsWithVideos(
                sortOrder = SortOrder.RECENT,
                hideEmpty = true,
                maxChats = 6,
                videosPerChannel = 30
            )
            channelRowAdapter.submitList(rows)
            binding.tvEmptyState.text = "No se encontraron canales con videos."
            binding.tvEmptyState.visibility = if (rows.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun runSearch() {
        val query = binding.etSearch.text?.toString().orEmpty()
        lifecycleScope.launch {
            val results = tdlibRepo.searchVideos(query)
            searchVideoAdapter.submitList(results)
            binding.tvEmptyState.text = "Sin resultados para \"$query\""
            binding.tvEmptyState.visibility = if (results.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openChat(chat: TelegramChat) {
        val intent = Intent(this, ChatVideosActivity::class.java).apply {
            putExtra(ChatVideosActivity.EXTRA_CHAT_ID, chat.id)
            putExtra(ChatVideosActivity.EXTRA_CHAT_TITLE, chat.title)
        }
        startActivity(intent)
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
