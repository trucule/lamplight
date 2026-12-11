package com.etducky.lamplight.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import com.etducky.lamplight.R

/**
 * A microphone button that reports a spoken title. Where the device has a listening screen, that
 * is used. A television without one, such as a Fire TV, shows a page to open on a phone instead,
 * and whatever is typed or spoken there arrives as the search.
 */
@Composable
fun VoiceButton(onHeard: (String) -> Unit) {
    var phoneOpen by remember { mutableStateOf(false) }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        spokenText(result.data)?.let(onHeard)
    }
    PillButton(onClick = {
        try {
            listen.launch(voiceIntent())
        } catch (e: ActivityNotFoundException) {
            phoneOpen = true
        }
    }) {
        Icon(painterResource(R.drawable.ic_mic), contentDescription = "Search by voice", modifier = Modifier.size(24.dp))
    }
    if (phoneOpen) PhoneSearch(onHeard) { phoneOpen = false }
}

private fun voiceIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a title")

private fun spokenText(data: Intent?): String? =
    data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
