package com.etducky.lamplight.player

import android.graphics.Color
import android.view.KeyEvent
import android.view.View
import androidx.annotation.OptIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView

/**
 * The one video view, placed in the activity underneath the interface instead of inside it.
 * Some televisions do not show a video surface that is nested in the interface's own drawing,
 * so the interface turns see-through while [showing] and the picture is seen through it.
 */
@OptIn(UnstableApi::class)
class VideoStage(private val view: PlayerView, private val front: View) {
    var showing by mutableStateOf(false)
        private set

    /** Sees every remote button before the player does while a video is up. True means the button was used. */
    var keys: ((KeyEvent) -> Boolean)? = null

    init {
        view.setShowSubtitleButton(true)
        view.setBackgroundColor(Color.BLACK)
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.visibility = View.GONE
    }

    fun show(player: Player, onControls: (Boolean) -> Unit) {
        view.setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { onControls(it == View.VISIBLE) })
        view.player = player
        view.visibility = View.VISIBLE
        view.keepScreenOn = true
        showing = true
        focus()
    }

    fun onKey(event: KeyEvent): Boolean = showing && keys?.invoke(event) == true

    fun hideControls() = view.hideController()

    /** Hands the remote to the interface, for a panel drawn over the video. */
    fun yieldFocus() {
        view.hideController()
        front.requestFocus()
    }

    fun hide() {
        keys = null
        view.setControllerVisibilityListener(null as PlayerView.ControllerVisibilityListener?)
        view.player = null
        view.keepScreenOn = false
        view.visibility = View.GONE
        showing = false
        front.requestFocus()
    }

    fun focus() {
        view.post { view.requestFocus() }
    }
}

val LocalVideoStage = staticCompositionLocalOf<VideoStage> { error("No video stage") }
