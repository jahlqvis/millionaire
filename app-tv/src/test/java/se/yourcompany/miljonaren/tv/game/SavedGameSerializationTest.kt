package se.yourcompany.miljonaren.tv.game

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test
import se.yourcompany.miljonaren.domain.model.AnswerOption
import se.yourcompany.miljonaren.domain.model.Difficulty
import se.yourcompany.miljonaren.domain.model.LifelineType
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.usecase.LifelineAdvice
import se.yourcompany.miljonaren.domain.usecase.StartGameUseCase

class SavedGameSerializationTest {
    @Test
    fun savedGame_roundTripsThroughGson() {
        val session = StartGameUseCase()(listOf("Anna", "Bengt"), maxRounds = 3).copy(
            currentQuestionId = "q001",
            askedQuestionIds = setOf("q001"),
            usedLifelinesByPlayer = mapOf("p1" to setOf(LifelineType.FIFTY_FIFTY)),
            currentPlayerIndex = 1
        )
        val question = Question(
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
        )
        val game = SavedGame(
            session = session,
            currentQuestion = question,
            remainingOptionIds = setOf("A", "B"),
            selectedOptionId = "A",
            answerFeedback = AnswerFeedback.CORRECT.name,
            answerLocked = true,
            timerEnabled = true,
            remainingTimerMs = 12_345L,
            advice = LifelineAdvice(
                type = LifelineType.AUDIENCE,
                suggestedOptionId = "A",
                audiencePercentages = mapOf("A" to 55, "B" to 25, "C" to 12, "D" to 8),
                confidencePercent = 80
            ),
            stats = SavedGameStats(
                currentStreaks = mapOf("p1" to 2, "p2" to 0),
                bestStreaks = mapOf("p1" to 3),
                fastestAnswerMs = 1_200L,
                fastestAnswerPlayerName = "Anna",
                revealRemainingMs = 4_000L
            )
        )

        val gson = Gson()
        val json = gson.toJson(game)
        val restored = gson.fromJson(json, SavedGame::class.java)

        assertEquals(game, restored)
    }
}
