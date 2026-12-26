package se.yourcompany.miljonaren.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

class SoundPoolGameAudioPlayer(
    context: Context
) : GameAudioPlayer {

    private val appContext = context.applicationContext
    private val loadedSoundIds = mutableSetOf<Int>()
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(8)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIdByEffect: Map<SoundEffect, Int>

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                synchronized(loadedSoundIds) { loadedSoundIds.add(sampleId) }
            }
        }
        soundIdByEffect = SoundEffectResources.specByEffect.mapNotNull { (effect, spec) ->
            val resId = appContext.resources.getIdentifier(spec.fileName, "raw", appContext.packageName)
            if (resId == 0) {
                null
            } else {
                effect to soundPool.load(appContext, resId, 1)
            }
        }.toMap()
    }

    override fun play(soundEffect: SoundEffect) {
        val soundId = soundIdByEffect[soundEffect] ?: return
        val isLoaded = synchronized(loadedSoundIds) { soundId in loadedSoundIds }
        if (!isLoaded) return
        val spec = SoundEffectResources.specByEffect[soundEffect] ?: return
        soundPool.play(
            soundId,
            spec.volume,
            spec.volume,
            1,
            0,
            spec.rate
        )
    }

    override fun release() {
        soundPool.release()
    }
}
