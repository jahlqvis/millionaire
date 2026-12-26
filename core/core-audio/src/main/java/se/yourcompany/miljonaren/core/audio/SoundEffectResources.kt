package se.yourcompany.miljonaren.core.audio

internal data class SoundEffectSpec(
    val fileName: String,
    val volume: Float = 1f,
    val rate: Float = 1f
)

internal object SoundEffectResources {
    val specByEffect: Map<SoundEffect, SoundEffectSpec> = mapOf(
        SoundEffect.ANSWER_SELECTED to SoundEffectSpec("answer_selected", volume = 0.85f),
        SoundEffect.ANSWER_CORRECT to SoundEffectSpec("answer_correct"),
        SoundEffect.ANSWER_WRONG to SoundEffectSpec("answer_wrong"),
        SoundEffect.TIME_UP to SoundEffectSpec("time_up"),
        SoundEffect.GAME_COMPLETE to SoundEffectSpec("game_complete"),
        SoundEffect.TIMER_TICK to SoundEffectSpec("timer_tick", volume = 0.55f),
        SoundEffect.TIMER_TICK_URGENT to SoundEffectSpec("timer_tick_urgent", volume = 0.85f),
        SoundEffect.TURN_START to SoundEffectSpec("turn_start", volume = 0.75f),
        SoundEffect.LIFELINE_USED to SoundEffectSpec("lifeline_used", volume = 0.85f)
    )
}
