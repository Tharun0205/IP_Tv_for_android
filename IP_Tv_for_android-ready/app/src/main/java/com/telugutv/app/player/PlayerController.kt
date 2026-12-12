package com.telugutv.app.player

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.telugutv.app.Constants
import com.telugutv.app.data.Channel

data class PlaybackUi(
    val buffering: Boolean = false,
    val playing: Boolean = false,
    val error: String? = null,
    val note: String? = null,
)

/**
 * Owns a single ExoPlayer instance that is re-used for every channel switch
 * (no re-creation on zoom/zap) and released when the player screen is left or
 * the app goes to the background.
 *
 * Streams that fail with a temporary network error are retried automatically.
 */
class PlayerController(private val app: Application) {

    private val handler = Handler(Looper.getMainLooper())

    var player: ExoPlayer? by mutableStateOf(null)
        private set

    var ui: PlaybackUi by mutableStateOf(PlaybackUi())
        private set

    var current: Channel? = null
        private set

    private var playerMode = -1
    private var retries = 0
    private var hlsHint = false
    private var triedHls = false
    private var sourceIndex = 0

    private val retryRunnable = Runnable { start() }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> ui = ui.copy(buffering = true)
                Player.STATE_READY -> {
                    retries = 0
                    ui = ui.copy(buffering = false, error = null, note = null)
                }
                else -> ui = ui.copy(buffering = false)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            ui = ui.copy(playing = isPlaying)
        }

        override fun onPlayerError(error: PlaybackException) {
            handleError(error)
        }
    }

    /** Start playing [channel]. No-op if it is already the active channel (unless [force]). */
    fun play(channel: Channel, bufferMode: Int, force: Boolean = false) {
        if (!force && current?.id == channel.id && player != null) return
        handler.removeCallbacks(retryRunnable)
        current = channel
        retries = 0
        hlsHint = false
        triedHls = false
        sourceIndex = 0
        ensurePlayer(bufferMode)
        start()
    }

    fun retry(bufferMode: Int) {
        current?.let { play(it, bufferMode, force = true) }
    }

    fun togglePause() {
        player?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    /** Frees decoder/network resources. [current] is kept so playback can resume. */
    fun release() {
        handler.removeCallbacks(retryRunnable)
        player?.let {
            it.removeListener(listener)
            it.release()
        }
        player = null
        playerMode = -1
        ui = PlaybackUi()
    }

    private fun ensurePlayer(mode: Int): ExoPlayer {
        val existing = player
        if (existing != null && playerMode == mode) return existing
        existing?.let {
            it.removeListener(listener)
            it.release()
        }
        val created = createPlayer(mode)
        player = created
        playerMode = mode
        return created
    }

    private fun createPlayer(mode: Int): ExoPlayer {
        // min buffer, max buffer, buffer before start, buffer after a stall (ms)
        val loadControl = when (mode) {
            0 -> DefaultLoadControl.Builder().setBufferDurationsMs(1500, 15000, 1000, 1500)
            2 -> DefaultLoadControl.Builder().setBufferDurationsMs(15000, 60000, 5000, 10000)
            else -> DefaultLoadControl.Builder().setBufferDurationsMs(5000, 30000, 2500, 5000)
        }.build()

        val renderers = DefaultRenderersFactory(app).setEnableDecoderFallback(true)

        val audio = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        return ExoPlayer.Builder(app, renderers)
            .setLoadControl(loadControl)
            .setAudioAttributes(audio, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also {
                it.addListener(listener)
                it.playWhenReady = true
            }
    }

    private fun start() {
        val channel = current ?: return
        val p = player ?: return

        val sources = channel.sources
        val source = sources[sourceIndex.coerceIn(0, sources.size - 1)]

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent(source.userAgent ?: Constants.DEFAULT_USER_AGENT)
        source.referrer?.let { httpFactory.setDefaultRequestProperties(mapOf("Referer" to it)) }

        val item = MediaItem.Builder()
            .setUri(source.url)
            .apply {
                if (hlsHint || source.url.contains(".m3u8", ignoreCase = true)) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                }
            }
            .build()

        ui = ui.copy(buffering = true, error = null)
        p.setMediaSource(DefaultMediaSourceFactory(httpFactory).createMediaSource(item))
        p.prepare()
        p.playWhenReady = true
    }

    private fun handleError(error: PlaybackException) {
        val p = player ?: return
        val channel = current ?: return

        when {
            error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW -> {
                p.seekToDefaultPosition()
                p.prepare()
            }

            // URL has no ".m3u8" but may still be HLS – try once as HLS.
            !triedHls && !hlsHint && !channel.sources[sourceIndex.coerceIn(0, channel.sources.size - 1)].url.contains(".m3u8", ignoreCase = true) &&
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED -> {
                triedHls = true
                hlsHint = true
                start()
            }

            isTransient(error) && retries < MAX_RETRIES -> {
                retries++
                ui = ui.copy(buffering = true, note = "Reconnecting ($retries/$MAX_RETRIES)…")
                handler.removeCallbacks(retryRunnable)
                handler.postDelayed(retryRunnable, 1500L * retries)
            }

            // This stream is dead – try the next backup stream of the same channel.
            sourceIndex < channel.sources.size - 1 -> {
                sourceIndex++
                retries = 0
                hlsHint = false
                triedHls = false
                ui = ui.copy(
                    buffering = true,
                    note = "Trying backup stream ${sourceIndex + 1}/${channel.sources.size}…",
                )
                handler.removeCallbacks(retryRunnable)
                handler.post(retryRunnable)
            }

            else -> {
                ui = ui.copy(buffering = false, error = describe(error), note = null)
            }
        }
    }

    private fun isTransient(e: PlaybackException): Boolean {
        val http = e.cause as? HttpDataSource.InvalidResponseCodeException
        if (http != null) return http.responseCode >= 500
        return e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            e.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            e.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
    }

    private fun describe(e: PlaybackException): String {
        val http = e.cause as? HttpDataSource.InvalidResponseCodeException
        if (http != null) {
            return when (http.responseCode) {
                401, 403 -> "Access denied (HTTP ${http.responseCode}). This stream may be geo-restricted or need authorisation, which this app does not bypass."
                404, 410 -> "This stream is no longer available (HTTP ${http.responseCode})."
                else -> "The stream server returned HTTP ${http.responseCode}."
            }
        }
        return when (e.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_IO_UNSPECIFIED ->
                "Can't reach the stream. Check your internet connection – or the channel may be offline."

            PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED ->
                "This stream is in an unsupported or invalid format."

            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
                "Your TV can't decode this video format."

            else -> "Playback error (${e.errorCodeName})."
        }
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}
