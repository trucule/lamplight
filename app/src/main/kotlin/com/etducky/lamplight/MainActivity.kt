package com.etducky.lamplight

import android.os.Bundle
import android.view.KeyEvent
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.ComposeView
import androidx.media3.ui.PlayerView
import com.etducky.lamplight.player.LocalVideoStage
import com.etducky.lamplight.player.VideoStage
import com.etducky.lamplight.ui.AppNav
import com.etducky.lamplight.ui.AppTheme

class MainActivity : ComponentActivity() {
    private var stage: VideoStage? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val video = PlayerView(this)
        val front = ComposeView(this)
        val stage = VideoStage(video, front).also { this.stage = it }
        setContentView(FrameLayout(this).apply { addView(video); addView(front) })
        front.setContent {
            CompositionLocalProvider(LocalVideoStage provides stage) {
                AppTheme(videoShowing = stage.showing) { AppNav() }
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean =
        stage?.onKey(event) == true || super.dispatchKeyEvent(event)
}
