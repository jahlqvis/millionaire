package se.yourcompany.miljonaren.core.audio

enum class GameMusicTrack(val assetName: String) {
    GAMEPLAY("music_ambient"),
    TIEBREAK("music_tiebreak")
}

interface GameMusicPlayer {
    fun start()
    fun stop()
    fun release()
    fun setDucked(ducked: Boolean)
    fun setTrack(track: GameMusicTrack)
}
