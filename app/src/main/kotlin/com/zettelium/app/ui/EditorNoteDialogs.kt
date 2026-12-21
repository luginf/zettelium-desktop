package com.zettelium.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.data.Repository
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.i18n.tr
import java.io.File

/** Nom, taille et dernière modification du fichier de la note (menu Maintenance). */
@Composable
internal fun NoteInfoDialog(file: File, onDismiss: () -> Unit) {
    val bytes = file.length()
    val size = if (bytes < 1024) "$bytes o" else String.format("%.1f Ko (%d o)", bytes / 1024.0, bytes)
    val modified = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.MEDIUM)
        .format(java.util.Date(file.lastModified()))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.noteInfo")) },
        text = {
            Column {
                Text(file.name, style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Text(tr("editor.infoSize", size))
                Text(tr("editor.infoModified", modified))
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("common.ok")) } },
    )
}

/** Confirmation puis suppression de la note ouverte : retire favori, index et onglet, ferme l'éditeur. */
@Composable
internal fun DeleteNoteDialog(
    state: ZetteliumAppState,
    repo: Repository,
    relativePath: String,
    file: File,
    onFailed: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("browser.deleteConfirmTitle")) },
        text = { Text(tr("browser.deleteConfirmMessage", file.name)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                if (FileRepositoryAccess.deleteNote(file)) {
                    state.hasUnsavedChanges = false
                    state.saveCurrentEditor = null
                    state.onNoteDeleted(repo, relativePath)
                    state.closeTab(EditorTab(repo.id, relativePath))
                } else {
                    onFailed()
                }
            }) { Text(tr("common.delete")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

/** Choix d'ouverture d'un lien : onglet courant ou nouvel onglet. */
@Composable
internal fun LinkOpenChoiceDialog(onCurrent: () -> Unit, onNewTab: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("editor.linkOpenTitle")) },
        text = {
            Column {
                TextButton(onClick = onCurrent) { Text(tr("editor.linkOpenCurrent")) }
                TextButton(onClick = onNewTab) { Text(tr("editor.linkOpenNewTab")) }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("editor.cancel")) } },
    )
}

/** Modifications non enregistrées à la sortie de l'éditeur. */
@Composable
internal fun UnsavedLeaveDialog(onSaveAndLeave: () -> Unit, onDiscard: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("editor.unsavedTitle")) },
        text = { Text(tr("editor.unsavedMessage")) },
        confirmButton = { TextButton(onClick = onSaveAndLeave) { Text(tr("editor.saveAndLeave")) } },
        dismissButton = {
            Row {
                TextButton(onClick = onCancel) { Text(tr("editor.cancel")) }
                TextButton(onClick = onDiscard) { Text(tr("editor.discard")) }
            }
        },
    )
}

@Composable
internal fun ExternalReloadedDialog(onOk: () -> Unit) {
    AlertDialog(
        onDismissRequest = onOk,
        title = { Text(tr("editor.externalChangeTitle")) },
        text = { Text(tr("editor.externalReloaded")) },
        confirmButton = { TextButton(onClick = onOk) { Text(tr("common.ok")) } },
    )
}

/** Fichier modifié sur disque pendant l'édition : écraser, recharger ou annuler. */
@Composable
internal fun ExternalConflictDialog(onOverwrite: () -> Unit, onReload: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("editor.externalChangeTitle")) },
        text = { Text(tr("editor.externalChangeMessage")) },
        confirmButton = { TextButton(onClick = onOverwrite) { Text(tr("editor.externalChangeOverwrite")) } },
        dismissButton = {
            Row {
                TextButton(onClick = onCancel) { Text(tr("editor.cancel")) }
                TextButton(onClick = onReload) { Text(tr("editor.externalChangeReload")) }
            }
        },
    )
}
