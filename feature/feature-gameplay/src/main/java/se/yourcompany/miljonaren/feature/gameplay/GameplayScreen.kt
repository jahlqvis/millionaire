package se.yourcompany.miljonaren.feature.gameplay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.yourcompany.miljonaren.core.ui.TvOptionCard
import se.yourcompany.miljonaren.core.ui.TvOptionCardState
import se.yourcompany.miljonaren.core.ui.TvScreenScaffold
import se.yourcompany.miljonaren.core.ui.TvSecondaryButton
import se.yourcompany.miljonaren.core.ui.TvTheme

enum class GameplayOptionState {
    NORMAL,
    CORRECT,
    WRONG,
    DIMMED
}

data class GameplayOptionUiState(
    val id: String,
    val displayText: String,
    val isEnabled: Boolean,
    val state: GameplayOptionState = GameplayOptionState.NORMAL
)

data class GameplayPlayerUiState(
    val label: String,
    val isActive: Boolean
)

data class AudienceVoteUiState(val label: String, val percentage: Int)

data class LifelineAdviceUiState(
    val title: String,
    val message: String?,
    val votes: List<AudienceVoteUiState>,
    val continueLabel: String
)

data class GameplayUiState(
    val roundLabel: String,
    val turnLabel: String,
    val turnIntroLabel: String = turnLabel,
    val isTurnIntroVisible: Boolean = false,
    val timerLabel: String?,
    val isTimerUrgent: Boolean = false,
    val players: List<GameplayPlayerUiState> = emptyList(),
    val fiftyFiftyLabel: String,
    val isFiftyFiftyAvailable: Boolean,
    val audienceLabel: String,
    val isAudienceAvailable: Boolean,
    val friendLabel: String,
    val isFriendAvailable: Boolean,
    val advice: LifelineAdviceUiState?,
    val questionMetaLabel: String? = null,
    val questionLabel: String,
    val options: List<GameplayOptionUiState>,
    val answerFeedback: String?,
    val correctAnswerLabel: String?,
    val isAnswerCorrect: Boolean?,
    val answerLocked: Boolean
)

@Composable
fun GameplayScreen(
    state: GameplayUiState,
    onUseFiftyFifty: () -> Unit,
    onUseAudience: () -> Unit,
    onUseFriend: () -> Unit,
    onDismissAdvice: () -> Unit,
    onPause: () -> Unit,
    onAnswerSelected: (String) -> Unit
) {
    state.advice?.let { advice ->
        AlertDialog(
            onDismissRequest = onPause,
            title = { Text(advice.title, fontSize = 28.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    advice.message?.let { Text(it, fontSize = 24.sp) }
                    advice.votes.forEach { vote ->
                        Text("${vote.label}: ${vote.percentage}%", fontSize = 24.sp)
                        LinearProgressIndicator(
                            progress = vote.percentage / 100f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissAdvice) {
                    Text(advice.continueLabel, fontSize = 24.sp)
                }
            }
        )
    }
    TvScreenScaffold {
        if (state.isTurnIntroVisible) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = state.turnIntroLabel,
                    color = TvTheme.Accent,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = state.roundLabel,
                    color = TvTheme.TextSecondary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = state.turnLabel,
                    color = TvTheme.Accent,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold
                )
                state.timerLabel?.let { label ->
                    Text(
                        text = label,
                        color = if (state.isTimerUrgent) TvTheme.Error else TvTheme.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = if (state.isTimerUrgent) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }

            if (state.players.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.players.forEach { player ->
                        PlayerScoreChip(
                            label = player.label,
                            isActive = player.isActive,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TvSecondaryButton(
                    label = state.fiftyFiftyLabel,
                    onClick = onUseFiftyFifty,
                    enabled = state.isFiftyFiftyAvailable,
                    selected = !state.isFiftyFiftyAvailable,
                    modifier = Modifier.weight(1f)
                )
                TvSecondaryButton(
                    label = state.audienceLabel,
                    onClick = onUseAudience,
                    enabled = state.isAudienceAvailable,
                    selected = !state.isAudienceAvailable,
                    modifier = Modifier.weight(1f)
                )
                TvSecondaryButton(
                    label = state.friendLabel,
                    onClick = onUseFriend,
                    enabled = state.isFriendAvailable,
                    selected = !state.isFriendAvailable,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                color = TvTheme.Surface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    state.questionMetaLabel?.let { meta ->
                        Text(
                            text = meta,
                            color = TvTheme.Accent,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = state.questionLabel,
                        color = TvTheme.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                state.options.chunked(2).forEach { rowOptions ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowOptions.forEach { option ->
                            TvOptionCard(
                                label = option.displayText,
                                onClick = { onAnswerSelected(option.id) },
                                modifier = Modifier.weight(1f),
                                enabled = !state.answerLocked && option.isEnabled,
                                state = option.state.toCardState(),
                                height = null
                            )
                        }
                        if (rowOptions.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            if (state.answerFeedback != null) {
                FeedbackBanner(
                    feedback = state.answerFeedback,
                    correctAnswerLabel = state.correctAnswerLabel,
                    isCorrect = state.isAnswerCorrect == true
                )
            }
        }
        }
    }
}

@Composable
private fun PlayerScoreChip(
    label: String,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isActive) TvTheme.SurfaceAlt else TvTheme.Surface)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) TvTheme.Accent else TvTheme.SurfaceAlt,
                shape = shape
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isActive) TvTheme.Accent else TvTheme.TextSecondary,
            fontSize = if (isActive) 22.sp else 20.sp,
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun FeedbackBanner(
    feedback: String,
    correctAnswerLabel: String?,
    isCorrect: Boolean
) {
    val color = if (isCorrect) TvTheme.Success else TvTheme.Error
    val shape = RoundedCornerShape(14.dp)
    Surface(
        color = color.copy(alpha = 0.22f),
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, color, shape)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = feedback,
                color = color,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            )
            correctAnswerLabel?.let { label ->
                Text(text = label, color = TvTheme.TextPrimary, fontSize = 20.sp)
            }
        }
    }
}

private fun GameplayOptionState.toCardState(): TvOptionCardState = when (this) {
    GameplayOptionState.NORMAL -> TvOptionCardState.NORMAL
    GameplayOptionState.CORRECT -> TvOptionCardState.CORRECT
    GameplayOptionState.WRONG -> TvOptionCardState.WRONG
    GameplayOptionState.DIMMED -> TvOptionCardState.DIMMED
}
