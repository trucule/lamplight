package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.etducky.lamplight.data.LinkCode
import com.etducky.lamplight.data.MediaServer
import com.etducky.lamplight.data.ServerKind
import com.etducky.lamplight.data.friendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val LINK_POLL_MS = 2_000L
private const val LINK_POLLS = 150

/**
 * Pick the kind of server, give its address, then sign in the way that server expects:
 * a username and password for Emby and Jellyfin, a link code for Plex.
 */
@Composable
fun LoginScreen(onSignedIn: () -> Unit) {
    val app = app()
    var kind by rememberSaveable { mutableStateOf(app.session.kind) }
    var server by rememberSaveable { mutableStateOf("") }
    val api = app.server(kind)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Connect to your server", style = MaterialTheme.typography.headlineMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ServerKind.entries.forEach { option -> ToggleChip(option.label, option == kind) { kind = option } }
        }
        Field("Server address, for example media.example.com", server) { server = it }
        if (api.usesLinkCode) LinkSignIn(api, server, onSignedIn) else PasswordSignIn(api, server, onSignedIn)
    }
}

@Composable
private fun PasswordSignIn(api: MediaServer, server: String, onSignedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    Field("Username", username) { username = it }
    Field("Password", password, PasswordVisualTransformation()) { password = it }
    PillButton(primary = true, onClick = {
        status = "Signing in…"
        scope.launchSafely(onError = { status = it }) {
            api.login(server, username, password)
            onSignedIn()
        }
    }) { Text("Sign in") }
    Text(status, color = Mist)
}

/** Shows a short code to enter on another device, then waits for the account to be connected. */
@Composable
private fun LinkSignIn(api: MediaServer, server: String, onSignedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    var link by remember { mutableStateOf<LinkCode?>(null) }
    var status by remember { mutableStateOf("") }
    PillButton(primary = true, onClick = {
        status = if (server.isBlank()) "Enter the server address first." else ""
        if (server.isNotBlank()) scope.launchSafely(onError = { status = it }) { link = api.requestLinkCode() }
    }) { Text(if (link == null) "Get a link code" else "Get a new code") }
    link?.let { current ->
        Text("On a phone or computer, open ${current.url} and enter this code.")
        Text(current.code, style = MaterialTheme.typography.displayMedium)
        LaunchedEffect(current) { status = waitForLink(api, server, current, onSignedIn) }
    }
    Text(status, color = Mist)
}

/** Returns the message to show when waiting ends without a sign-in, or an empty string after one. */
private suspend fun waitForLink(api: MediaServer, server: String, link: LinkCode, onSignedIn: () -> Unit): String {
    repeat(LINK_POLLS) {
        delay(LINK_POLL_MS)
        val linked = try {
            api.completeLink(server, link)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return friendlyMessage(e)
        }
        if (linked) {
            onSignedIn()
            return ""
        }
    }
    return "That code has expired. Get a new one."
}

@Composable
private fun Field(
    label: String,
    value: String,
    transformation: VisualTransformation = VisualTransformation.None,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { androidx.compose.material3.Text(label) },
        singleLine = true,
        visualTransformation = transformation,
        modifier = Modifier.width(480.dp),
    )
}
