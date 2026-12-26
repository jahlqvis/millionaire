package se.yourcompany.miljonaren.tv.history

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import se.yourcompany.miljonaren.domain.model.GameHistoryEntry
import se.yourcompany.miljonaren.domain.model.GameResult
import se.yourcompany.miljonaren.domain.model.GameSession
import se.yourcompany.miljonaren.domain.model.PlayerHistoryResult
import se.yourcompany.miljonaren.domain.usecase.GameHistoryRepository
import se.yourcompany.miljonaren.domain.usecase.GetGameResultsUseCase
import se.yourcompany.miljonaren.domain.usecase.GetRecentGamesUseCase
import se.yourcompany.miljonaren.tv.game.MainDispatcherRule

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun loadHistory_selectsFirstGameAndItsResults() = runTest {
        val repository = FakeHistoryRepository()
        val viewModel = HistoryViewModel(
            GetRecentGamesUseCase(repository),
            GetGameResultsUseCase(repository)
        )
        viewModel.loadHistory()
        advanceUntilIdle()
        val state = viewModel.state.value
        assertFalse(state.isLoading)
        assertFalse(state.hasError)
        assertEquals(listOf("s1", "s2"), state.games.map { it.sessionId })
        assertEquals("s1", state.selectedSessionId)
        assertEquals(listOf("Anna"), state.selectedResults.map { it.playerName })

        viewModel.selectSession("s2")
        advanceUntilIdle()
        assertEquals("s2", viewModel.state.value.selectedSessionId)
        assertEquals(listOf("Bengt"), viewModel.state.value.selectedResults.map { it.playerName })
    }

    @Test
    fun loadHistory_reportsErrorWhenRepositoryFails() = runTest {
        val repository = FakeHistoryRepository().apply { failRecent = true }
        val viewModel = HistoryViewModel(
            GetRecentGamesUseCase(repository),
            GetGameResultsUseCase(repository)
        )
        viewModel.loadHistory()
        advanceUntilIdle()
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.hasError)
    }

    @Test
    fun selectSession_reportsErrorWhenResultsFail() = runTest {
        val repository = FakeHistoryRepository().apply { failResultsFor = "s2" }
        val viewModel = HistoryViewModel(
            GetRecentGamesUseCase(repository),
            GetGameResultsUseCase(repository)
        )
        viewModel.loadHistory()
        advanceUntilIdle()
        viewModel.selectSession("s2")
        advanceUntilIdle()
        assertTrue(viewModel.state.value.hasError)
        assertEquals("s1", viewModel.state.value.selectedSessionId)
    }

    private class FakeHistoryRepository : GameHistoryRepository {
        var failRecent = false
        var failResultsFor: String? = null

        override suspend fun saveCompletedGame(
            session: GameSession,
            result: GameResult,
            completedAtEpochMs: Long
        ) = Unit

        override suspend fun getRecentGames(): List<GameHistoryEntry> {
            if (failRecent) error("database error")
            return listOf(
                GameHistoryEntry("s1", 2_000L, 2, 5, false, "Anna"),
                GameHistoryEntry("s2", 1_000L, 1, 5, false, "Bengt")
            )
        }

        override suspend fun getResultsForSession(sessionId: String): List<PlayerHistoryResult> {
            if (sessionId == failResultsFor) error("database error")
            return if (sessionId == "s1") {
                listOf(PlayerHistoryResult("s1", "p1", "Anna", 1, 5))
            } else {
                listOf(PlayerHistoryResult("s2", "p1", "Bengt", 1, 4))
            }
        }

        override suspend fun pruneHistory(limit: Int) = Unit
        override suspend fun clearHistory() = Unit
    }
}
