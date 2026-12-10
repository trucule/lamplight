package com.etducky.lamplight.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.etducky.lamplight.data.BrowseQuery
import com.etducky.lamplight.data.ItemFilter
import kotlinx.coroutines.delay
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val TYPING_PAUSE_MS = 400L

/** Lets the chips survive a trip to a detail page and back. */
private val FilterSaver = Saver<ItemFilter, String>(
    save = { Json.encodeToString(it) },
    restore = { Json.decodeFromString<ItemFilter>(it) },
)

/**
 * One screen for every grid: a video library, a music library, or the whole server when
 * [parentId] is null. Search text and filter chips narrow the same grid.
 */
@Composable
fun BrowseScreen(parentId: String?, music: Boolean, open: (String) -> Unit) {
    val api = app().api
    var typed by rememberSaveable { mutableStateOf("") }
    var term by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(ItemFilter()) }
    // The grid only reloads after a pause in typing.
    LaunchedEffect(typed) {
        delay(TYPING_PAUSE_MS)
        term = typed
    }
    val genres by rememberLoad(parentId, cacheKey = "genres/$parentId") { api.genres(parentId) }
    Column(Modifier.fillMaxSize()) {
        SearchBar(typed, onChange = { typed = it })
        FilterBar(
            filter = filter,
            genres = (genres as? Load.Ready)?.value.orEmpty(),
            showTypes = !music,
            showFavorites = api.supportsFavorites,
            onChange = { filter = it },
        )
        val query = BrowseQuery(parentId, term, filter, music)
        key(query) { PagedGrid(query, open) }
    }
}

@Composable
private fun PagedGrid(query: BrowseQuery, open: (String) -> Unit) {
    val app = app()
    val paged = remember { app.browseCache.get(query) { start, limit -> app.api.browse(query, start, limit) } }
    LaunchedEffect(paged) { paged.refresh() }
    val grid = rememberLazyGridState()
    val nearEnd by remember { derivedStateOf { grid.lastVisibleIndex() >= paged.items.size - PAGE_SIZE / 2 } }
    LaunchedEffect(nearEnd, paged.items.size) {
        if (nearEnd) paged.loadMore()
    }
    when {
        paged.items.isNotEmpty() -> PosterGrid(paged.items, open, state = grid)
        paged.isLoading -> Skeleton()
        else -> Message(paged.emptyMessage)
    }
}

private fun LazyGridState.lastVisibleIndex(): Int = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0

@Composable
private fun SearchBar(text: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val canListen = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        spokenText(result.data)?.let(onChange)
    }
    Row(
        modifier = Modifier.padding(start = SCREEN_PADDING, end = SCREEN_PADDING, top = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canListen) {
            PillButton(onClick = { startListening(listen) }) { Text("Speak") }
        }
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            label = { androidx.compose.material3.Text("Search by title") },
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Some devices report a recognizer and still have no screen for it. Then the button does nothing. */
private fun startListening(listen: ActivityResultLauncher<Intent>) {
    try {
        listen.launch(voiceIntent())
    } catch (e: ActivityNotFoundException) {
        return
    }
}

private fun voiceIntent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a title")

private fun spokenText(data: Intent?): String? =
    data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
