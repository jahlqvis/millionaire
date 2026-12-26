package se.yourcompany.miljonaren.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build

/**
 * Loops the bundled chiptune tracks. Requests audio focus, ducks when asked, and
 * ignores missing assets so the app stays stable.
 */
class MediaPlayerGameMusicPlayer(
    context: Context
) : GameMusicPlayer {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var player: MediaPlayer? = null
    private var track = GameMusicTrack.GAMEPLAY
    private var wantPlaying = false
    private var hasAudioFocus = false
    private var ducked = false
    private var focusDucked = false
    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                focusDucked = false
                applyVolume()
                if (wantPlaying) startPlayback()
            }
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                pausePlayback()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                focusDucked = true
                applyVolume()
            }
            else -> Unit
        }
    }

    override fun start() {
        wantPlaying = true
        if (!hasAudioFocus) {
            hasAudioFocus = requestAudioFocus()
        }
        if (hasAudioFocus) startPlayback()
    }

    override fun stop() {
        wantPlaying = false
        pausePlayback()
        abandonAudioFocus()
    }

    override fun setDucked(ducked: Boolean) {
        if (this.ducked == ducked) return
        this.ducked = ducked
        applyVolume()
    }

    override fun setTrack(track: GameMusicTrack) {
        if (this.track == track) return
        this.track = track
        if (player != null) {
            releasePlayer()
            if (wantPlaying && hasAudioFocus) startPlayback()
        }
    }

    override fun release() {
        wantPlaying = false
        abandonAudioFocus()
        releasePlayer()
    }

    private fun startPlayback() {
        val existing = player
        if (existing != null) {
            if (!existing.isPlaying) runCatching { existing.start() }
            return
        }
        val resId = appContext.resources.getIdentifier(track.assetName, "raw", appContext.packageName)
        if (resId == 0) return
        val created = MediaPlayer.create(appContext, resId, musicAttributes(), 0) ?: return
        created.isLooping = true
        player = created
        applyVolume()
        runCatching { created.start() }
    }

    private fun pausePlayback() {
        val existing = player ?: return
        if (existing.isPlaying) runCatching { existing.pause() }
    }

    private fun releasePlayer() {
        player?.let { existing ->
            runCatching { existing.stop() }
            runCatching { existing.release() }
        }
        player = null
    }

    private fun applyVolume() {
        val volume = if (ducked || focusDucked) DUCKED_VOLUME else MUSIC_VOLUME
        player?.let { existing -> runCatching { existing.setVolume(volume, volume) } }
    }

    private fun musicAttributes(): AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private fun requestAudioFocus(): Boolean {
        val manager = audioManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(musicAttributes())
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(focusListener)
                .build()
            focusRequest = request
            manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } else {
            @Suppress("DEPRECATION")
            manager.requestAudioFocus(
                focusListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        }
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { request -> runCatching { manager.abandonAudioFocusRequest(request) } }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            runCatching { manager.abandonAudioFocus(focusListener) }
        }
        hasAudioFocus = false
    }

    private companion object {
        const val MUSIC_VOLUME = 0.35f
        const val DUCKED_VOLUME = 0.12f
    }
}
