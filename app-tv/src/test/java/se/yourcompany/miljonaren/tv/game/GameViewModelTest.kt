package se.yourcompany.miljonaren.tv.game

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import se.yourcompany.miljonaren.core.audio.SoundEffect
import se.yourcompany.miljonaren.domain.model.AnswerOption
import se.yourcompany.miljonaren.domain.model.Difficulty
import se.yourcompany.miljonaren.domain.model.GameResult
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.GameHistoryEntry
import se.yourcompany.miljonaren.domain.model.Question
import se.yourcompany.miljonaren.domain.model.QuestionTheme
import se.yourcompany.miljonaren.domain.model.LifelineType
import se.yourcompany.miljonaren.domain.model.PlayerHistoryResult
import se.yourcompany.miljonaren.domain.usecase.ApplyFiftyFiftyUseCase
import se.yourcompany.miljonaren.domain.usecase.AdvanceTurnUseCase
import se.yourcompany.miljonaren.domain.usecase.FinishGameUseCase
import se.yourcompany.miljonaren.domain.usecase.GameHistoryRepository
import se.yourcompany.miljonaren.domain.usecase.GetNextQuestionUseCase
import se.yourcompany.miljonaren.domain.usecase.QuestionRepository
import se.yourcompany.miljonaren.domain.usecase.SaveCompletedGameUseCase
import se.yourcompany.miljonaren.domain.usecase.StartGameUseCase
import se.yourcompany.miljonaren.domain.usecase.SubmitAnswerUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun startGame_loadsFirstQuestionIntoUiState() = runTest {
        val viewModel = createViewModel(questionCount = 6)

        viewModel.startGame(listOf("Anna", "Bengt"))

        val state = viewModel.uiState.value
        assertNotNull(state.session)
        assertEquals("Fråga 1", state.currentQuestion?.textSv)
        assertNull(state.result)
        assertFalse(state.answerLocked)
        assertNull(state.remainingOptionIds)
    }

    @Test
    fun startGame_usesSelectedRounds() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        viewModel.startGame(listOf("Anna"), maxRounds = 3)
        assertEquals(3, viewModel.uiState.value.session?.maxRounds)
    }

    @Test
    fun startGame_loadsOnlyTheSelectedTheme() = runTest {
        val repository = object : QuestionRepository {
            var selected = "general"
            override fun getQuestionThemes() = listOf(QuestionTheme("space", "Rymden"), QuestionTheme("general", "Blandat"))
            override fun selectQuestionTheme(themeId: String) { selected = themeId }
            override fun getNextUnusedQuestion(askedIds: Set<String>) = Question(
                id = selected,
                textSv = "Fråga i $selected",
                options = listOf("A", "B", "C", "D").map { AnswerOption(it, it) },
                correctOptionId = "A",
                category = "Test",
                difficulty = Difficulty.EASY
            )
        }
        val viewModel = GameViewModel(
            getNextQuestionUseCase = GetNextQuestionUseCase(repository),
            turnIntroDelayMs = 0L
        )
        assertEquals(listOf("space", "general"), viewModel.questionThemes.map { it.id })
        viewModel.startGame(listOf("Anna"))
        assertEquals("Fråga i general", viewModel.uiState.value.currentQuestion?.textSv)
        viewModel.startGame(listOf("Anna"), themeId = "space")
        assertEquals("Fråga i space", viewModel.uiState.value.currentQuestion?.textSv)
        val sessionId = viewModel.uiState.value.session?.id
        assertThrows(IllegalArgumentException::class.java) {
            viewModel.startGame(listOf("Anna"), themeId = "missing")
        }
        assertEquals(sessionId, viewModel.uiState.value.session?.id)
        viewModel.startGame(listOf("Anna"), themeId = "general")
        assertEquals("Fråga i general", viewModel.uiState.value.currentQuestion?.textSv)
    }

    @Test
    fun answerFeedback_remainsVisibleForFiveSeconds() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna"))
        viewModel.submitAnswer("B")

        advanceTimeBy(4_999L)
        assertEquals(AnswerFeedback.WRONG, viewModel.uiState.value.answerFeedback)
        assertEquals("A", viewModel.uiState.value.currentQuestion?.correctOptionId)
        advanceTimeBy(1L)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.answerFeedback)
        assertEquals("Fråga 2", viewModel.uiState.value.currentQuestion?.textSv)
    }

    @Test
    fun timer_pausesAndResumesThenTimesOutWithoutScoring() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals(25_000L, viewModel.uiState.value.remainingTimerMs)

        viewModel.pauseGame()
        advanceTimeBy(40_000L)
        runCurrent()
        assertEquals(25_000L, viewModel.uiState.value.remainingTimerMs)
        assertFalse(viewModel.uiState.value.answerLocked)

        viewModel.resumeGame()
        runCurrent()
        advanceTimeBy(25_000L)
        runCurrent()
        assertEquals(AnswerFeedback.TIMEOUT, viewModel.uiState.value.answerFeedback)
        assertEquals(0, viewModel.uiState.value.session?.players?.first()?.score)
        assertTrue(viewModel.uiState.value.answerLocked)
        advanceTimeBy(5_000L)
        runCurrent()
        assertEquals("Fråga 2", viewModel.uiState.value.currentQuestion?.textSv)
        assertEquals(30_000L, viewModel.uiState.value.remainingTimerMs)
        viewModel.restartGame()
    }

    @Test
    fun submitAnswer_recordsSelectedOptionForFeedbackHighlighting() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        viewModel.startGame(listOf("Anna"))

        viewModel.submitAnswer("B")

        assertEquals("B", viewModel.uiState.value.selectedOptionId)
        assertEquals(AnswerFeedback.WRONG, viewModel.uiState.value.answerFeedback)

        advanceTimeBy(1_000L)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.selectedOptionId)
    }

    @Test
    fun timer_emitsTicksDuringFinalTenSeconds() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.audioEvents.collect { sounds.add(it) }
        }
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()

        advanceTimeBy(19_000L)
        runCurrent()
        assertEquals(0, sounds.count { it == SoundEffect.TIMER_TICK })

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1, sounds.count { it == SoundEffect.TIMER_TICK })

        advanceTimeBy(4_000L)
        runCurrent()
        assertEquals(5, sounds.count { it == SoundEffect.TIMER_TICK })

        viewModel.restartGame()
    }

    @Test
    fun timeout_emitsTimeUpSound() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.audioEvents.collect { sounds.add(it) }
        }
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()
        advanceTimeBy(30_000L)
        runCurrent()
        assertEquals(AnswerFeedback.TIMEOUT, viewModel.uiState.value.answerFeedback)
        assertTrue(sounds.contains(SoundEffect.TIME_UP))
        assertFalse(sounds.contains(SoundEffect.ANSWER_WRONG))
        viewModel.restartGame()
    }

    @Test
    fun lifelineUse_emitsLifelineSound() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.audioEvents.collect { sounds.add(it) }
        }
        viewModel.startGame(listOf("Anna"))
        viewModel.useFiftyFifty()
        runCurrent()
        viewModel.useAdvice(LifelineType.AUDIENCE)
        runCurrent()
        assertEquals(2, sounds.count { it == SoundEffect.LIFELINE_USED })
    }

    @Test
    fun timer_emitsUrgentTicksDuringFinalThreeSeconds() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.audioEvents.collect { sounds.add(it) }
        }
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()

        advanceTimeBy(26_000L)
        runCurrent()
        assertEquals(0, sounds.count { it == SoundEffect.TIMER_TICK_URGENT })
        assertEquals(7, sounds.count { it == SoundEffect.TIMER_TICK })

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(1, sounds.count { it == SoundEffect.TIMER_TICK_URGENT })

        advanceTimeBy(2_500L)
        runCurrent()
        assertEquals(6, sounds.count { it == SoundEffect.TIMER_TICK_URGENT })
        viewModel.restartGame()
    }

    @Test
    fun advanceRevealNow_movesToNextQuestionImmediately() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna", "Bengt"))
        viewModel.submitAnswer("A")
        runCurrent()
        assertEquals(AnswerFeedback.CORRECT, viewModel.uiState.value.answerFeedback)

        viewModel.advanceRevealNow()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Fråga 2", state.currentQuestion?.textSv)
        assertEquals("Bengt", state.session?.activePlayer?.name)
        assertNull(state.answerFeedback)
        assertFalse(state.answerLocked)
    }

    @Test
    fun turnIntro_isShownBeforeQuestionTimerStarts() = runTest {
        val viewModel = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 1_000L,
            turnIntroDelayMs = 1_500L
        )
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) {
            viewModel.audioEvents.collect { sounds.add(it) }
        }
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()

        assertTrue(viewModel.uiState.value.isTurnIntroVisible)
        assertEquals(30_000L, viewModel.uiState.value.remainingTimerMs)
        assertEquals(listOf(SoundEffect.TURN_START), sounds)

        advanceTimeBy(1_500L)
        runCurrent()
        assertFalse(viewModel.uiState.value.isTurnIntroVisible)

        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(29_000L, viewModel.uiState.value.remainingTimerMs)
        viewModel.restartGame()
    }

    @Test
    fun gameStats_trackLongestStreakAndFastestAnswer() = runTest {
        var now = 0L
        val viewModel = createViewModel(
            questionCount = 5,
            answerRevealDelayMs = 0L,
            clockMs = { now }
        )
        viewModel.startGame(listOf("Anna"))

        now = 2_000L
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        now = 2_500L
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        now = 3_000L
        viewModel.submitAnswer("B")
        advanceUntilIdle()
        now = 4_000L
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        now = 5_000L
        viewModel.submitAnswer("A")
        advanceUntilIdle()

        val stats = viewModel.uiState.value.stats
        assertNotNull(viewModel.uiState.value.result)
        assertEquals("Anna", stats.longestStreak?.playerName)
        assertEquals(2, stats.longestStreak?.bestStreak)
        assertEquals("Anna", stats.fastestAnswer?.playerName)
        assertEquals(500L, stats.fastestAnswer?.elapsedMs)
    }

    @Test
    fun pauseDuringReveal_preservesRemainingRevealTime() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna"))
        viewModel.submitAnswer("A")
        runCurrent()
        advanceTimeBy(2_000L)
        runCurrent()
        viewModel.pauseGame()
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals("Fråga 1", viewModel.uiState.value.currentQuestion?.textSv)
        assertEquals(AnswerFeedback.CORRECT, viewModel.uiState.value.answerFeedback)
        viewModel.resumeGame()
        runCurrent()
        advanceTimeBy(3_000L)
        runCurrent()
        assertEquals("Fråga 2", viewModel.uiState.value.currentQuestion?.textSv)
    }

    @Test
    fun restartGame_cancelsPendingAnswerReveal() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna"))
        viewModel.submitAnswer("A")
        viewModel.restartGame()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.session)
        assertNull(viewModel.uiState.value.result)
    }

    @Test
    fun removedAnswer_cannotBeSubmitted() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        viewModel.startGame(listOf("Anna"))
        viewModel.useFiftyFifty()
        viewModel.submitAnswer("C")
        assertFalse(viewModel.uiState.value.answerLocked)
        assertNull(viewModel.uiState.value.answerFeedback)
    }

    @Test
    fun advice_pausesTimerAndSurvivesPauseUntilDismissed() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 5_000L)
        viewModel.startGame(listOf("Anna"), timerEnabled = true)
        runCurrent()
        advanceTimeBy(5_000L)
        runCurrent()
        viewModel.useFiftyFifty()
        viewModel.useAdvice(LifelineType.AUDIENCE)
        assertTrue(viewModel.uiState.value.advice?.suggestedOptionId in setOf("A", "B"))
        viewModel.submitAnswer("A")
        assertFalse(viewModel.uiState.value.answerLocked)
        advanceTimeBy(40_000L)
        runCurrent()
        assertEquals(25_000L, viewModel.uiState.value.remainingTimerMs)

        viewModel.pauseGame()
        viewModel.resumeGame()
        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(25_000L, viewModel.uiState.value.remainingTimerMs)
        viewModel.dismissAdvice()
        runCurrent()
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(24_000L, viewModel.uiState.value.remainingTimerMs)
        viewModel.useAdvice(LifelineType.AUDIENCE)
        assertNull(viewModel.uiState.value.advice)
        viewModel.restartGame()
    }

    @Test
    fun submitAnswer_correctAnswerSetsFeedbackAndIncrementsScore() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.audioEvents.collect { sounds.add(it) } }
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.submitAnswer("A")

        val state = viewModel.uiState.value
        assertEquals(AnswerFeedback.CORRECT, state.answerFeedback)
        assertTrue(state.answerLocked)
        assertEquals(1, state.session?.players?.first()?.score)

        advanceTimeBy(1_000L)
        advanceUntilIdle()

        val advanced = viewModel.uiState.value
        assertNull(advanced.answerFeedback)
        assertFalse(advanced.answerLocked)
        assertEquals("Bengt", advanced.session?.activePlayer?.name)
        assertNull(advanced.remainingOptionIds)
        assertEquals(listOf(SoundEffect.ANSWER_SELECTED, SoundEffect.ANSWER_CORRECT), sounds)
        assertTrue(viewModel.audioEvents.replayCache.isEmpty())
    }

    @Test
    fun submitAnswer_wrongAnswerKeepsScoreUnchanged() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 1_000L)
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.audioEvents.collect { sounds.add(it) } }
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.submitAnswer("B")

        val state = viewModel.uiState.value
        assertEquals(AnswerFeedback.WRONG, state.answerFeedback)
        assertEquals(0, state.session?.players?.first()?.score)
        runCurrent()
        assertEquals(listOf(SoundEffect.ANSWER_SELECTED, SoundEffect.ANSWER_WRONG), sounds)
    }

    @Test
    fun submitAnswer_afterRevealAdvancesToNextPlayer() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 500L)
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.submitAnswer("A")
        advanceTimeBy(500L)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Bengt", state.session?.activePlayer?.name)
        assertEquals(1, state.session?.currentRound)
        assertEquals("Fråga 2", state.currentQuestion?.textSv)
    }

    @Test
    fun useFiftyFifty_keepsOnlyTwoOptionIds() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.useFiftyFifty()

        val state = viewModel.uiState.value
        assertEquals(setOf("A", "B"), state.remainingOptionIds)
    }

    @Test
    fun useFiftyFifty_cannotBeUsedTwiceBySamePlayer() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.useFiftyFifty()
        val first = viewModel.uiState.value.remainingOptionIds

        viewModel.useFiftyFifty()
        val second = viewModel.uiState.value.remainingOptionIds

        assertEquals(first, second)
    }

    @Test
    fun useFiftyFifty_resetsOnNextQuestion() = runTest {
        val viewModel = createViewModel(questionCount = 6, answerRevealDelayMs = 500L)
        viewModel.startGame(listOf("Anna", "Bengt"))
        viewModel.useFiftyFifty()
        assertNotNull(viewModel.uiState.value.remainingOptionIds)

        viewModel.submitAnswer("A")
        advanceTimeBy(500L)
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.remainingOptionIds)
    }

    @Test
    fun finalRoundTransitionsToResults() = runTest {
        val fakeHistoryRepository = FakeGameHistoryRepository()
        val viewModel = createViewModel(
            questionCount = 5,
            answerRevealDelayMs = 0L,
            gameHistoryRepository = fakeHistoryRepository
        )
        val sounds = mutableListOf<SoundEffect>()
        backgroundScope.launch(start = CoroutineStart.UNDISPATCHED) { viewModel.audioEvents.collect { sounds.add(it) } }
        viewModel.startGame(listOf("Anna"))

        repeat(5) {
            viewModel.submitAnswer("A")
            advanceUntilIdle()
            runCurrent()
        }

        val state = viewModel.uiState.value
        assertNotNull(state.result)
        assertNull(state.currentQuestion)
        assertEquals(5, state.result?.winner?.score)
        assertEquals(1, fakeHistoryRepository.savedSessionIds.size)
        assertEquals(1, sounds.count { it == SoundEffect.GAME_COMPLETE })
    }

    @Test
    fun tiedGame_playsTieBreakBeforeSavingWinner() = runTest {
        val history = FakeGameHistoryRepository()
        val viewModel = createViewModel(questionCount = 12, gameHistoryRepository = history)
        viewModel.startGame(listOf("Anna", "Bengt"))
        repeat(10) {
            viewModel.submitAnswer("A")
            advanceUntilIdle()
        }
        assertNull(viewModel.uiState.value.result)
        assertEquals(1, viewModel.uiState.value.session?.tieBreak?.round)
        assertTrue(history.savedSessionIds.isEmpty())
        viewModel.submitAnswer("B")
        advanceUntilIdle()
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        val result = viewModel.uiState.value.result!!
        assertEquals("Bengt", result.winner?.name)
        assertEquals(listOf(5, 5), result.rankedPlayers.map { it.score })
        assertEquals(1, history.savedSessionIds.size)
    }

    @Test
    fun questionUsage_isRecordedOnlyWhenGameCompletes() = runTest {
        val repository = FakeQuestionRepository(5)
        val viewModel = GameViewModel(
            getNextQuestionUseCase = GetNextQuestionUseCase(repository),
            answerRevealDelayMs = 0L,
            turnIntroDelayMs = 0L
        )
        viewModel.startGame(listOf("Anna"))
        viewModel.restartGame()
        assertEquals(0, repository.completedGames)
        viewModel.startGame(listOf("Anna"))
        repeat(5) {
            viewModel.submitAnswer("A")
            advanceUntilIdle()
        }
        assertEquals(1, repository.completedGames)
    }

    @Test
    fun restartGame_clearsAllUiState() = runTest {
        val viewModel = createViewModel(questionCount = 6)
        viewModel.startGame(listOf("Anna", "Bengt"))

        viewModel.restartGame()

        val state = viewModel.uiState.value
        assertNull(state.session)
        assertNull(state.currentQuestion)
        assertNull(state.remainingOptionIds)
        assertNull(state.answerFeedback)
        assertFalse(state.answerLocked)
        assertNull(state.result)
    }

    @Test
    fun pausedGame_isSavedAndRestoredAcrossViewModelRecreation() = runTest {
        val store = InMemorySavedGameStore()
        val first = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            savedGameStore = store
        )
        first.startGame(listOf("Anna", "Bengt"), maxRounds = 3, timerEnabled = true)
        runCurrent()
        advanceTimeBy(2_000L)
        runCurrent()
        assertEquals(28_000L, first.uiState.value.remainingTimerMs)
        first.pauseGame()
        assertNotNull(store.load())

        val restored = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            savedGameStore = store
        )
        val state = restored.uiState.value
        assertTrue(state.isPaused)
        assertEquals("general", state.themeId)
        assertEquals("Fråga 1", state.currentQuestion?.textSv)
        assertEquals(28_000L, state.remainingTimerMs)
        assertEquals(3, state.session?.maxRounds)
        assertEquals(listOf("Anna", "Bengt"), state.session?.players?.map { it.name })
        assertNull(state.result)

        restored.resumeGame()
        runCurrent()
        assertFalse(restored.uiState.value.isPaused)
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(27_000L, restored.uiState.value.remainingTimerMs)
        restored.restartGame()
    }

    @Test
    fun revealInProgress_isSavedAndContinuedAfterRestore() = runTest {
        val store = InMemorySavedGameStore()
        val first = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            savedGameStore = store
        )
        first.startGame(listOf("Anna"))
        first.submitAnswer("A")
        advanceTimeBy(1_000L)
        runCurrent()
        assertTrue(first.uiState.value.answerLocked)
        first.onAppBackgrounded()

        val restored = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            savedGameStore = store
        )
        val restoredState = restored.uiState.value
        assertTrue(restoredState.isPaused)
        assertTrue(restoredState.answerLocked)
        assertEquals(AnswerFeedback.CORRECT, restoredState.answerFeedback)
        assertEquals("A", restoredState.selectedOptionId)
        assertEquals(1, restoredState.session?.players?.first()?.score)
        assertEquals("Fråga 1", restoredState.currentQuestion?.textSv)

        restored.resumeGame()
        runCurrent()
        advanceTimeBy(4_001L)
        runCurrent()
        assertEquals("Fråga 2", restored.uiState.value.currentQuestion?.textSv)
        assertNull(restored.uiState.value.answerFeedback)
        restored.restartGame()
    }

    @Test
    fun finishedGame_clearsSavedSnapshot() = runTest {
        val store = InMemorySavedGameStore()
        val viewModel = createViewModel(
            questionCount = 1,
            answerRevealDelayMs = 0L,
            savedGameStore = store
        )
        viewModel.startGame(listOf("Anna"), maxRounds = 3)
        assertNotNull(store.load())
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.result)
        assertNull(store.load())
    }

    @Test
    fun invalidSnapshot_isDiscardedAndCleared() = runTest {
        val invalid = SavedGame(
            session = StartGameUseCase()(listOf("Anna")).copy(currentQuestionId = "other"),
            currentQuestion = Question(
                id = "q1",
                textSv = "Fråga 1",
                options = listOf("A", "B", "C", "D").map { AnswerOption(it, "Alt $it") },
                correctOptionId = "A",
                category = "Test",
                difficulty = Difficulty.EASY
            )
        )
        var cleared = false
        val store = object : SavedGameStore {
            var current: SavedGame? = invalid
            override fun load(): SavedGame? = current
            override fun save(game: SavedGame) { current = game }
            override fun clear() { current = null; cleared = true }
        }
        val viewModel = createViewModel(questionCount = 6, savedGameStore = store)
        assertNull(viewModel.uiState.value.session)
        assertTrue(cleared)
    }

    @Test
    fun answerFeedback_remainsVisibleForSevenSecondsWhenQuestionHasExplanation() = runTest {
        val viewModel = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            explanationSv = "Fakta om svaret."
        )
        viewModel.startGame(listOf("Anna"))
        viewModel.submitAnswer("A")

        advanceTimeBy(6_999L)
        assertEquals(AnswerFeedback.CORRECT, viewModel.uiState.value.answerFeedback)
        assertEquals("Fråga 1", viewModel.uiState.value.currentQuestion?.textSv)
        advanceTimeBy(1L)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.answerFeedback)
        assertEquals("Fråga 2", viewModel.uiState.value.currentQuestion?.textSv)
        viewModel.restartGame()
    }

    @Test
    fun revealInProgressWithExplanation_keepsLongerRevealAfterRestore() = runTest {
        val store = InMemorySavedGameStore()
        val first = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            explanationSv = "Fakta om svaret.",
            savedGameStore = store
        )
        first.startGame(listOf("Anna"))
        first.submitAnswer("A")
        advanceTimeBy(1_000L)
        runCurrent()
        first.pauseGame()

        val restored = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 5_000L,
            explanationSv = "Fakta om svaret.",
            savedGameStore = store
        )
        restored.resumeGame()
        runCurrent()
        advanceTimeBy(5_999L)
        runCurrent()
        assertEquals(AnswerFeedback.CORRECT, restored.uiState.value.answerFeedback)
        assertEquals("Fråga 1", restored.uiState.value.currentQuestion?.textSv)
        advanceTimeBy(1L)
        runCurrent()
        assertEquals("Fråga 2", restored.uiState.value.currentQuestion?.textSv)
        restored.restartGame()
    }

    @Test
    fun questionOutcomes_recordCorrectAndWrongAnswersForReview() = runTest {
        val viewModel = createViewModel(
            questionCount = 6,
            answerRevealDelayMs = 0L,
            explanationSv = "Fakta om svaret."
        )
        viewModel.startGame(listOf("Anna", "Bengt"), maxRounds = 3)

        viewModel.submitAnswer("A")
        advanceUntilIdle()
        viewModel.submitAnswer("B")
        advanceUntilIdle()
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        viewModel.submitAnswer("A")
        advanceUntilIdle()
        viewModel.submitAnswer("B")
        advanceUntilIdle()
        viewModel.submitAnswer("A")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertNotNull(state.result)
        val outcomes = state.stats.questionOutcomes
        assertEquals(6, outcomes.size)
        assertEquals(listOf(true, false, true, true, false, true), outcomes.map { it.isCorrect })

        val first = outcomes.first()
        assertEquals("Anna", first.playerName)
        assertEquals("q1", first.questionId)
        assertEquals("Fråga 1", first.questionText)
        assertEquals("Test", first.category)
        assertEquals("A", first.selectedOptionId)
        assertEquals("Alternativ A", first.selectedAnswerText)
        assertEquals("A", first.correctOptionId)
        assertEquals("Alternativ A", first.correctAnswerText)
        assertEquals("Fakta om svaret.", first.explanationText)
        assertFalse(first.isTimeout)

        val wrong = outcomes[1]
        assertEquals("Bengt", wrong.playerName)
        assertEquals("B", wrong.selectedOptionId)
        assertEquals("Alternativ B", wrong.selectedAnswerText)
        assertFalse(wrong.isCorrect)
    }

    @Test
    fun timeoutOutcome_recordsTimeoutWithoutSelectedAnswer() = runTest {
        val viewModel = createViewModel(questionCount = 3, answerRevealDelayMs = 0L)
        viewModel.startGame(listOf("Anna"), maxRounds = 3, timerEnabled = true)
        repeat(3) {
            advanceTimeBy(30_000L)
            runCurrent()
        }

        val state = viewModel.uiState.value
        assertNotNull(state.result)
        val outcomes = state.stats.questionOutcomes
        assertEquals(3, outcomes.size)
        assertTrue(outcomes.all { it.isTimeout && !it.isCorrect })
        assertTrue(outcomes.all { it.selectedOptionId == null && it.selectedAnswerText == null })
        assertTrue(outcomes.all { it.correctAnswerText == "Alternativ A" })
        viewModel.restartGame()
    }

    @Test
    fun pausedSnapshot_restoresThemeAndQuestionOutcomes() = runTest {
        class ThemeRepository : QuestionRepository {
            var selected = "general"
            override fun getQuestionThemes() = listOf(
                QuestionTheme("general", "Blandat"),
                QuestionTheme("space", "Rymden")
            )
            override fun selectQuestionTheme(themeId: String) {
                require(themeId == "general" || themeId == "space")
                selected = themeId
            }
            override fun getNextUnusedQuestion(askedIds: Set<String>): Question {
                val index = askedIds.size + 1
                return Question(
                    id = "$selected-q$index",
                    textSv = "Fråga $index",
                    options = listOf("A", "B", "C", "D").map { AnswerOption(it, "Alternativ $it") },
                    correctOptionId = "A",
                    category = "Test",
                    difficulty = Difficulty.EASY
                )
            }
        }

        val store = InMemorySavedGameStore()
        val firstRepository = ThemeRepository()
        val first = GameViewModel(
            getNextQuestionUseCase = GetNextQuestionUseCase(firstRepository),
            answerRevealDelayMs = 5_000L,
            turnIntroDelayMs = 0L,
            savedGameStore = store
        )
        first.startGame(listOf("Anna", "Bengt"), maxRounds = 3, themeId = "space")
        first.submitAnswer("B")
        first.pauseGame()
        assertEquals("space", first.uiState.value.themeId)
        assertEquals(1, store.load()?.stats?.questionOutcomes?.size)

        val restoredRepository = ThemeRepository()
        val restored = GameViewModel(
            getNextQuestionUseCase = GetNextQuestionUseCase(restoredRepository),
            answerRevealDelayMs = 5_000L,
            turnIntroDelayMs = 0L,
            savedGameStore = store
        )
        val state = restored.uiState.value
        assertEquals("space", restoredRepository.selected)
        assertEquals("space", state.themeId)
        assertTrue(state.isPaused)
        assertEquals(1, state.stats.questionOutcomes.size)
        assertEquals("space-q1", state.stats.questionOutcomes.single().questionId)
        assertFalse(state.stats.questionOutcomes.single().isCorrect)
        restored.restartGame()
    }

    private fun createViewModel(
        questionCount: Int,
        answerRevealDelayMs: Long = 0L,
        explanationSv: String? = null,
        gameHistoryRepository: GameHistoryRepository = FakeGameHistoryRepository(),
        turnIntroDelayMs: Long = 0L,
        clockMs: () -> Long = { 0L },
        savedGameStore: SavedGameStore = InMemorySavedGameStore()
    ): GameViewModel {
        val repository = FakeQuestionRepository(questionCount, explanationSv)
        return GameViewModel(
            startGameUseCase = StartGameUseCase(),
            getNextQuestionUseCase = GetNextQuestionUseCase(repository),
            applyFiftyFiftyUseCase = ApplyFiftyFiftyUseCase(),
            submitAnswerUseCase = SubmitAnswerUseCase(),
            advanceTurnUseCase = AdvanceTurnUseCase(),
            finishGameUseCase = FinishGameUseCase(),
            saveCompletedGameUseCase = SaveCompletedGameUseCase(gameHistoryRepository),
            answerRevealDelayMs = answerRevealDelayMs,
            turnIntroDelayMs = turnIntroDelayMs,
            clockMs = clockMs,
            savedGameStore = savedGameStore
        )
    }

    private class FakeQuestionRepository(
        questionCount: Int,
        explanationSv: String? = null
    ) : QuestionRepository {
        var completedGames = 0
        private val questions = (1..questionCount).map { index ->
            Question(
                id = "q$index",
                textSv = "Fråga $index",
                options = listOf(
                    AnswerOption(id = "A", textSv = "Alternativ A"),
                    AnswerOption(id = "B", textSv = "Alternativ B"),
                    AnswerOption(id = "C", textSv = "Alternativ C"),
                    AnswerOption(id = "D", textSv = "Alternativ D")
                ),
                correctOptionId = "A",
                category = "Test",
                difficulty = Difficulty.EASY,
                explanationSv = explanationSv
            )
        }

        override fun getNextUnusedQuestion(askedIds: Set<String>): Question? {
            return questions.firstOrNull { it.id !in askedIds }
        }

        override fun recordCompletedGame() { completedGames++ }
    }

    private class FakeGameHistoryRepository : GameHistoryRepository {
        val savedSessionIds = mutableListOf<String>()

        override suspend fun saveCompletedGame(
            session: GameSession,
            result: GameResult,
            completedAtEpochMs: Long
        ) {
            savedSessionIds += session.id
        }

        override suspend fun getRecentGames(): List<GameHistoryEntry> = emptyList()

        override suspend fun getResultsForSession(sessionId: String): List<PlayerHistoryResult> = emptyList()

        override suspend fun pruneHistory(limit: Int) = Unit

        override suspend fun clearHistory() = Unit
    }
}
