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
            difficulty = Difficulty.EASY,
            explanationSv = "Stockholm är Sveriges huvudstad sedan 1634."
        )
        val game = SavedGame(
            session = session,
            currentQuestion = question,
            themeId = "general",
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
                revealRemainingMs = 4_000L,
                questionOutcomes = listOf(
                    QuestionOutcome(
                        playerId = "p1",
                        playerName = "Anna",
                        questionId = "q001",
                        questionText = "Vad är huvudstaden i Sverige?",
                        category = "Geografi",
                        selectedOptionId = "A",
                        selectedAnswerText = "Stockholm",
                        correctOptionId = "A",
                        correctAnswerText = "Stockholm",
                        isCorrect = true,
                        isTimeout = false,
                        explanationText = "Stockholm är Sveriges huvudstad sedan 1634."
                    )
                )
            )
        )

        val gson = Gson()
        val json = gson.toJson(game)
        val restored = gson.fromJson(json, SavedGame::class.java)

        assertEquals(game, restored)
    }

    @Test
    fun savedGameWithoutNewFields_restoresWithLegacyDefaults() {
        val legacyJson = """
            {
              "session": {
                "id": "s1",
                "players": [{"id":"p1","name":"Anna","score":0}],
                "currentPlayerIndex": 0,
                "currentRound": 1,
                "maxRounds": 3,
                "askedQuestionIds": ["q1"],
                "currentQuestionId": "q1",
                "usedLifelinesByPlayer": {},
                "status": "IN_PROGRESS"
              },
              "currentQuestion": {
                "id": "q1",
                "textSv": "Fråga?",
                "options": [
                  {"id":"A","textSv":"A"},
                  {"id":"B","textSv":"B"},
                  {"id":"C","textSv":"C"},
                  {"id":"D","textSv":"D"}
                ],
                "correctOptionId": "A",
                "category": "Test",
                "difficulty": "EASY"
              }
            }
        """.trimIndent()

        val restored = Gson().fromJson(legacyJson, SavedGame::class.java)

        assertEquals(null, restored.themeId)
        assertEquals(null, restored.stats)
        assertEquals(null, restored.currentQuestion.explanationSv)
    }
}
