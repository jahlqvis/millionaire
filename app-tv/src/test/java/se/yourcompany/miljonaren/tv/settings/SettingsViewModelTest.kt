package se.yourcompany.miljonaren.tv.settings

import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import se.yourcompany.miljonaren.domain.model.FlaggedQuestion
import se.yourcompany.miljonaren.domain.model.GameHistoryEntry
import se.yourcompany.miljonaren.domain.model.GameResult
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.PlayerHistoryResult
import se.yourcompany.miljonaren.domain.usecase.FlaggedQuestionStore
import se.yourcompany.miljonaren.domain.usecase.GameHistoryRepository
import se.yourcompany.miljonaren.domain.usecase.GameSettingsStore
import se.yourcompany.miljonaren.tv.game.MainDispatcherRule

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun settings_saveSoundAndPruneWhenLimitChanges() = runTest {
        val store = FakeStore()
        val history = FakeHistory()
        val viewModel = SettingsViewModel(store, history, FakeFlaggedStore())
        assertEquals(100, viewModel.state.value.historyLimit)
        viewModel.setSoundEnabled(false)
        viewModel.setMusicEnabled(false)
        viewModel.setHistoryLimit(25)
        advanceUntilIdle()
        assertFalse(store.soundEnabled)
        assertFalse(store.musicEnabled)
        assertFalse(viewModel.state.value.musicEnabled)
        assertEquals(25, store.historyLimit)
        assertEquals(25, history.prunedTo)
        assertFalse(viewModel.state.value.isBusy)
    }

    @Test
    fun rememberGameSetup_persistsNamesRoundsTimerAndTheme() = runTest {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store, FakeHistory(), FakeFlaggedStore())
        viewModel.rememberGameSetup(
            playerNames = listOf("Anna", "Bengt"),
            roundCount = 10,
            timerEnabled = true,
            themeId = "general"
        )
        assertEquals(listOf("Anna", "Bengt"), store.lastPlayerNames)
        assertEquals(10, store.lastRoundCount)
        assertTrue(store.lastTimerEnabled)
        assertEquals("general", store.lastThemeId)
        val state = viewModel.state.value
        assertEquals(listOf("Anna", "Bengt"), state.lastPlayerNames)
        assertEquals(10, state.lastRoundCount)
        assertTrue(state.lastTimerEnabled)
        assertEquals("general", state.lastThemeId)
        assertEquals(listOf("Anna", "Bengt"), state.knownPlayerNames)
    }

    @Test
    fun rememberGameSetup_accumulatesKnownPlayerNamesWithoutDuplicates() = runTest {
        val store = FakeStore()
        val viewModel = SettingsViewModel(store, FakeHistory(), FakeFlaggedStore())
        viewModel.rememberGameSetup(listOf("Anna", "Bengt"), 5, false, "general")
        viewModel.rememberGameSetup(listOf("Cilla", "anna"), 5, false, "general")
        assertEquals(listOf("Cilla", "anna", "Bengt"), store.knownPlayerNames)
        assertEquals(listOf("Cilla", "anna", "Bengt"), viewModel.state.value.knownPlayerNames)
    }

    @Test
    fun clearHistory_reportsErrors() = runTest {
        val history = FakeHistory().apply { failClear = true }
        val viewModel = SettingsViewModel(FakeStore(), history, FakeFlaggedStore())
        viewModel.clearHistory()
        advanceUntilIdle()
        assertTrue(viewModel.state.value.hasError)
        assertFalse(viewModel.state.value.isBusy)
        history.failClear = false
        viewModel.clearHistory()
        advanceUntilIdle()
        assertTrue(history.cleared)
        assertFalse(viewModel.state.value.hasError)
    }

    @Test
    fun flagQuestion_persistsDeduplicatesAndClears() {
        val flaggedStore = FakeFlaggedStore()
        val viewModel = SettingsViewModel(FakeStore(), FakeHistory(), flaggedStore)
        val first = FlaggedQuestion("q123", "Biologi", "Vad är en cell?", 1_000L)
        val second = FlaggedQuestion("q456", "Historia", "Vem var Gustav Vasa?", 2_000L)
        assertTrue(viewModel.flagQuestion(first))
        assertTrue(viewModel.flagQuestion(second))
        assertFalse(viewModel.flagQuestion(first.copy(flaggedAtEpochMs = 3_000L)))
        assertEquals(listOf(second, first), viewModel.state.value.flaggedQuestions)
        assertEquals(listOf(second, first), flaggedStore.flaggedQuestions)

        viewModel.clearFlaggedQuestions()
        assertTrue(viewModel.state.value.flaggedQuestions.isEmpty())
        assertTrue(flaggedStore.flaggedQuestions.isEmpty())
    }

    @Test
    fun flaggedQuestions_areLoadedOnStart() {
        val flaggedStore = FakeFlaggedStore()
        val existing = FlaggedQuestion("q001", "Geografi", "Vad är huvudstaden i Sverige?", 500L)
        flaggedStore.flaggedQuestions = listOf(existing)
        val viewModel = SettingsViewModel(FakeStore(), FakeHistory(), flaggedStore)
        assertEquals(listOf(existing), viewModel.state.value.flaggedQuestions)
    }

    private class FakeFlaggedStore : FlaggedQuestionStore {
        override var flaggedQuestions: List<FlaggedQuestion> = emptyList()
    }

    private class FakeStore : GameSettingsStore {
        override var historyLimit = 100
        override var soundEnabled = true
        override var musicEnabled = true
        override var lastPlayerNames: List<String> = emptyList()
        override var lastRoundCount = 5
        override var lastTimerEnabled = false
        override var lastThemeId = ""
        override var knownPlayerNames: List<String> = emptyList()
    }

    private class FakeHistory : GameHistoryRepository {
        var prunedTo = 0
        var cleared = false
        var failClear = false
        override suspend fun pruneHistory(limit: Int) { prunedTo = limit }
        override suspend fun clearHistory() { if (failClear) error("database error") else cleared = true }
        override suspend fun getRecentGames(): List<GameHistoryEntry> = emptyList()
        override suspend fun getResultsForSession(sessionId: String): List<PlayerHistoryResult> = emptyList()
        override suspend fun saveCompletedGame(session: GameSession, result: GameResult, completedAtEpochMs: Long) = Unit
    }
}
