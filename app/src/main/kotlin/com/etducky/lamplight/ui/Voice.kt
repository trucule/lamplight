package com.etducky.lamplight.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import com.etducky.lamplight.R
import kotlinx.coroutines.delay

private const val NOTE_MS = 4000L

/**
 * A microphone button that listens for a title and reports what it heard. The television supplies
 * the listening screen. A television without one says so on the button for a few seconds.
 */
@Composable
fun VoiceButton(onHeard: (String) -> Unit) {
    var unavailable by remember { mutableStateOf(false) }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        spokenText(result.data)?.let(onHeard)
    }
    LaunchedEffect(unavailable) {
        if (unavailable) {
            delay(NOTE_MS)
            unavailable = false
        }
    }
    PillButton(onClick = {
        try {
            listen.launch(voiceIntent())
        } catch (e: ActivityNotFoundException) {
            unavailable = true
        }
    }) {
        if (unavailable) {
            Text("This TV does not offer voice input to apps")
        } else {
            Icon(painterResource(R.drawable.ic_mic), contentDescription = "Search by voice", modifier = Modifier.size(24.dp))
        }
    }
}

private fun voiceIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a title")

private fun spokenText(data: Intent?): String? =
    data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
