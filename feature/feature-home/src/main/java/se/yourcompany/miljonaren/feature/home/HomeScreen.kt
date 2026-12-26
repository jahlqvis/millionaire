package se.yourcompany.miljonaren.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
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
    val primaryActionLabel: String,
    val historyActionLabel: String,
    val settingsActionLabel: String,
    val resumeActionLabel: String? = null,
    val reportActionLabel: String? = null,
    val flagMessage: String? = null
)

@Composable
fun HomeScreen(
    state: HomeUiState,
    onStartGame: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onResumeGame: () -> Unit,
    onReportQuestion: () -> Unit
) {
    val compact = state.reportActionLabel != null
    TvScreenScaffold {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = state.title,
                color = TvTheme.TextPrimary,
                fontSize = 56.sp,
                fontWeight = FontWeight.Bold
            )
            if (!compact) {
                Text(
                    text = state.subtitle,
                    color = TvTheme.TextSecondary,
                    fontSize = 24.sp
                )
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
            TvPrimaryButton(
                label = state.primaryActionLabel,
                onClick = onStartGame,
                modifier = Modifier.fillMaxWidth()
                    .focusOnAppear(enabled = state.resumeActionLabel == null)
            )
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
