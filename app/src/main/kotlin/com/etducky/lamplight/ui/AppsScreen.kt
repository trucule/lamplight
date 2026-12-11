package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.etducky.lamplight.DeviceModes
import com.etducky.lamplight.data.InstalledApp
import com.etducky.lamplight.data.chosenApps
import com.etducky.lamplight.data.toggleChosen

private val APP_CARD_WIDTH = 220.dp

/**
 * Other apps on the device, opened from here. It keeps them within reach when Lamplight is the
 * home screen. Only the apps that have been chosen are shown.
 */
@Composable
fun AppsScreen() {
    val context = LocalContext.current
    val session = app().session
    val installed = remember { DeviceModes.installedApps(context) }
    var chosen by remember { mutableStateOf(session.chosenApps) }
    var choosing by remember { mutableStateOf(chosen.isEmpty()) }
    var problem by remember { mutableStateOf("") }
    val toggle: (String) -> Unit = { id ->
        chosen = toggleChosen(chosen, id)
        session.chosenApps = chosen
    }
    val shown = chosenApps(installed, chosen)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(APP_CARD_WIDTH),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = SCREEN_PADDING, vertical = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { AppsBar(choosing, shown.isEmpty(), problem) { choosing = !choosing } }
        if (choosing) {
            items(installed, key = { "pick-" + it.id }) { app -> ToggleChip(app.name, app.id in chosen) { toggle(app.id) } }
        } else {
            items(shown, key = { it.id }) { app ->
                AppTile(app) { problem = if (DeviceModes.openApp(context, app.id)) "" else "${app.name} could not be opened." }
            }
        }
    }
}

@Composable
private fun AppsBar(choosing: Boolean, noneChosen: Boolean, problem: String, onToggle: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Apps", style = MaterialTheme.typography.headlineSmall)
            PillButton(onClick = onToggle, modifier = Modifier.initialFocus()) { Text(if (choosing) "Done" else "Choose apps") }
        }
        if (choosing) Text("Pick the apps to show here. An app store in the list lets you install more.", color = Mist)
        if (!choosing && noneChosen) Text("No apps chosen yet.", color = Mist)
        if (problem.isNotEmpty()) Text(problem, color = Mist)
    }
}

@Composable
private fun AppTile(app: InstalledApp, onOpen: () -> Unit) {
    val context = LocalContext.current
    val picture = remember(app.id) { DeviceModes.appPicture(context, app.id) }
    AppCard(onClick = onOpen) {
        AsyncImage(
            model = picture,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().height(110.dp).padding(8.dp),
        )
        Text(app.name, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp))
    }
}
