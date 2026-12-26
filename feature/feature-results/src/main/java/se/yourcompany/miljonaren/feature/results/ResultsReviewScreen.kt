package se.yourcompany.miljonaren.feature.results

import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.yourcompany.miljonaren.core.ui.TvScreenScaffold
import se.yourcompany.miljonaren.core.ui.TvSecondaryButton
import se.yourcompany.miljonaren.core.ui.TvTheme
import se.yourcompany.miljonaren.core.ui.focusOnAppear

data class ResultsReviewItemUiState(
    val questionLabel: String,
    val answerLabel: String,
    val correctAnswerLabel: String,
    val explanationLabel: String? = null
)

data class ResultsReviewPlayerUiState(
    val headerLabel: String,
    val items: List<ResultsReviewItemUiState>
)

data class ResultsReviewUiState(
    val title: String,
    val backLabel: String,
    val emptyLabel: String,
    val players: List<ResultsReviewPlayerUiState> = emptyList()
)

@Composable
fun ResultsReviewScreen(
    state: ResultsReviewUiState,
    onBack: () -> Unit
) {
    TvScreenScaffold {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 1080.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = state.title,
                    color = TvTheme.TextPrimary,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TvSecondaryButton(
                    label = state.backLabel,
                    onClick = onBack,
                    modifier = Modifier.widthIn(min = 180.dp, max = 220.dp).focusOnAppear()
                )
            }

            if (state.players.isEmpty()) {
                Surface(
                    color = TvTheme.Surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = state.emptyLabel,
                        color = TvTheme.TextSecondary,
                        fontSize = 24.sp,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            } else {
                state.players.forEach { player ->
                    Text(
                        text = player.headerLabel,
                        color = TvTheme.Accent,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        player.items.forEach { item ->
                            ReviewQuestionCard(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewQuestionCard(item: ResultsReviewItemUiState) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Surface(
        color = TvTheme.Surface,
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .focusable(interactionSource = interactionSource)
            .semantics(mergeDescendants = true) {}
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) TvTheme.Accent else TvTheme.SurfaceAlt,
                shape = shape
            )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.questionLabel,
                color = TvTheme.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = item.answerLabel,
                color = TvTheme.Error,
                fontSize = 18.sp
            )
            Text(
                text = item.correctAnswerLabel,
                color = TvTheme.Success,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
            item.explanationLabel?.let { explanation ->
                Text(
                    text = explanation,
                    color = TvTheme.TextSecondary,
                    fontSize = 17.sp
                )
            }
        }
    }
}
