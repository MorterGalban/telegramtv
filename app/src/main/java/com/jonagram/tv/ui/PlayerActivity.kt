package com.jonagram.tv.ui

import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.jonagram.tv.JonaGramApp
import com.jonagram.tv.data.PlaybackPlaylist
import com.jonagram.tv.data.PlaybackProgressStore
import com.jonagram.tv.data.tdlib.TdlibDataSource
import com.jonagram.tv.databinding.ActivityPlayerBinding
import com.jonagram.tv.util.FormatUtils
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Reproductor Media3 / ExoPlayer optimizado para TV 720p con 96 MB de heap y Mali-450 MP.
 * - Guarda automáticamente el progreso cada 3 segundos para reanudar tras cortes de luz o salida.
 * - OK: Pausa/Play, Izquierda/Derecha: -10s/+10s, Back: Guarda y sale.
 */
class PlayerActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_VIDEO_ID = "extra_video_id"
        const val EXTRA_VIDEO_URL = "extra_video_url"
        const val EXTRA_VIDEO_TITLE = "extra_video_title"
        private const val SEEK_STEP_MS = 10_000L
    }

    private lateinit var binding: ActivityPlayerBinding
    private var player: ExoPlayer? = null
    private var videoId: Long = 0L
    private var progressJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        hideSystemUi()

        videoId = intent.getLongExtra(EXTRA_VIDEO_ID, 0L)
        val url = intent.getStringExtra(EXTRA_VIDEO_URL).orEmpty()
        val title = intent.getStringExtra(EXTRA_VIDEO_TITLE).orEmpty()

        // Libera RAM de miniaturas antes de iniciar el decodificador de video (heap 96 MB)
        (application as? JonaGramApp)?.clearMemoryOnly()

        binding.tvPlayerTitle.text = title
        initPlayer(url)
    }

    @OptIn(UnstableApi::class)
    private fun initPlayer(url: String) {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                4_000,
                12_000,
                1_500,
                2_500
            )
            .setTargetBufferBytes(6 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()

        val trackSelector = DefaultTrackSelector(this).apply {
            setParameters(
                buildUponParameters()
                    .setMaxVideoSize(1280, 720)
            )
        }

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setAllowedVideoJoiningTimeMs(5_000L)

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build().apply {
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            }

        player = exo
        binding.playerView.player = exo
        binding.playerView.controllerShowTimeoutMs = 2500
        binding.playerView.setControllerVisibilityListener(
            androidx.media3.ui.PlayerView.ControllerVisibilityListener { visibility ->
                binding.playerTopOverlay.visibility = visibility
            }
        )

        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    saveCurrentProgress()
                    val next = PlaybackPlaylist.nextOrNull()
                    if (next != null) {
                        playNextItem(next.id, next.streamUrl, next.title)
                    } else {
                        // Sin pantalla negra al terminar: vuelve a reproducir inmediatamente
                        exo.seekTo(0L)
                        exo.playWhenReady = true
                    }
                }
            }
        })

        if (url.isNotBlank()) {
            loadVideoIntoPlayer(exo, videoId, url)
            exo.prepare()
            exo.playWhenReady = true
            startProgressSaver()
        }
    }

    @OptIn(UnstableApi::class)
    private fun loadVideoIntoPlayer(exo: ExoPlayer, id: Long, url: String) {
        if (url.startsWith("tdlib://")) {
            val tdlibRepo = (application as JonaGramApp).tdlibRepository
            val factory = DataSource.Factory { TdlibDataSource(tdlibRepo) }
            val mediaSource = ProgressiveMediaSource.Factory(factory)
                .createMediaSource(MediaItem.fromUri(url))
            exo.setMediaSource(mediaSource)
        } else {
            exo.setMediaItem(MediaItem.fromUri(url))
        }

        val savedPos = PlaybackProgressStore.getSavedPosition(this, id)
        if (savedPos > 3_000L) {
            exo.seekTo(savedPos)
            val sec = (savedPos / 1000L).toInt()
            Toast.makeText(
                this,
                "Reanudando desde ${FormatUtils.formatDuration(sec)}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun playNextItem(nextId: Long, nextUrl: String, nextTitle: String) {
        val exo = player ?: return
        exo.stop()
        videoId = nextId
        binding.tvPlayerTitle.text = nextTitle
        Toast.makeText(this, "Siguiente: $nextTitle", Toast.LENGTH_SHORT).show()
        loadVideoIntoPlayer(exo, nextId, nextUrl)
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun startProgressSaver() {
        progressJob?.cancel()
        progressJob = lifecycleScope.launch {
            while (isActive) {
                saveCurrentProgress()
                delay(3_000L)
            }
        }
    }

    private fun saveCurrentProgress() {
        val exo = player ?: return
        val pos = exo.currentPosition
        val dur = exo.duration
        if (pos > 0L) {
            PlaybackProgressStore.saveProgress(this, videoId, pos, dur)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val exo = player
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_ENTER,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                    if (exo != null) {
                        exo.playWhenReady = !exo.playWhenReady
                        binding.playerView.showController()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_LEFT,
                KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    if (exo != null) {
                        val target = (exo.currentPosition - SEEK_STEP_MS).coerceAtLeast(0L)
                        exo.seekTo(target)
                        binding.playerView.showController()
                        return true
                    }
                }
                KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    if (exo != null) {
                        val duration = exo.duration
                        val target = if (duration > 0) {
                            (exo.currentPosition + SEEK_STEP_MS).coerceAtMost(duration)
                        } else {
                            exo.currentPosition + SEEK_STEP_MS
                        }
                        exo.seekTo(target)
                        binding.playerView.showController()
                        return true
                    }
                }
                KeyEvent.KEYCODE_BACK -> {
                    releaseAndCleanup()
                    finish()
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        saveCurrentProgress()
        super.onPause()
    }

    override fun onStop() {
        saveCurrentProgress()
        super.onStop()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        releaseAndCleanup()
        super.onDestroy()
    }

    private fun releaseAndCleanup() {
        progressJob?.cancel()
        progressJob = null
        saveCurrentProgress()
        player?.stop()
        player?.release()
        player = null
        binding.playerView.player = null
        (application as? JonaGramApp)?.clearMemoryAndVideoBuffer()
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
