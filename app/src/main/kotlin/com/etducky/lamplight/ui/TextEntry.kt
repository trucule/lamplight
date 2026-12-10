package com.etducky.lamplight.ui

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation

private val SELECT_KEYS = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter)

/**
 * Every text box in the app. On a touch screen it behaves like any text box. With a remote,
 * moving onto it only highlights it. The on-screen
 * keyboard opens when Select is pressed, and closes on Done or when focus moves away, so
 * stepping through a form never throws a keyboard in the way.
 */
@Composable
fun AppTextField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    onChange: (String) -> Unit,
) {
    // A finger taps straight into a box, so only the remote needs the press-Select-to-type step.
    val byRemote = LocalIsTv.current
    var editing by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(editing) {
        if (editing) keyboard?.show()
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { androidx.compose.material3.Text(label) },
        singleLine = true,
        readOnly = byRemote && !editing,
        visualTransformation = if (hidden) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            editing = false
            keyboard?.hide()
        }),
        modifier = modifier
            .onFocusChanged { if (!it.isFocused) editing = false }
            .onPreviewKeyEvent { event -> byRemote && startsEditing(event, editing) { editing = true } },
    )
}

/** Select on a box that is not being edited starts editing. The press is used up either way. */
private fun startsEditing(event: KeyEvent, editing: Boolean, start: () -> Unit): Boolean {
    if (editing || event.key !in SELECT_KEYS) return false
    if (event.type == KeyEventType.KeyUp) start()
    return true
}
