package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr

/** Mot de passe d'une note chiffrée à l'ouverture - port de `NotePasswordDialog` Android. */
@Composable
internal fun NotePasswordDialog(error: Boolean, busy: Boolean, onSubmit: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var hidePassword by remember { mutableStateOf(true) }
    val autoFocus = autoFocus(retry = error)
    fun submit() {
        if (password.isNotEmpty() && !busy) onSubmit(password)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.encryptedPasswordTitle")) },
        text = {
            Column {
                Text(tr("editor.encryptedPasswordText"))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text(tr("editor.passwordLabel")) },
                    visualTransformation = if (hidePassword) PasswordVisualTransformation() else VisualTransformation.None,
                    isError = error,
                    supportingText = if (error) {
                        { Text(tr("editor.encryptedPasswordError")) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).then(autoFocus).onEnter { submit() },
                )
                HidePasswordToggle(hidePassword) { hidePassword = it }
            }
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty() && !busy, onClick = { submit() }) {
                Text(tr("editor.encryptedUnlock"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

/** Saisie + confirmation du mot de passe pour "Chiffrer la note". */
@Composable
internal fun EncryptNoteDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var hidePassword by remember { mutableStateOf(true) }
    val mismatch = confirmPassword.isNotEmpty() && password != confirmPassword
    val autoFocus = autoFocus()
    fun confirm() {
        if (password.isNotEmpty() && password == confirmPassword) onConfirm(password)
    }
    val transformation = if (hidePassword) PasswordVisualTransformation() else VisualTransformation.None
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.encryptNoteTitle")) },
        text = {
            Column {
                Text(tr("editor.encryptNoteText"))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    singleLine = true,
                    label = { Text(tr("editor.passwordLabel")) },
                    visualTransformation = transformation,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).then(autoFocus).onEnter { confirm() },
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    singleLine = true,
                    label = { Text(tr("editor.passwordConfirmLabel")) },
                    visualTransformation = transformation,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text(tr("editor.passwordMismatch")) }
                    } else null,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).onEnter { confirm() },
                )
                HidePasswordToggle(hidePassword) { hidePassword = it }
            }
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty() && password == confirmPassword, onClick = { confirm() }) {
                Text(tr("editor.encryptNoteConfirm"))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

@Composable
internal fun DecryptNoteConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.decryptNoteTitle")) },
        text = { Text(tr("editor.decryptNoteText")) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(tr("editor.decryptNoteConfirm")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

/** Renommage depuis l'éditeur ; [currentName] est pré-rempli. */
@Composable
internal fun RenameNoteDialog(currentName: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("browser.renameTitle")) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text(tr("browser.renameLabel")) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onRename(name.trim()) }) { Text(tr("common.ok")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

@Composable
private fun HidePasswordToggle(hidden: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onChange(!hidden) }) {
        Checkbox(checked = hidden, onCheckedChange = onChange)
        Text(tr("editor.passwordHideToggle"))
    }
}

/** Focus du champ à l'ouverture, redemandé quand [retry] change : la fenêtre du dialogue n'est pas toujours prête. */
@Composable
private fun autoFocus(retry: Boolean = false): Modifier {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(retry) {
        var tries = 0
        do {
            runCatching { requester.requestFocus() }
            delay(50)
        } while (!focused && ++tries < 40)
    }
    return Modifier.focusRequester(requester).onFocusChanged { focused = it.isFocused }
}

private fun Modifier.onEnter(action: () -> Unit): Modifier = onPreviewKeyEvent {
    val enter = it.type == KeyEventType.KeyDown && (it.key == Key.Enter || it.key == Key.NumPadEnter)
    if (enter) action()
    enter
}
