package se.yourcompany.miljonaren.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

/** Requests focus once when the composable appears (or the key changes), keeping D-pad navigation predictable. */
@Composable
fun Modifier.focusOnAppear(enabled: Boolean = true, key: Any? = Unit): Modifier {
    val requester = remember { FocusRequester() }
    LaunchedEffect(enabled, key) {
        if (enabled) {
            runCatching { requester.requestFocus() }
        }
    }
    return this.focusRequester(requester)
}
