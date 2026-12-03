package com.micinematic.launcher.ui

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Focus can't leave this group with the D-pad (overlays, dialogs, panels). The screen under an
 * overlay therefore never gets focus while the overlay is open.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun Modifier.focusTrap(): Modifier = this
    .focusProperties { exit = { FocusRequester.Cancel } }
    .focusGroup()

/**
 * A box whose content keeps focus while it's on screen: focus moves into it when it opens
 * (to its first focusable item) and can't escape with the D-pad.
 */
@Composable
fun FocusTrapBox(
    modifier: Modifier = Modifier,
    requester: FocusRequester = remember { FocusRequester() },
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.focusRequester(requester).focusTrap(), content = content)
    LaunchedEffect(Unit) {
        // Give the content one frame to lay out, then focus its first item.
        repeat(4) {
            delay(40)
            if (runCatching { requester.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
}

enum class Dpad { UP, DOWN, LEFT, RIGHT }

fun KeyEvent.dpad(): Dpad? = when (nativeKeyEvent.keyCode) {
    AndroidKeyEvent.KEYCODE_DPAD_UP -> Dpad.UP
    AndroidKeyEvent.KEYCODE_DPAD_DOWN -> Dpad.DOWN
    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> Dpad.LEFT
    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> Dpad.RIGHT
    else -> null
}

fun KeyEvent.isOk(): Boolean = when (nativeKeyEvent.keyCode) {
    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER,
    AndroidKeyEvent.KEYCODE_NUMPAD_ENTER, AndroidKeyEvent.KEYCODE_BUTTON_A -> true
    else -> false
}

fun KeyEvent.isBack(): Boolean = nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_BACK ||
    nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_ESCAPE

fun KeyEvent.isMenu(): Boolean = nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_MENU ||
    nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_INFO

val KeyEvent.isDown: Boolean get() = type == KeyEventType.KeyDown
val KeyEvent.isUp: Boolean get() = type == KeyEventType.KeyUp

/**
 * Tells a short OK press from a long one, whether or not the remote repeats the key while it's
 * held: the long action fires after [longMs] if the key is still down, and the key-up that
 * follows is swallowed, so a long press never also "clicks".
 */
class OkPressDetector(
    private val scope: CoroutineScope,
    private val longMs: Long = 550L
) {
    private var job: Job? = null
    private var down = false
    private var longFired = false

    /** Returns true when the event was OK and has been handled. */
    fun handle(ev: KeyEvent, onClick: () -> Unit, onLong: (() -> Unit)?): Boolean {
        if (!ev.isOk()) return false
        if (ev.isDown) {
            // A press that started on another screen (e.g. the hold that opened this menu).
            if (!down && ev.nativeKeyEvent.repeatCount > 0) return true
            if (!down) {
                down = true
                longFired = false
                job?.cancel()
                if (onLong != null) job = scope.launch {
                    delay(longMs)
                    if (down && !longFired) { down = false; longFired = false; onLong() }
                }
            } else if (onLong != null && !longFired && ev.nativeKeyEvent.isLongPress) {
                down = false; longFired = false; job?.cancel(); onLong()
            }
            return true
        }
        if (ev.isUp) {
            val wasDown = down
            down = false
            job?.cancel()
            if (wasDown && !longFired) onClick()
            longFired = false
            return true
        }
        return true
    }

    fun reset() { job?.cancel(); down = false; longFired = false }
}
