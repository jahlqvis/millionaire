package se.yourcompany.miljonaren.tv.game

import android.content.Context
import com.google.gson.Gson
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.usecase.LifelineAdvice

data class SavedGameStats(
    val currentStreaks: Map<String, Int> = emptyMap(),
    val bestStreaks: Map<String, Int> = emptyMap(),
    val fastestAnswerMs: Long? = null,
    val fastestAnswerPlayerName: String? = null,
    val revealRemainingMs: Long = 0L,
    val questionOutcomes: List<QuestionOutcome>? = null
)

data class SavedGame(
    val session: GameSession,
    val currentQuestion: Question,
    val themeId: String? = null,
    val remainingOptionIds: Set<String>? = null,
    val selectedOptionId: String? = null,
    val answerFeedback: String? = null,
    val answerLocked: Boolean = false,
    val timerEnabled: Boolean = false,
    val remainingTimerMs: Long? = null,
    val advice: LifelineAdvice? = null,
    val stats: SavedGameStats? = SavedGameStats()
)

interface SavedGameStore {
    fun load(): SavedGame?
    fun save(game: SavedGame)
    fun clear()
}

class InMemorySavedGameStore : SavedGameStore {
    private var saved: SavedGame? = null
    override fun load(): SavedGame? = saved
    override fun save(game: SavedGame) { saved = game }
    override fun clear() { saved = null }
}

class SharedPreferencesSavedGameStore(context: Context) : SavedGameStore {
    private val preferences = context.applicationContext
        .getSharedPreferences("saved_game", Context.MODE_PRIVATE)
    private val gson = Gson()

    override fun load(): SavedGame? {
        val raw = preferences.getString(KEY, null) ?: return null
        return runCatching { gson.fromJson(raw, SavedGame::class.java) }
            .getOrElse {
                preferences.edit().remove(KEY).apply()
                null
            }
    }

    override fun save(game: SavedGame) {
        runCatching {
            preferences.edit().putString(KEY, gson.toJson(game)).apply()
        }
    }

    override fun clear() {
        preferences.edit().remove(KEY).apply()
    }

    private companion object {
        const val KEY = "snapshot"
    }
}
