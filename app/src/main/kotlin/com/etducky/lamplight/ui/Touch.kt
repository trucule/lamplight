package com.etducky.lamplight.ui

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** True on a television, where a remote drives the app. False on tablets and phones, which are touched. */
val LocalIsTv = staticCompositionLocalOf { true }

/** The screens are laid out for a television picture this many dp tall. */
const val DESIGN_HEIGHT_DP = 540

private const val DOUBLE_FIRE_MS = 300L

/**
 * How much to shrink the interface so a whole television layout fits a shorter touch screen.
 * Televisions and screens at least as tall as the design are left alone.
 */
fun fitScale(isTv: Boolean, screenHeightDp: Int): Float =
    if (isTv || screenHeightDp >= DESIGN_HEIGHT_DP) 1f else screenHeightDp.toFloat() / DESIGN_HEIGHT_DP

/**
 * A click that can arrive from the remote or from a finger. The television components this app is
 * built from answer the remote, and [tap] adds the finger. Should one press ever reach both, the
 * second is dropped.
 */
@Composable
fun rememberClick(onClick: () -> Unit): () -> Unit {
    val latest by rememberUpdatedState(onClick)
    val last = remember { longArrayOf(0L) }
    return remember {
        {
            val now = SystemClock.uptimeMillis()
            if (now - last[0] > DOUBLE_FIRE_MS) {
                last[0] = now
                latest()
            }
        }
    }
}

/** A tap is a click and a long press is a long click. [onClick] should come from [rememberClick]. */
@Composable
fun Modifier.tap(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val held by rememberUpdatedState(onLongClick)
    return pointerInput(onClick) {
        detectTapGestures(onLongPress = { held?.invoke() }, onTap = { onClick() })
    }
}
