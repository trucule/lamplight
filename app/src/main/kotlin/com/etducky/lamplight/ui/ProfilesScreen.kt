package com.etducky.lamplight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/** Switches between users who have signed in on this device, without typing a password again. */
@Composable
fun ProfilesScreen(onSwitched: () -> Unit, onAdd: () -> Unit, onSignedOut: () -> Unit) {
    val session = app().session
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Who is watching?", style = MaterialTheme.typography.headlineSmall)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(session.profiles) { profile ->
                PillButton(onClick = {
                    session.activate(profile)
                    onSwitched()
                }) { Text(profile.name) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton(onClick = onAdd, modifier = Modifier.initialFocus()) { Text("Add profile") }
            if (session.isLoggedIn) {
                PillButton(onClick = {
                    session.signOut()
                    onSignedOut()
                }) { Text("Sign out ${session.activeName}") }
            }
        }
    }
}
