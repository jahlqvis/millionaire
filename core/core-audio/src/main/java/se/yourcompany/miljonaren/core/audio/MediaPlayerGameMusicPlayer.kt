package se.yourcompany.miljonaren.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer

/** Loops the bundled ambient track. Missing assets are ignored so the app stays stable. */
class MediaPlayerGameMusicPlayer(
    context: Context
) : GameMusicPlayer {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null

    override fun start() {
        val existing = player
        if (existing != null) {
            if (!existing.isPlaying) {
                runCatching { existing.start() }
            }
            return
        }
        val resId = appContext.resources.getIdentifier(MUSIC_ASSET, "raw", appContext.packageName)
        if (resId == 0) return
        val created = MediaPlayer.create(
            appContext,
            resId,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            0
        ) ?: return
        created.isLooping = true
        created.setVolume(MUSIC_VOLUME, MUSIC_VOLUME)
        runCatching { created.start() }
        player = created
    }

    override fun stop() {
        val existing = player ?: return
        if (existing.isPlaying) {
            runCatching { existing.pause() }
        }
    }

    override fun release() {
        player?.let { existing ->
            runCatching { existing.stop() }
            runCatching { existing.release() }
        }
        player = null
    }

    private companion object {
        const val MUSIC_ASSET = "music_ambient"
        const val MUSIC_VOLUME = 0.35f
    }
}
