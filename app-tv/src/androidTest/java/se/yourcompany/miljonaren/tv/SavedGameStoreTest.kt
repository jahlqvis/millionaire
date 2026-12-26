package se.yourcompany.miljonaren.tv

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import se.yourcompany.miljonaren.domain.model.AnswerOption
import se.yourcompany.miljonaren.domain.model.Difficulty
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.usecase.StartGameUseCase
import se.yourcompany.miljonaren.tv.game.SavedGame
import se.yourcompany.miljonaren.tv.game.SavedGameStats
import se.yourcompany.miljonaren.tv.game.SharedPreferencesSavedGameStore

@RunWith(AndroidJUnit4::class)
class SavedGameStoreTest {
    @Test
    fun savedGameStore_roundTripsAndClears() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SharedPreferencesSavedGameStore(context)
        store.clear()
        val game = SavedGame(
            session = StartGameUseCase()(listOf("Anna", "Bengt"), maxRounds = 3).copy(
                currentQuestionId = "q001",
                askedQuestionIds = setOf("q001")
            ),
            currentQuestion = Question(
                id = "q001",
                textSv = "Vad är huvudstaden i Sverige?",
                options = listOf(
                    AnswerOption("A", "Stockholm"),
                    AnswerOption("B", "Göteborg"),
                    AnswerOption("C", "Malmö"),
                    AnswerOption("D", "Uppsala")
                ),
                correctOptionId = "A",
                category = "Geografi",
                difficulty = Difficulty.EASY
            ),
            timerEnabled = true,
            remainingTimerMs = 20_000L,
            stats = SavedGameStats(bestStreaks = mapOf("p1" to 2))
        )
        store.save(game)
        assertEquals(game, store.load())
        store.clear()
        assertNull(store.load())
    }
}
