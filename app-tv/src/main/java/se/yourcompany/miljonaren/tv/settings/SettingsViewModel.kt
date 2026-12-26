package se.yourcompany.miljonaren.tv.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import se.yourcompany.miljonaren.domain.model.FlaggedQuestion
import se.yourcompany.miljonaren.domain.usecase.FlaggedQuestionStore
import se.yourcompany.miljonaren.domain.usecase.GameHistoryRepository
import se.yourcompany.miljonaren.domain.usecase.GameSettingsStore

data class SettingsState(
    val historyLimit: Int,
    val soundEnabled: Boolean,
    val musicEnabled: Boolean,
    val lastPlayerNames: List<String> = emptyList(),
    val lastRoundCount: Int = 5,
    val lastTimerEnabled: Boolean = false,
    val lastThemeId: String = "",
    val knownPlayerNames: List<String> = emptyList(),
    val flaggedQuestions: List<FlaggedQuestion> = emptyList(),
    val isBusy: Boolean = false,
    val hasError: Boolean = false
)

class SettingsViewModel(
    private val store: GameSettingsStore,
    private val history: GameHistoryRepository,
    private val flaggedStore: FlaggedQuestionStore
) : ViewModel() {
    private val _state = MutableStateFlow(
        SettingsState(
            historyLimit = store.historyLimit,
            soundEnabled = store.soundEnabled,
            musicEnabled = store.musicEnabled,
            lastPlayerNames = store.lastPlayerNames,
            lastRoundCount = store.lastRoundCount,
            lastTimerEnabled = store.lastTimerEnabled,
            lastThemeId = store.lastThemeId,
            knownPlayerNames = store.knownPlayerNames,
            flaggedQuestions = flaggedStore.flaggedQuestions
        )
    )
    val state = _state.asStateFlow()

    /** Returns false when the question was already flagged. */
    fun flagQuestion(question: FlaggedQuestion): Boolean {
        val existing = flaggedStore.flaggedQuestions
        if (existing.any { it.questionId == question.questionId }) return false
        val updated = (listOf(question) + existing).take(MAX_FLAGGED_QUESTIONS)
        flaggedStore.flaggedQuestions = updated
        _state.update { it.copy(flaggedQuestions = updated) }
        return true
    }

    fun clearFlaggedQuestions() {
        flaggedStore.flaggedQuestions = emptyList()
        _state.update { it.copy(flaggedQuestions = emptyList()) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        store.soundEnabled = enabled
        _state.update { it.copy(soundEnabled = enabled) }
    }

    fun setMusicEnabled(enabled: Boolean) {
        store.musicEnabled = enabled
        _state.update { it.copy(musicEnabled = enabled) }
    }

    fun rememberGameSetup(
        playerNames: List<String>,
        roundCount: Int,
        timerEnabled: Boolean,
        themeId: String,
        knownNames: List<String> = playerNames
    ) {
        store.lastPlayerNames = playerNames
        store.lastRoundCount = roundCount
        store.lastTimerEnabled = timerEnabled
        store.lastThemeId = themeId
        store.knownPlayerNames = mergeKnownNames(knownNames, store.knownPlayerNames)
        _state.update {
            it.copy(
                lastPlayerNames = store.lastPlayerNames,
                lastRoundCount = store.lastRoundCount,
                lastTimerEnabled = store.lastTimerEnabled,
                lastThemeId = store.lastThemeId,
                knownPlayerNames = store.knownPlayerNames
            )
        }
    }

    private fun mergeKnownNames(candidates: List<String>, existing: List<String>): List<String> {
        val merged = mutableListOf<String>()
        val seen = mutableSetOf<String>()
        for (name in candidates + existing) {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) continue
            if (seen.add(trimmed.lowercase())) {
                merged += trimmed
            }
            if (merged.size >= MAX_KNOWN_PLAYER_NAMES) break
        }
        return merged
    }

    private companion object {
        const val MAX_KNOWN_PLAYER_NAMES = 8
        const val MAX_FLAGGED_QUESTIONS = 100
    }

    fun setHistoryLimit(limit: Int) {
        if (_state.value.isBusy || limit !in 1..1000) return
        store.historyLimit = limit
        _state.update { it.copy(historyLimit = limit) }
        runHistoryOperation { history.pruneHistory(limit) }
    }

    fun clearHistory() {
        if (_state.value.isBusy) return
        runHistoryOperation { history.clearHistory() }
    }

    private fun runHistoryOperation(operation: suspend () -> Unit) {
        _state.update { it.copy(isBusy = true, hasError = false) }
        viewModelScope.launch {
            try {
                operation()
                _state.update { it.copy(isBusy = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isBusy = false, hasError = true) }
            }
        }
    }
}
