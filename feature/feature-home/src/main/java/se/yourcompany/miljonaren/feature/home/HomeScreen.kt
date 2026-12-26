package se.yourcompany.miljonaren.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.yourcompany.miljonaren.core.ui.focusOnAppear
import se.yourcompany.miljonaren.core.ui.TvPrimaryButton
import se.yourcompany.miljonaren.core.ui.TvScreenScaffold
import se.yourcompany.miljonaren.core.ui.TvSecondaryButton
import se.yourcompany.miljonaren.core.ui.TvTheme

data class HomeUiState(
    val title: String,
    val subtitle: String,
    val primaryActionLabel: String?,
    val historyActionLabel: String,
    val settingsActionLabel: String,
    val resumeActionLabel: String? = null,
    val reportActionLabel: String? = null,
    val quitActionLabel: String? = null,
    val pausedGameTitle: String? = null,
    val pausedGameDetail: String? = null,
    val flagMessage: String? = null
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onStartGame: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onResumeGame: () -> Unit,
    onReportQuestion: () -> Unit,
    onQuitGame: () -> Unit = {}
) {
    val paused = state.resumeActionLabel != null
    TvScreenScaffold {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(if (paused) 8.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = state.title,
                color = TvTheme.TextPrimary,
                fontSize = if (paused) 44.sp else 56.sp,
                fontWeight = FontWeight.Bold
            )
            if (!paused) {
                Text(
                    text = state.subtitle,
                    color = TvTheme.TextSecondary,
                    fontSize = 24.sp
                )
            }
            if (paused && (state.pausedGameTitle != null || state.pausedGameDetail != null)) {
                Surface(
                    color = TvTheme.Surface,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.pausedGameTitle?.let { title ->
                            Text(
                                text = title,
                                color = TvTheme.Accent,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        state.pausedGameDetail?.let { detail ->
                            Text(
                                text = detail,
                                color = TvTheme.TextSecondary,
                                fontSize = 17.sp
                            )
                        }
                    }
                }
            }
            state.resumeActionLabel?.let { label ->
                TvPrimaryButton(
                    label = label,
                    onClick = onResumeGame,
                    modifier = Modifier.fillMaxWidth().focusOnAppear(key = label)
                )
            }
            state.reportActionLabel?.let { label ->
                TvSecondaryButton(label = label, onClick = onReportQuestion, modifier = Modifier.fillMaxWidth())
            }
            state.flagMessage?.let { message ->
                Text(
                    text = message,
                    color = TvTheme.Accent,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }
            state.quitActionLabel?.let { label ->
                TvSecondaryButton(label = label, onClick = onQuitGame, modifier = Modifier.fillMaxWidth())
            }
            state.primaryActionLabel?.let { label ->
                TvPrimaryButton(
                    label = label,
                    onClick = onStartGame,
                    modifier = Modifier.fillMaxWidth()
                        .focusOnAppear(enabled = state.resumeActionLabel == null)
                )
            }
            if (paused) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TvSecondaryButton(
                        label = state.historyActionLabel,
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f)
                    )
                    TvSecondaryButton(
                        label = state.settingsActionLabel,
                        onClick = onOpenSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                TvSecondaryButton(
                    label = state.historyActionLabel,
                    onClick = onOpenHistory,
                    modifier = Modifier.fillMaxWidth()
                )
                TvSecondaryButton(
                    label = state.settingsActionLabel,
                    onClick = onOpenSettings,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
