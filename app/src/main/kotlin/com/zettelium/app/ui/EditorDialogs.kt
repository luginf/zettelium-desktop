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
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                HidePasswordToggle(hidePassword) { hidePassword = it }
            }
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty() && !busy, onClick = { onSubmit(password) }) {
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
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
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
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                HidePasswordToggle(hidePassword) { hidePassword = it }
            }
        },
        confirmButton = {
            TextButton(enabled = password.isNotEmpty() && password == confirmPassword, onClick = { onConfirm(password) }) {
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
