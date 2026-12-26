package se.yourcompany.miljonaren.tv.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import se.yourcompany.miljonaren.core.audio.SoundEffect
import se.yourcompany.miljonaren.data.repository.LocalQuestionRepository
import se.yourcompany.miljonaren.domain.model.GameResult
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.GameStatus
import se.yourcompany.miljonaren.domain.model.LifelineType
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.usecase.ApplyFiftyFiftyUseCase
import se.yourcompany.miljonaren.domain.usecase.AdvanceTurnUseCase
import se.yourcompany.miljonaren.domain.usecase.FinishGameUseCase
import se.yourcompany.miljonaren.domain.usecase.GetNextQuestionUseCase
import se.yourcompany.miljonaren.domain.usecase.GetLifelineAdviceUseCase
import se.yourcompany.miljonaren.domain.usecase.NoOpGameHistoryRepository
import se.yourcompany.miljonaren.domain.usecase.SaveCompletedGameUseCase
import se.yourcompany.miljonaren.domain.usecase.StartGameUseCase
import se.yourcompany.miljonaren.domain.usecase.SubmitAnswerUseCase

class GameViewModel(
    private val startGameUseCase: StartGameUseCase = StartGameUseCase(),
    private val getNextQuestionUseCase: GetNextQuestionUseCase =
        GetNextQuestionUseCase(LocalQuestionRepository()),
    private val applyFiftyFiftyUseCase: ApplyFiftyFiftyUseCase = ApplyFiftyFiftyUseCase(),
    private val getLifelineAdviceUseCase: GetLifelineAdviceUseCase = GetLifelineAdviceUseCase(),
    private val submitAnswerUseCase: SubmitAnswerUseCase = SubmitAnswerUseCase(),
    private val advanceTurnUseCase: AdvanceTurnUseCase = AdvanceTurnUseCase(),
    private val finishGameUseCase: FinishGameUseCase = FinishGameUseCase(),
    private val saveCompletedGameUseCase: SaveCompletedGameUseCase =
        SaveCompletedGameUseCase(NoOpGameHistoryRepository()),
    private val answerRevealDelayMs: Long = 5000L,
    private val explanationRevealDelayMs: Long = 7000L,
    private val questionTimeLimitMs: Long = 30_000L,
    private val timerTickWindowMs: Long = 10_000L,
    private val urgentTimerWindowMs: Long = 3_000L,
    private val urgentTickStepMs: Long = 500L,
    private val turnIntroDelayMs: Long = 1500L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val savedGameStore: SavedGameStore = InMemorySavedGameStore()
) : ViewModel() {

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()
    val questionThemes = getNextQuestionUseCase.getQuestionThemes().toList()
    val defaultQuestionThemeId = (questionThemes.firstOrNull { it.id == "general" }
        ?: requireNotNull(questionThemes.firstOrNull()) { "At least one question theme is required" }).id
    // Sound effects are one-shot events and must not replay on activity recreation.
    private val _audioEvents = MutableSharedFlow<SoundEffect>(extraBufferCapacity = 8)
    val audioEvents: SharedFlow<SoundEffect> = _audioEvents.asSharedFlow()
    private var timerJob: Job? = null
    private var revealJob: Job? = null
    private var introJob: Job? = null
    private var revealRemainingMs = 0L
    private val currentStreaks = mutableMapOf<String, Int>()
    private val bestStreaks = mutableMapOf<String, Int>()
    private var fastestAnswerMs: Long? = null
    private var fastestAnswerPlayerName: String? = null
    private var questionShownAtMs = 0L
    private val questionOutcomes = mutableListOf<QuestionOutcome>()

    init {
        restoreSavedGame()
    }

    private fun restoreSavedGame() {
        val saved = runCatching { savedGameStore.load() }.getOrNull() ?: return
        if (!isValidSnapshot(saved)) {
            clearSavedGame()
            return
        }
        val savedStats = saved.stats ?: SavedGameStats()
        currentStreaks.clear()
        currentStreaks.putAll(savedStats.currentStreaks)
        bestStreaks.clear()
        bestStreaks.putAll(savedStats.bestStreaks)
        fastestAnswerMs = savedStats.fastestAnswerMs
        fastestAnswerPlayerName = savedStats.fastestAnswerPlayerName
        revealRemainingMs = if (saved.answerLocked) {
            savedStats.revealRemainingMs.coerceIn(0L, revealDurationMs(saved.currentQuestion))
        } else {
            0L
        }
        questionOutcomes.clear()
        questionOutcomes.addAll(savedStats.questionOutcomes.orEmpty())
        val restoredThemeId = saved.themeId?.takeIf { id ->
            questionThemes.any { it.id == id }
        } ?: defaultQuestionThemeId
        runCatching { getNextQuestionUseCase.selectQuestionTheme(restoredThemeId) }
        // The elapsed-time clock starts fresh when the player resumes after a process restart.
        questionShownAtMs = clockMs()
        _uiState.value = GameUiState(
            session = saved.session,
            themeId = restoredThemeId,
            currentQuestion = saved.currentQuestion,
            remainingOptionIds = saved.remainingOptionIds,
            selectedOptionId = saved.selectedOptionId,
            answerFeedback = saved.answerFeedback?.let { raw ->
                AnswerFeedback.entries.firstOrNull { it.name == raw }
            },
            answerLocked = saved.answerLocked,
            timerEnabled = saved.timerEnabled,
            remainingTimerMs = saved.remainingTimerMs,
            isTurnIntroVisible = false,
            isPaused = true,
            advice = saved.advice,
            result = null,
            stats = buildGameStats(saved.session)
        )
    }

    private fun isValidSnapshot(saved: SavedGame): Boolean {
        val session = saved.session
        val question = saved.currentQuestion
        if (session.status != GameStatus.IN_PROGRESS) return false
        if (session.players.isEmpty() || session.currentPlayerIndex !in session.players.indices) return false
        if (question.options.size != 4 || question.options.none { it.id == question.correctOptionId }) return false
        val questionMatches = session.currentQuestionId == question.id ||
            (saved.answerLocked && session.currentQuestionId == null)
        if (!questionMatches) return false
        if (saved.remainingOptionIds != null && saved.remainingOptionIds.any { id ->
                question.options.none { it.id == id }
            }
        ) return false
        if (saved.answerLocked && saved.answerFeedback == null) return false
        if (saved.answerFeedback != null && saved.answerFeedback !in AnswerFeedback.entries.map { it.name }) return false
        if (saved.timerEnabled && (saved.remainingTimerMs == null || saved.remainingTimerMs < 0L)) return false
        return true
    }

    private fun persistSnapshot() {
        val state = _uiState.value
        val session = state.session
        val question = state.currentQuestion
        if (session == null || question == null || state.result != null || session.status == GameStatus.FINISHED) {
            clearSavedGame()
            return
        }
        runCatching {
            savedGameStore.save(
                SavedGame(
                    session = session,
                    currentQuestion = question,
                    themeId = state.themeId,
                    remainingOptionIds = state.remainingOptionIds,
                    selectedOptionId = state.selectedOptionId,
                    answerFeedback = state.answerFeedback?.name,
                    answerLocked = state.answerLocked,
                    timerEnabled = state.timerEnabled,
                    remainingTimerMs = state.remainingTimerMs,
                    advice = state.advice,
                    stats = SavedGameStats(
                        currentStreaks = currentStreaks.toMap(),
                        bestStreaks = bestStreaks.toMap(),
                        fastestAnswerMs = fastestAnswerMs,
                        fastestAnswerPlayerName = fastestAnswerPlayerName,
                        revealRemainingMs = revealRemainingMs,
                        questionOutcomes = questionOutcomes.toList()
                    )
                )
            )
        }
    }

    private fun clearSavedGame() {
        runCatching { savedGameStore.clear() }
    }

    /** Persist the latest timer/reveal progress when the app goes to the background. */
    fun onAppBackgrounded() {
        persistSnapshot()
    }

    fun startGame(
        playerNames: List<String>,
        maxRounds: Int = 5,
        timerEnabled: Boolean = false,
        themeId: String = defaultQuestionThemeId
    ) {
        val startedSession = startGameUseCase(playerNames, maxRounds)
        require(questionThemes.any { it.id == themeId }) { "Unknown question theme: $themeId" }
        getNextQuestionUseCase.selectQuestionTheme(themeId)
        timerJob?.cancel()
        revealJob?.cancel()
        introJob?.cancel()
        currentStreaks.clear()
        bestStreaks.clear()
        fastestAnswerMs = null
        fastestAnswerPlayerName = null
        revealRemainingMs = 0L
        questionOutcomes.clear()
        questionShownAtMs = clockMs()
        getNextQuestionUseCase.startGame()
        val next = getNextQuestionUseCase(startedSession)

        if (next.question == null) {
            val gameResult = finishGameUseCase(next.updatedSession)
            _uiState.value = GameUiState(
                session = next.updatedSession,
                themeId = themeId,
                result = gameResult,
                stats = buildGameStats(next.updatedSession)
            )
            clearSavedGame()
            _audioEvents.tryEmit(SoundEffect.GAME_COMPLETE)
            persistCompletedGame(next.updatedSession, gameResult)
            return
        }

        _uiState.value = GameUiState(
            session = next.updatedSession,
            themeId = themeId,
            currentQuestion = next.question,
            timerEnabled = timerEnabled,
            remainingTimerMs = if (timerEnabled) questionTimeLimitMs else null
        )
        persistSnapshot()
        beginTurnIntro()
    }

    fun useFiftyFifty() {
        val currentState = _uiState.value
        val activeSession = currentState.session ?: return
        val activeQuestion = currentState.currentQuestion ?: return
        if (currentState.isPaused || currentState.isTurnIntroVisible || currentState.advice != null ||
            currentState.answerLocked || currentState.remainingOptionIds != null
        ) {
            return
        }

        val result = runCatching {
            applyFiftyFiftyUseCase(activeSession, activeQuestion)
        }.getOrNull() ?: return

        _uiState.update {
            it.copy(
                session = result.updatedSession,
                remainingOptionIds = result.remainingOptionIds
            )
        }
        persistSnapshot()
        _audioEvents.tryEmit(SoundEffect.LIFELINE_USED)
    }

    fun useAdvice(type: LifelineType) {
        val state = _uiState.value
        val session = state.session ?: return
        val question = state.currentQuestion ?: return
        if (state.isPaused || state.isTurnIntroVisible || state.answerLocked || state.advice != null) return
        val result = runCatching {
            getLifelineAdviceUseCase(session, question, type, state.remainingOptionIds)
        }.getOrNull() ?: return
        timerJob?.cancel()
        _uiState.update { it.copy(session = result.updatedSession, advice = result.advice) }
        persistSnapshot()
        _audioEvents.tryEmit(SoundEffect.LIFELINE_USED)
    }

    fun dismissAdvice() {
        if (_uiState.value.advice == null) return
        _uiState.update { it.copy(advice = null) }
        persistSnapshot()
        scheduleTimer()
    }

    fun submitAnswer(selectedOptionId: String) {
        submitAnswerOrTimeout(selectedOptionId)
    }

    private fun submitAnswerOrTimeout(selectedOptionId: String?) {
        val currentState = _uiState.value
        val activeSession = currentState.session ?: return
        val activeQuestion = currentState.currentQuestion ?: return
        if (currentState.isPaused || currentState.isTurnIntroVisible || currentState.advice != null || currentState.answerLocked) {
            return
        }
        if (selectedOptionId != null &&
            (activeQuestion.options.none { it.id == selectedOptionId } ||
                currentState.remainingOptionIds?.contains(selectedOptionId) == false)
        ) return

        timerJob?.cancel()
        if (selectedOptionId != null) _audioEvents.tryEmit(SoundEffect.ANSWER_SELECTED)

        val evaluated = submitAnswerUseCase(
            session = activeSession,
            question = activeQuestion,
            selectedOptionId = selectedOptionId
        )

        val activePlayer = activeSession.activePlayer
        val elapsedMs = (clockMs() - questionShownAtMs).coerceAtLeast(0L)
        if (evaluated.isCorrect) {
            val streak = (currentStreaks[activePlayer.id] ?: 0) + 1
            currentStreaks[activePlayer.id] = streak
            if (streak > (bestStreaks[activePlayer.id] ?: 0)) bestStreaks[activePlayer.id] = streak
            if (fastestAnswerMs == null || elapsedMs < fastestAnswerMs!!) {
                fastestAnswerMs = elapsedMs
                fastestAnswerPlayerName = activePlayer.name
            }
        } else {
            currentStreaks[activePlayer.id] = 0
        }

        val selectedAnswerText = activeQuestion.options.firstOrNull { it.id == selectedOptionId }?.textSv
        val correctAnswerText = activeQuestion.options.first { it.id == activeQuestion.correctOptionId }.textSv
        questionOutcomes += QuestionOutcome(
            playerId = activePlayer.id,
            playerName = activePlayer.name,
            questionId = activeQuestion.id,
            questionText = activeQuestion.textSv,
            category = activeQuestion.category,
            selectedOptionId = selectedOptionId,
            selectedAnswerText = selectedAnswerText,
            correctOptionId = activeQuestion.correctOptionId,
            correctAnswerText = correctAnswerText,
            explanationText = activeQuestion.explanationSv,
            isCorrect = evaluated.isCorrect,
            isTimeout = selectedOptionId == null
        )

        _uiState.update {
            it.copy(
                session = evaluated.updatedSession,
                currentQuestion = activeQuestion,
                selectedOptionId = selectedOptionId,
                answerFeedback = when {
                    selectedOptionId == null -> AnswerFeedback.TIMEOUT
                    evaluated.isCorrect -> AnswerFeedback.CORRECT
                    else -> AnswerFeedback.WRONG
                },
                answerLocked = true
            )
        }

        _audioEvents.tryEmit(
            when {
                selectedOptionId == null -> SoundEffect.TIME_UP
                evaluated.isCorrect -> SoundEffect.ANSWER_CORRECT
                else -> SoundEffect.ANSWER_WRONG
            }
        )

        revealRemainingMs = revealDurationMs(activeQuestion)
        persistSnapshot()
        scheduleReveal()
    }

    private fun revealDurationMs(question: Question?): Long =
        if (!question?.explanationSv.isNullOrBlank()) explanationRevealDelayMs else answerRevealDelayMs

    fun pauseGame() {
        if (_uiState.value.session == null || _uiState.value.result != null || _uiState.value.isPaused) return
        _uiState.update { it.copy(isPaused = true) }
        timerJob?.cancel()
        revealJob?.cancel()
        introJob?.cancel()
        persistSnapshot()
    }

    fun resumeGame() {
        if (!_uiState.value.isPaused) return
        _uiState.update { it.copy(isPaused = false) }
        when {
            _uiState.value.isTurnIntroVisible -> beginTurnIntro(playSound = false)
            _uiState.value.answerLocked -> scheduleReveal()
            else -> scheduleTimer()
        }
        persistSnapshot()
    }

    private fun scheduleTimer() {
        val remaining = _uiState.value.remainingTimerMs ?: return
        if (_uiState.value.isPaused || _uiState.value.answerLocked || _uiState.value.advice != null) return
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var left = remaining
            var lastTickSecond: Int? = null
            while (left > 0L) {
                val step = minOf(left, 100L)
                delay(step)
                left -= step
                _uiState.update { it.copy(remainingTimerMs = left) }
                if (left <= timerTickWindowMs) {
                    if (left <= urgentTimerWindowMs) {
                        if (left > 0L && left % urgentTickStepMs == 0L) {
                            _audioEvents.tryEmit(SoundEffect.TIMER_TICK_URGENT)
                        }
                    } else {
                        val secondsLeft = ((left + 999L) / 1000L).toInt()
                        if (secondsLeft != lastTickSecond) {
                            lastTickSecond = secondsLeft
                            _audioEvents.tryEmit(SoundEffect.TIMER_TICK)
                        }
                    }
                }
            }
            submitAnswerOrTimeout(null)
        }
    }

    private fun scheduleReveal() {
        if (_uiState.value.isPaused) return
        revealJob?.cancel()
        revealJob = viewModelScope.launch {
            while (revealRemainingMs > 0L) {
                val step = minOf(revealRemainingMs, 100L)
                delay(step)
                revealRemainingMs -= step
            }
            completeReveal()
        }
    }

    fun advanceRevealNow() {
        val state = _uiState.value
        if (state.isPaused || !state.answerLocked || state.result != null) return
        revealJob?.cancel()
        revealRemainingMs = 0L
        revealJob = viewModelScope.launch { completeReveal() }
    }

    private suspend fun completeReveal() {
        if (_uiState.value.isPaused || !_uiState.value.answerLocked) return
        val currentState = _uiState.value
        val session = currentState.session ?: return
        val progressed = advanceTurnUseCase(session)

        if (progressed.status == GameStatus.FINISHED) {
            val gameResult = finishGameUseCase(progressed)
            getNextQuestionUseCase.recordCompletedGame()
            _uiState.value = GameUiState(
                session = progressed,
                themeId = currentState.themeId,
                remainingOptionIds = null,
                result = gameResult,
                stats = buildGameStats(progressed)
            )
            clearSavedGame()
            _audioEvents.tryEmit(SoundEffect.GAME_COMPLETE)
            persistCompletedGame(progressed, gameResult)
            return
        }

        val next = getNextQuestionUseCase(progressed)
        if (next.question == null || next.updatedSession.status == GameStatus.FINISHED) {
            val gameResult = finishGameUseCase(next.updatedSession)
            getNextQuestionUseCase.recordCompletedGame()
            _uiState.value = GameUiState(
                session = next.updatedSession,
                themeId = currentState.themeId,
                remainingOptionIds = null,
                result = gameResult,
                stats = buildGameStats(next.updatedSession)
            )
            clearSavedGame()
            _audioEvents.tryEmit(SoundEffect.GAME_COMPLETE)
            persistCompletedGame(next.updatedSession, gameResult)
            return
        }

        revealRemainingMs = 0L
        _uiState.value = GameUiState(
            session = next.updatedSession,
            themeId = currentState.themeId,
            currentQuestion = next.question,
            timerEnabled = currentState.timerEnabled,
            remainingTimerMs = if (currentState.timerEnabled) questionTimeLimitMs else null
        )
        persistSnapshot()
        beginTurnIntro()
    }

    private fun beginTurnIntro(playSound: Boolean = true) {
        val delayMs = turnIntroDelayMs
        if (delayMs <= 0L) {
            questionShownAtMs = clockMs()
            scheduleTimer()
            return
        }
        introJob?.cancel()
        _uiState.update { it.copy(isTurnIntroVisible = true) }
        if (playSound) _audioEvents.tryEmit(SoundEffect.TURN_START)
        introJob = viewModelScope.launch {
            delay(delayMs)
            questionShownAtMs = clockMs()
            _uiState.update { it.copy(isTurnIntroVisible = false) }
            scheduleTimer()
        }
    }

    private fun buildGameStats(session: GameSession): GameStats {
        val longestStreak = session.players
            .map { player -> PlayerStreakStat(player.name, bestStreaks[player.id] ?: 0) }
            .filter { it.bestStreak > 0 }
            .maxByOrNull { it.bestStreak }
        val fastest = fastestAnswerMs?.let { elapsed ->
            FastestAnswerStat(fastestAnswerPlayerName ?: "", elapsed)
        }
        return GameStats(
            longestStreak = longestStreak,
            fastestAnswer = fastest,
            questionOutcomes = questionOutcomes.toList()
        )
    }

    fun restartGame() {
        timerJob?.cancel()
        revealJob?.cancel()
        introJob?.cancel()
        currentStreaks.clear()
        bestStreaks.clear()
        fastestAnswerMs = null
        fastestAnswerPlayerName = null
        revealRemainingMs = 0L
        questionOutcomes.clear()
        clearSavedGame()
        _uiState.value = GameUiState()
    }

    private fun persistCompletedGame(
        session: GameSession,
        result: GameResult
    ) {
        viewModelScope.launch {
            saveCompletedGameUseCase(
                session = session,
                result = result
            )
        }
    }
}
