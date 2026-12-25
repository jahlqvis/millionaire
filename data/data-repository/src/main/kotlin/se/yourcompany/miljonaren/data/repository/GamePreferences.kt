package se.yourcompany.miljonaren.data.repository

import android.content.Context
import se.yourcompany.miljonaren.domain.usecase.GameSettingsStore

class GamePreferences(context: Context) : GameSettingsStore {
    private val preferences = context.applicationContext.getSharedPreferences("game_settings", Context.MODE_PRIVATE)

    override var historyLimit: Int
        get() = preferences.getInt("history_limit", 100).coerceIn(1, 1000)
        set(value) {
            require(value in 1..1000)
            preferences.edit().putInt("history_limit", value).apply()
        }

    override var soundEnabled: Boolean
        get() = preferences.getBoolean("sound_enabled", true)
        set(value) { preferences.edit().putBoolean("sound_enabled", value).apply() }

    override var musicEnabled: Boolean
        get() = preferences.getBoolean("music_enabled", true)
        set(value) { preferences.edit().putBoolean("music_enabled", value).apply() }

    override var lastPlayerNames: List<String>
        get() {
            val count = preferences.getInt("player_name_count", 0).coerceIn(0, MAX_PLAYER_NAMES)
            return (0 until count).mapNotNull { index ->
                preferences.getString("player_name_$index", null)?.takeIf { it.isNotBlank() }
            }
        }
        set(value) {
            val names = value.map { it.trim() }.filter { it.isNotEmpty() }.take(MAX_PLAYER_NAMES)
            val editor = preferences.edit()
            editor.putInt("player_name_count", names.size)
            for (index in 0 until MAX_PLAYER_NAMES) {
                if (index < names.size) {
                    editor.putString("player_name_$index", names[index])
                } else {
                    editor.remove("player_name_$index")
                }
            }
            editor.apply()
        }

    private companion object {
        const val MAX_PLAYER_NAMES = 4
    }
}
