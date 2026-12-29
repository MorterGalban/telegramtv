package com.jonagram.tv.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import coil.load
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.R
import com.jonagram.tv.data.SortOrder
import com.jonagram.tv.data.SplashBackgroundStore
import com.jonagram.tv.data.SplashMediaType
import com.jonagram.tv.data.tdlib.TdlibAuthState
import com.jonagram.tv.databinding.ActivitySplashBinding
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pantalla de carga:
 * - Usa fondo personalizado desde Mensajes guardados (imagen o video < 10s),
 *   o el video predeterminado, con respaldo automático al fondo oscuro si falla o tarda.
 * - Precarga la lista de chats con videos y entra directo a Selección de chat.
 */
class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding
    private var splashPlayer: ExoPlayer? = null
    private var navigated = false
    private var preloadStarted = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var videoTimeoutRunnable: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)
        hideSystemUi()

        setupSplashBackground()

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
                            val chats = tdlibRepo.getChats(
                                sortOrder = SortOrder.RECENT,
                                hideEmpty = true
                            )
                            tdlibRepo.preloadedChats = chats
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

    private fun setupSplashBackground() {
        val selection = SplashBackgroundStore.getSelection(this)
        when (selection.type) {
            SplashMediaType.IMAGE -> {
                binding.splashPlayerView.visibility = View.GONE
                binding.splashImageView.visibility = View.VISIBLE
                binding.splashImageView.load(File(selection.localPath)) {
                    size(1280, 720)
                    bitmapConfig(Bitmap.Config.RGB_565)
                    crossfade(false)
                    listener(
                        onError = { _, _ -> fallbackToDarkBackground() }
                    )
                }
            }
            SplashMediaType.VIDEO -> {
                startSplashVideo(Uri.fromFile(File(selection.localPath)))
            }
            SplashMediaType.DEFAULT -> {
                startSplashVideo(Uri.parse("android.resource://$packageName/${R.raw.splash_bg}"))
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun startSplashVideo(uri: Uri) {
        try {
            binding.splashImageView.visibility = View.GONE
            binding.splashPlayerView.visibility = View.VISIBLE

            val renderersFactory = DefaultRenderersFactory(this)
                .setEnableDecoderFallback(true)

            val exo = ExoPlayer.Builder(this, renderersFactory).build().apply {
                repeatMode = Player.REPEAT_MODE_ALL
                volume = 0f
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_READY) {
                            cancelVideoTimeout()
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        fallbackToDarkBackground()
                    }
                })
                setMediaItem(MediaItem.fromUri(uri))
                prepare()
                playWhenReady = true
            }
            splashPlayer = exo
            binding.splashPlayerView.player = exo

            // Respaldo automático si el video tarda en preparar (> 2.5s) sin bloquear el inicio
            val timeout = Runnable {
                val p = splashPlayer
                if (p != null && p.playbackState != Player.STATE_READY) {
                    fallbackToDarkBackground()
                }
            }
            videoTimeoutRunnable = timeout
            mainHandler.postDelayed(timeout, 2_500L)
        } catch (_: Throwable) {
            fallbackToDarkBackground()
        }
    }

    private fun cancelVideoTimeout() {
        videoTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        videoTimeoutRunnable = null
    }

    private fun fallbackToDarkBackground() {
        cancelVideoTimeout()
        releasePlayer()
        binding.splashPlayerView.visibility = View.GONE
        binding.splashImageView.visibility = View.GONE
    }

    private fun goToMain() {
        if (navigated) return
        navigated = true
        cancelVideoTimeout()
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
        cancelVideoTimeout()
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
