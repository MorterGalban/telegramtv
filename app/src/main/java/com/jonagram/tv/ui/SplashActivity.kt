package com.jonagram.tv.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.R
import com.jonagram.tv.data.SortOrder
import com.jonagram.tv.data.tdlib.TdlibAuthState
import com.jonagram.tv.databinding.ActivitySplashBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Pantalla de carga real: reproduce luffy.mp4 en bucle con ExoPlayer (SurfaceView)
 * y el icono de la app al frente mientras precarga los primeros 6 chats y 30 videos cada uno.
 */
class SplashActivity : AppCompatActivity() {

    companion object {
        private const val PRELOAD_CHATS_COUNT = 6
        private const val PRELOAD_VIDEOS_PER_CHAT = 30
    }

    private lateinit var binding: ActivitySplashBinding
    private var splashPlayer: ExoPlayer? = null
    private var navigated = false
    private var preloadStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        hideSystemUi()

        startSplashVideo()

        val tdlibRepo = (application as JonaGramApp).tdlibRepository
        tdlibRepo.startClient()

        lifecycleScope.launch {
            tdlibRepo.authState.collectLatest { state ->
                when (state) {
                    is TdlibAuthState.Connecting -> {
                        binding.tvSplashStatus.text = "Cargando..."
                    }
                    is TdlibAuthState.WaitQrScan,
                    is TdlibAuthState.WaitPassword -> {
                        goToMain()
                    }
                    is TdlibAuthState.Ready -> {
                        if (!preloadStarted) {
                            preloadStarted = true
                            binding.tvSplashStatus.text = "Cargando..."
                            val rows = tdlibRepo.getChannelsWithVideos(
                                sortOrder = SortOrder.RECENT,
                                hideEmpty = true,
                                maxChats = PRELOAD_CHATS_COUNT,
                                videosPerChannel = PRELOAD_VIDEOS_PER_CHAT
                            )
                            tdlibRepo.preloadedRows = rows
                            goToMain()
                        }
                    }
                    is TdlibAuthState.Error -> {
                        goToMain()
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startSplashVideo() {
        try {
            val uri = Uri.parse("android.resource://$packageName/${R.raw.splash_bg}")
            val renderersFactory = DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true)

            val exo = ExoPlayer.Builder(this, renderersFactory).build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 0f
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
            splashPlayer = exo
            binding.splashPlayerView.player = exo
        } catch (_: Throwable) {
        }
    }

    private fun goToMain() {
        if (navigated) return
        navigated = true
        releasePlayer()
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun releasePlayer() {
        splashPlayer?.stop()
        splashPlayer?.release()
        splashPlayer = null
        binding.splashPlayerView.player = null
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    private fun hideSystemUi() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, binding.root).let { controller ->
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
