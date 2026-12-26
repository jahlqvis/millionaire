package se.yourcompany.miljonaren.feature.gameplay

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import se.yourcompany.miljonaren.core.ui.focusOnAppear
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
    val state: GameplayOptionState = GameplayOptionState.NORMAL,
    val stateDescription: String? = null
)

data class GameplayPlayerUiState(
    val label: String,
    val isActive: Boolean,
    val colorIndex: Int = 0,
    val score: Int = 0,
    val isEliminated: Boolean = false,
    val stateDescription: String? = null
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
    val turnColorIndex: Int = 0,
    val roundPips: List<Boolean> = emptyList(),
    val finalRoundLabel: String? = null,
    val timerLabel: String?,
    val timerProgress: Float? = null,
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
    val answerLocked: Boolean,
    val revealContinueLabel: String? = null,
    val explanationPrefixLabel: String? = null,
    val explanationLabel: String? = null
)

@Composable
fun GameplayScreen(
    state: GameplayUiState,
    onUseFiftyFifty: () -> Unit,
    onUseAudience: () -> Unit,
    onUseFriend: () -> Unit,
    onDismissAdvice: () -> Unit,
    onPause: () -> Unit,
    onAdvanceReveal: () -> Unit,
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
                            progress = { vote.percentage / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = onDismissAdvice,
                    modifier = Modifier.focusOnAppear()
                ) {
                    Text(advice.continueLabel, fontSize = 24.sp)
                }
            }
        )
    }
    val revealFocusRequester = remember { FocusRequester() }
    LaunchedEffect(state.answerLocked, state.answerFeedback) {
        if (state.answerLocked && state.answerFeedback != null) {
            runCatching { revealFocusRequester.requestFocus() }
        }
    }
    TvScreenScaffold {
        if (state.isTurnIntroVisible) {
            TurnIntroCard(label = state.turnIntroLabel, colorIndex = state.turnColorIndex)
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.roundLabel,
                            color = TvTheme.TextSecondary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        )
                        state.roundPips.forEach { reached ->
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (reached) TvTheme.Accent else TvTheme.SurfaceAlt)
                            )
                        }
                        state.finalRoundLabel?.let { label ->
                            Text(
                                text = label,
                                color = TvTheme.Accent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = state.turnLabel,
                        color = TvTheme.playerColor(state.turnColorIndex),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.timerLabel?.let { label ->
                            Text(
                                text = label,
                                color = if (state.isTimerUrgent) TvTheme.Error else TvTheme.TextPrimary,
                                fontSize = 24.sp,
                                fontWeight = if (state.isTimerUrgent) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                state.timerProgress?.let { progress ->
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = if (state.isTimerUrgent) TvTheme.Error else TvTheme.Accent,
                        trackColor = TvTheme.SurfaceAlt
                    )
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
                                colorIndex = player.colorIndex,
                                score = player.score,
                                isEliminated = player.isEliminated,
                                stateDescription = player.stateDescription,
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
                        modifier = Modifier.weight(1f),
                        height = 52.dp
                    )
                    TvSecondaryButton(
                        label = state.audienceLabel,
                        onClick = onUseAudience,
                        enabled = state.isAudienceAvailable,
                        selected = !state.isAudienceAvailable,
                        modifier = Modifier.weight(1f),
                        height = 52.dp
                    )
                    TvSecondaryButton(
                        label = state.friendLabel,
                        onClick = onUseFriend,
                        enabled = state.isFriendAvailable,
                        selected = !state.isFriendAvailable,
                        modifier = Modifier.weight(1f),
                        height = 52.dp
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
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        state.questionMetaLabel?.let { meta ->
                            Text(
                                text = meta,
                                color = TvTheme.Accent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = state.questionLabel,
                            color = TvTheme.TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.options.chunked(2).forEach { rowOptions ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowOptions.forEach { option ->
                                TvOptionCard(
                                    label = option.displayText,
                                    onClick = { onAnswerSelected(option.id) },
                                    modifier = Modifier.weight(1f),
                                    enabled = !state.answerLocked && option.isEnabled,
                                    state = option.state.toCardState(),
                                    height = null,
                                    stateDescription = option.stateDescription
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
                        isCorrect = state.isAnswerCorrect == true,
                        continueLabel = state.revealContinueLabel,
                        onContinue = onAdvanceReveal,
                        explanationPrefixLabel = state.explanationPrefixLabel,
                        explanationLabel = state.explanationLabel,
                        continueModifier = Modifier.focusRequester(revealFocusRequester)
                    )
                }
            }
        }
    }
}

@Composable
private fun TurnIntroCard(label: String, colorIndex: Int) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.8f, label = "turnIntroScale")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, label = "turnIntroAlpha")
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = TvTheme.playerColor(colorIndex),
            fontSize = 60.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .semantics { liveRegion = LiveRegionMode.Polite }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
        )
    }
}

