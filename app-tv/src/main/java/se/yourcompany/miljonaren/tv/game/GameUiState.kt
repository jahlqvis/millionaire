package se.yourcompany.miljonaren.tv.game

import se.yourcompany.miljonaren.domain.model.GameResult
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.usecase.LifelineAdvice

enum class AnswerFeedback {
    CORRECT,
    WRONG,
    TIMEOUT
}

data class PlayerStreakStat(
    val playerName: String,
    val bestStreak: Int
)

data class FastestAnswerStat(
    val playerName: String,
    val elapsedMs: Long
)

data class QuestionOutcome(
    val playerId: String,
    val playerName: String,
    val questionId: String,
    val questionText: String,
    val category: String,
    val selectedOptionId: String? = null,
    val selectedAnswerText: String? = null,
    val correctOptionId: String,
    val correctAnswerText: String,
    val isCorrect: Boolean,
    val isTimeout: Boolean,
    val explanationText: String? = null
)

data class GameStats(
    val longestStreak: PlayerStreakStat? = null,
    val fastestAnswer: FastestAnswerStat? = null,
    val questionOutcomes: List<QuestionOutcome> = emptyList()
)

data class GameUiState(
    val session: GameSession? = null,
    val themeId: String? = null,
    val currentQuestion: Question? = null,
    val remainingOptionIds: Set<String>? = null,
    val selectedOptionId: String? = null,
    val answerFeedback: AnswerFeedback? = null,
    val answerLocked: Boolean = false,
    val timerEnabled: Boolean = false,
    val remainingTimerMs: Long? = null,
    val isTurnIntroVisible: Boolean = false,
    val isPaused: Boolean = false,
    val advice: LifelineAdvice? = null,
    val result: GameResult? = null,
    val stats: GameStats = GameStats()
)
