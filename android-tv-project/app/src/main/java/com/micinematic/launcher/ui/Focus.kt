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
import androidx.compose.ui.focus.FocusDirection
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
    .focusProperties { exit = { dir -> trapExit(dir) } }
    .focusGroup()

/**
 * Exit rule for trapped groups: D-pad / Tab moves can't leave, but code-driven focus changes
 * (requestFocus elsewhere, clearFocus, FocusDirection.Exit) are allowed. On Compose 1.7 a plain
 * `exit = Cancel` also blocks requestFocus() on nodes outside the group, which is what made
 * presses look ignored and the Topic keyboard untypeable.
 */
@OptIn(ExperimentalComposeUiApi::class)
fun trapExit(dir: FocusDirection): FocusRequester = when (dir) {
    FocusDirection.Up, FocusDirection.Down, FocusDirection.Left, FocusDirection.Right,
    FocusDirection.Next, FocusDirection.Previous -> FocusRequester.Cancel
    else -> FocusRequester.Default
}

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
    KeyLayer(Unit)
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

/**
 * Remote key plumbing shared by MainActivity and the screens.
 *
 * - [homeHandler]: while Home is interactive (nothing open over it) it registers here and
 *   MainActivity hands it the remote's keys directly, so a press never depends on which Compose
 *   node happens to hold focus (the "press twice" bug).
 * - [bump]: called whenever the top layer changes (overlay opened/closed, screen switched). A
 *   key-up whose key-down happened on a different layer is dropped, so closing something on
 *   key-down never lets the matching key-up fall through to the screen underneath.
 * - D-pad auto-repeat is throttled so holding or a bouncy remote moves one step at a time.
 */
object RemoteKeys {
    @Volatile var homeHandler: ((KeyEvent) -> Boolean)? = null
    @Volatile var generation: Int = 0
        private set
    private val downGeneration = HashMap<Int, Int>()
    private var lastDpadMs = 0L
    private const val REPEAT_MS = 150L
    private const val BOUNCE_MS = 45L

    fun bump() { generation++ }

    private fun isDpad(code: Int) = code == AndroidKeyEvent.KEYCODE_DPAD_UP || code == AndroidKeyEvent.KEYCODE_DPAD_DOWN ||
        code == AndroidKeyEvent.KEYCODE_DPAD_LEFT || code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT

    /** Returns true when the event must be swallowed before anything else sees it. */
    fun filter(ev: AndroidKeyEvent): Boolean {
        val code = ev.keyCode
        if (ev.action == AndroidKeyEvent.ACTION_DOWN) {
            if (ev.repeatCount == 0) downGeneration[code] = generation
            if (isDpad(code)) {
                val now = android.os.SystemClock.uptimeMillis()
                val gap = now - lastDpadMs
                if (ev.repeatCount > 0 && gap < REPEAT_MS) return true
                if (ev.repeatCount == 0 && gap < BOUNCE_MS) return true
                lastDpadMs = now
            }
            return false
        }
        if (ev.action == AndroidKeyEvent.ACTION_UP) {
            val g = downGeneration.remove(code)
            if (g != null && g != generation) return true
        }
        return false
    }

    /** Hands the key to Home when Home is the active layer. */
    fun routeToHome(ev: AndroidKeyEvent): Boolean {
        val h = homeHandler ?: return false
        return h(KeyEvent(ev))
    }
}

/** Marks a layer change for [RemoteKeys] while this composable is on screen. */
@Composable
fun KeyLayer(vararg keys: Any?) {
    androidx.compose.runtime.DisposableEffect(*keys) {
        RemoteKeys.bump()
        onDispose { RemoteKeys.bump() }
    }
}
