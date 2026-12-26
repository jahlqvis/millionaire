package se.yourcompany.miljonaren.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class TvOptionCardState {
    NORMAL,
    CORRECT,
    WRONG,
    DIMMED
}

@Composable
fun TvOptionCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    state: TvOptionCardState = TvOptionCardState.NORMAL,
    height: Dp? = 80.dp,
    stateDescription: String? = null
) {
    val stateText = stateDescription
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    val containerColor by animateColorAsState(
        targetValue = when (state) {
            TvOptionCardState.CORRECT -> TvTheme.Success.copy(alpha = 0.30f)
            TvOptionCardState.WRONG -> TvTheme.Error.copy(alpha = 0.30f)
            TvOptionCardState.DIMMED -> TvTheme.Surface
            TvOptionCardState.NORMAL -> when {
                !enabled -> TvTheme.Surface
                isFocused -> TvTheme.SurfaceAlt
                else -> TvTheme.Surface
            }
        },
        label = "optionContainer"
    )
    val borderColor by animateColorAsState(
        targetValue = when (state) {
            TvOptionCardState.CORRECT -> TvTheme.Success
            TvOptionCardState.WRONG -> TvTheme.Error
            TvOptionCardState.DIMMED -> TvTheme.SurfaceAlt
            TvOptionCardState.NORMAL -> if (isFocused) TvTheme.Accent else TvTheme.SurfaceAlt
        },
        label = "optionBorder"
    )
    val textColor by animateColorAsState(
        targetValue = when (state) {
            TvOptionCardState.CORRECT, TvOptionCardState.WRONG -> TvTheme.TextPrimary
            TvOptionCardState.DIMMED -> TvTheme.TextSecondary
            TvOptionCardState.NORMAL -> if (enabled) TvTheme.TextPrimary else TvTheme.TextSecondary
        },
        label = "optionText"
    )
    val borderWidth = when {
        state == TvOptionCardState.CORRECT || state == TvOptionCardState.WRONG -> 3.dp
        state == TvOptionCardState.NORMAL && isFocused -> 2.dp
        else -> 1.dp
    }
    val scale by animateFloatAsState(
        targetValue = if (isFocused && enabled && state == TvOptionCardState.NORMAL) 1.02f else 1f,
        label = "optionScale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(if (height != null) Modifier.height(height) else Modifier.fillMaxHeight())
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .border(
                width = borderWidth,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                if (stateText != null) {
                    this.stateDescription = stateText
                }
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            when (state) {
                TvOptionCardState.CORRECT -> Text(
                    text = "✓",
                    color = TvTheme.Success,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                TvOptionCardState.WRONG -> Text(
                    text = "✗",
                    color = TvTheme.Error,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clearAndSetSemantics {}
                )
                else -> Unit
            }
        }
    }
}