@Composable
private fun PlayerScoreChip(
    label: String,
    isActive: Boolean,
    colorIndex: Int,
    score: Int,
    isEliminated: Boolean,
    stateDescription: String?,
    modifier: Modifier = Modifier
) {
    val stateText = stateDescription
    val playerColor = TvTheme.playerColor(colorIndex)
    val container by animateColorAsState(
        targetValue = if (isActive) TvTheme.SurfaceAlt else TvTheme.Surface,
        label = "chipContainer"
    )
    val border by animateColorAsState(
        targetValue = if (isActive) playerColor else TvTheme.SurfaceAlt,
        label = "chipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isEliminated -> TvTheme.TextSecondary.copy(alpha = 0.75f)
            isActive -> playerColor
            else -> TvTheme.TextSecondary
        },
        label = "chipText"
    )
    val activeScale by animateFloatAsState(
        targetValue = if (isActive) 1.04f else 1f,
        label = "chipScale"
    )
    val pulse = remember { Animatable(1f) }
    var previousScore by remember { mutableIntStateOf(score) }
    LaunchedEffect(score) {
        if (score > previousScore) {
            pulse.snapTo(1.14f)
            pulse.animateTo(1f, animationSpec = tween(280))
        }
        previousScore = score
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = activeScale * pulse.value
                scaleY = activeScale * pulse.value
            }
            .clip(shape)
            .background(container)
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = border,
                shape = shape
            )
            .semantics(mergeDescendants = true) {
                if (stateText != null) {
                    this.stateDescription = stateText
                }
            }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = if (isActive) 20.sp else 18.sp,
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
    isCorrect: Boolean,
    continueLabel: String?,
    onContinue: () -> Unit,
    explanationPrefixLabel: String?,
    explanationLabel: String?,
    continueModifier: Modifier = Modifier
) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(if (shown) 1f else 0.9f, label = "feedbackScale")
    val alpha by animateFloatAsState(if (shown) 1f else 0f, label = "feedbackAlpha")
    val color = if (isCorrect) TvTheme.Success else TvTheme.Error
    val shape = RoundedCornerShape(14.dp)
    Surface(
        color = color.copy(alpha = 0.22f),
        shape = shape,
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
            }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .border(2.dp, color, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = feedback,
                    color = color,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
                if (correctAnswerLabel != null) {
                    Text(
                        text = correctAnswerLabel,
                        color = TvTheme.TextPrimary,
                        fontSize = 19.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (continueLabel != null) {
                    RevealContinueButton(
                        label = continueLabel,
                        onClick = onContinue,
                        modifier = continueModifier
                    )
                }
            }
            if (!explanationLabel.isNullOrBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    if (!explanationPrefixLabel.isNullOrBlank()) {
                        Text(
                            text = explanationPrefixLabel,
                            color = TvTheme.Accent,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = explanationLabel,
                        color = TvTheme.TextPrimary,
                        fontSize = 16.sp,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun RevealContinueButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isFocused) TvTheme.Accent else TvTheme.SurfaceAlt)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = if (isFocused) TvTheme.Accent else TvTheme.Accent.copy(alpha = 0.5f),
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .focusable(interactionSource = interactionSource)
            .semantics { role = Role.Button }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (isFocused) Color(0xFF121212) else TvTheme.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun GameplayOptionState.toCardState(): TvOptionCardState = when (this) {
    GameplayOptionState.NORMAL -> TvOptionCardState.NORMAL
    GameplayOptionState.CORRECT -> TvOptionCardState.CORRECT
    GameplayOptionState.WRONG -> TvOptionCardState.WRONG
    GameplayOptionState.DIMMED -> TvOptionCardState.DIMMED
}
