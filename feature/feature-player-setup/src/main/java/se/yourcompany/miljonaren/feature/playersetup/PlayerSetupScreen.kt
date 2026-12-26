package se.yourcompany.miljonaren.feature.playersetup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.yourcompany.miljonaren.core.ui.focusOnAppear
import se.yourcompany.miljonaren.core.ui.TvPrimaryButton
import se.yourcompany.miljonaren.core.ui.TvScreenScaffold
import se.yourcompany.miljonaren.core.ui.TvSecondaryButton
import se.yourcompany.miljonaren.core.ui.TvTheme

data class QuestionThemeUiState(val id: String, val name: String)

data class KnownPlayerUiState(
    val name: String,
    val isSelected: Boolean,
    val isEnabled: Boolean
)

data class PlayerSetupUiState(
    val title: String,
    val playerNameLabels: List<String>,
    val backButtonLabel: String,
    val startButtonLabel: String,
    val themeLabel: String,
    val themes: List<QuestionThemeUiState>,
    val selectedThemeId: String,
    val roundsLabel: String,
    val roundCount: Int,
    val timerLabel: String,
    val timerOffLabel: String,
    val timerOnLabel: String,
    val timerEnabled: Boolean,
    val playerCount: Int,
    val names: List<String>,
    val validationError: String?,
    val knownPlayersLabel: String = "",
    val knownPlayers: List<KnownPlayerUiState> = emptyList(),
    val addPlayerLabel: String = "",
    val removePlayerLabel: String = "",
    val shuffleOrderLabel: String = ""
)

@Composable
fun PlayerSetupScreen(
    state: PlayerSetupUiState,
    onPlayerNameChanged: (Int, String) -> Unit,
    onKnownPlayerToggled: (String) -> Unit,
    onAddPlayer: () -> Unit,
    onRemovePlayer: (Int) -> Unit,
    onShuffleOrder: () -> Unit = {},
    onThemeChanged: (String) -> Unit,
    onRoundCountChanged: (Int) -> Unit,
    onTimerEnabledChanged: (Boolean) -> Unit,
    onStartGame: () -> Unit,
    onBack: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    TvScreenScaffold {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 900.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = state.title,
                color = TvTheme.TextPrimary,
                fontSize = 40.sp,
                fontWeight = FontWeight.Bold
            )

            if (state.knownPlayers.isNotEmpty()) {
                Text(
                    text = state.knownPlayersLabel,
                    color = TvTheme.TextPrimary,
                    fontSize = 22.sp
                )
                state.knownPlayers.chunked(3).forEach { chips ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        chips.forEach { chip ->
                            TvSecondaryButton(
                                label = chip.name,
                                onClick = { onKnownPlayerToggled(chip.name) },
                                selected = chip.isSelected,
                                enabled = chip.isEnabled,
                                modifier = Modifier.weight(1f)
                                    .focusOnAppear(enabled = chip == state.knownPlayers.first())
                            )
                        }
                        repeat(3 - chips.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            repeat(state.playerCount) { index ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        modifier = Modifier.weight(1f).onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                                Key.DirectionDown -> focusManager.moveFocus(FocusDirection.Down)
                                Key.DirectionUp -> focusManager.moveFocus(FocusDirection.Up)
                                else -> false
                            }
                        },
                        value = state.names.getOrElse(index) { "" },
                        onValueChange = { onPlayerNameChanged(index, it) },
                        label = {
                            Text(
                                text = state.playerNameLabels.getOrElse(index) { "" },
                                color = TvTheme.TextSecondary
                            )
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = TvTheme.TextPrimary,
                            unfocusedTextColor = TvTheme.TextPrimary,
                            focusedContainerColor = TvTheme.Surface,
                            unfocusedContainerColor = TvTheme.Surface,
                            focusedIndicatorColor = TvTheme.Accent,
                            unfocusedIndicatorColor = TvTheme.SurfaceAlt,
                            cursorColor = TvTheme.Accent
                        )
                    )
                    TvSecondaryButton(
                        label = state.removePlayerLabel,
                        onClick = { onRemovePlayer(index) },
                        modifier = Modifier.width(140.dp)
                    )
                }
            }

            TvSecondaryButton(
                label = state.addPlayerLabel,
                onClick = onAddPlayer,
                enabled = state.playerCount < 4,
                modifier = Modifier.fillMaxWidth()
                    .focusOnAppear(enabled = state.knownPlayers.isEmpty())
            )

            if (state.shuffleOrderLabel.isNotEmpty()) {
                TvSecondaryButton(
                    label = state.shuffleOrderLabel,
                    onClick = onShuffleOrder,
                    enabled = state.playerCount > 1,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(text = state.themeLabel, color = TvTheme.TextPrimary, fontSize = 22.sp)
            state.themes.forEach { theme ->
                TvSecondaryButton(
                    label = theme.name,
                    onClick = { onThemeChanged(theme.id) },
                    selected = theme.id == state.selectedThemeId,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(text = state.roundsLabel, color = TvTheme.TextPrimary, fontSize = 22.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(3, 5, 10).forEach { count ->
                    TvSecondaryButton(
                        label = count.toString(),
                        onClick = { onRoundCountChanged(count) },
                        selected = state.roundCount == count,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Text(text = state.timerLabel, color = TvTheme.TextPrimary, fontSize = 22.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvSecondaryButton(
                    label = state.timerOffLabel,
                    onClick = { onTimerEnabledChanged(false) },
                    selected = !state.timerEnabled,
                    modifier = Modifier.weight(1f)
                )
                TvSecondaryButton(
                    label = state.timerOnLabel,
                    onClick = { onTimerEnabledChanged(true) },
                    selected = state.timerEnabled,
                    modifier = Modifier.weight(1f)
                )
            }

            state.validationError?.let { message ->
                Text(
                    text = message,
                    color = TvTheme.Error,
                    fontSize = 18.sp
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TvSecondaryButton(
                    label = state.backButtonLabel,
                    onClick = onBack,
                    modifier = Modifier.weight(1f)
                )
                TvPrimaryButton(
                    label = state.startButtonLabel,
                    onClick = onStartGame,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
