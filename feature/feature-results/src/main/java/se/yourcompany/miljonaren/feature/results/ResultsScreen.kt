package se.yourcompany.miljonaren.feature.results

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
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

data class ResultsPlayerUiState(
    val placement: Int,
    val name: String,
    val score: Int,
    val rowLabel: String,
    val isWinner: Boolean = placement == 1
)

data class ResultsUiState(
    val title: String,
    val isTie: Boolean,
    val tieLabel: String,
    val winnerLabel: String,
    val restartLabel: String,
    val rematchLabel: String,
    val reviewLabel: String? = null,
    val stats: List<String> = emptyList(),
    val players: List<ResultsPlayerUiState>
)

@Composable
fun ResultsScreen(
    state: ResultsUiState,
    onRematch: () -> Unit,
    onRestart: () -> Unit,
    onReview: () -> Unit = {}
) {
    var bannerShown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { bannerShown = true }
    val bannerScale by animateFloatAsState(if (bannerShown) 1f else 0.85f, label = "winnerScale")
    val bannerAlpha by animateFloatAsState(if (bannerShown) 1f else 0f, label = "winnerAlpha")
    TvScreenScaffold {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 900.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = state.title,
                color = TvTheme.TextPrimary,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold
            )

            val bannerShape = RoundedCornerShape(16.dp)
            Surface(
                color = if (state.isTie) TvTheme.SurfaceAlt else TvTheme.Accent.copy(alpha = 0.18f),
                shape = bannerShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        liveRegion = LiveRegionMode.Polite
                    }
                    .graphicsLayer {
                        scaleX = bannerScale
                        scaleY = bannerScale
                        alpha = bannerAlpha
                    }
                    .border(
                        width = if (state.isTie) 1.dp else 2.dp,
                        color = if (state.isTie) TvTheme.SurfaceAlt else TvTheme.Accent,
                        shape = bannerShape
                    )
            ) {
                Text(
                    text = if (state.isTie) state.tieLabel else state.winnerLabel,
                    color = if (state.isTie) TvTheme.TextPrimary else TvTheme.Accent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            state.players.forEach { player ->
                val rowShape = RoundedCornerShape(12.dp)
                Surface(
                    color = if (player.isWinner) TvTheme.SurfaceAlt else TvTheme.Surface,
                    shape = rowShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (player.isWinner) {
                                Modifier.border(2.dp, TvTheme.Accent, rowShape)
                            } else {
                                Modifier
                            }
                        )
                ) {
                    Text(
                        text = player.rowLabel,
                        color = if (player.isWinner) TvTheme.Accent else TvTheme.TextPrimary,
                        fontSize = 20.sp,
                        fontWeight = if (player.isWinner) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }
            }

            if (state.stats.isNotEmpty()) {
                Surface(
                    color = TvTheme.Surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        state.stats.forEach { stat ->
                            Text(
                                text = stat,
                                color = TvTheme.TextSecondary,
                                fontSize = 17.sp
                            )
                        }
                    }
                }
            }

            state.reviewLabel?.let { label ->
                TvSecondaryButton(
                    label = label,
                    onClick = onReview,
                    modifier = Modifier.fillMaxWidth(),
                    height = 52.dp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TvPrimaryButton(
                    label = state.rematchLabel,
                    onClick = onRematch,
                    modifier = Modifier.weight(1f).focusOnAppear()
                )
                TvSecondaryButton(
                    label = state.restartLabel,
                    onClick = onRestart,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
