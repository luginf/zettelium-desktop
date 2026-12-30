package com.zettelium.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.zettelium.app.data.storage.NoteFavoritesStore
import com.zettelium.app.data.Repository
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.ZettelkastenLinks

/** Boîtes de dialogue ouvertes depuis le menu "⋮" de l'éditeur (drapeaux gérés par `EditorScreen`). */
internal enum class EditorDialog {
    RENAME, INFO, DELETE, GRAPH, IMAGE_MANAGER, ENCRYPT, DECRYPT_CONFIRM, BACKUP_RESTORE, PLUGIN_RUN, LINK_PICKER,
}

/** Actions que le menu "⋮" déclenche : implémentées par `EditorScreen`, qui possède l'état. */
internal class EditorMenuActions(
    val dismiss: () -> Unit,
    val setPage: (String?) -> Unit,
    val open: (EditorDialog) -> Unit,
    val openTagPicker: () -> Unit,
    val toggleSearch: () -> Unit,
    val openReplace: () -> Unit,
    val toggleDistractionFree: () -> Unit,
    val insertAtCursor: (String) -> Unit,
    val undo: () -> Unit,
    val redo: () -> Unit,
    val createBackup: () -> Unit,
    val pickImage: () -> Unit,
    val requestLeave: (() -> Unit) -> Unit,
    val goToOwnId: () -> Unit,
    val canUndo: Boolean,
    val canRedo: Boolean,
)

/** Contenu du menu "⋮" de l'éditeur : page principale, "zettelkasten" ou "maintenance". */
@Composable
internal fun EditorOverflowMenu(
    expanded: Boolean,
    page: String?,
    state: ZetteliumAppState,
    repo: Repository,
    screen: Screen.Editor,
    previewMode: Boolean,
    isEncrypted: Boolean,
    a: EditorMenuActions,
) {
    val config = state.config
    val external = screen.repositoryId == EXTERNAL_REPOSITORY_ID
    DropdownMenu(expanded = expanded, onDismissRequest = a.dismiss) {
        if (page == "zettelkasten") {
            DropdownMenuItem(
                text = { Text(tr("settings.zettelkastenSection"), style = MaterialTheme.typography.titleSmall) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                onClick = { a.setPage(null) },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(tr("editor.insertId")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.INSERT_ID) },
                leadingIcon = { Icon(Icons.Filled._123, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.insertAtCursor(ZettelkastenLinks.generateId(format = config.idGenerationFormat))
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.insertLink")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.INSERT_LINK) },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.LINK_PICKER)
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.goToId")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.GO_TO_ID) },
                leadingIcon = { Icon(Icons.Filled.GpsFixed, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.goToOwnId()
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.insertTag")) },
                leadingIcon = { Icon(Icons.Filled.Numbers, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.openTagPicker()
                },
            )
        } else if (page == "maintenance") {
            DropdownMenuItem(
                text = { Text(tr("editor.maintenance"), style = MaterialTheme.typography.titleSmall) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                onClick = { a.setPage(null) },
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(tr("editor.renameNote")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.RENAME) },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.RENAME)
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.noteInfo")) },
                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.INFO)
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.deleteNote")) },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.DELETE)
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.manageImages")) },
                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.IMAGE_MANAGER)
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.createBackup")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.CREATE_BACKUP) },
                leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.createBackup()
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.restoreBackup")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.RESTORE_BACKUP) },
                leadingIcon = { Icon(Icons.Filled.Restore, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.open(EditorDialog.BACKUP_RESTORE)
                },
            )
            val isFavorite = NoteFavoritesStore.isFavorite(config.favorites, repo.id, screen.relativePath)
            DropdownMenuItem(
                text = { Text(tr(if (isFavorite) "browser.unfavorite" else "browser.favorite")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.FAVORITE) },
                leadingIcon = {
                    Icon(if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, contentDescription = null)
                },
                onClick = {
                    a.dismiss()
                    state.toggleFavorite(repo.id, screen.relativePath)
                },
            )
            // Chiffrement façon QOwnNotes : l'action proposée dépend de l'état courant.
            if (!isEncrypted) {
                DropdownMenuItem(
                    text = { Text(tr("editor.encryptNote")) },
                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                    onClick = {
                        a.dismiss()
                        a.open(EditorDialog.ENCRYPT)
                    },
                )
            } else {
                DropdownMenuItem(
                    text = { Text(tr("editor.decryptNote")) },
                    leadingIcon = { Icon(Icons.Filled.LockOpen, contentDescription = null) },
                    onClick = {
                        a.dismiss()
                        a.open(EditorDialog.DECRYPT_CONFIRM)
                    },
                )
            }
        } else {
            if (!previewMode) {
                DropdownMenuItem(
                    text = { Text(tr("editor.undo")) },
                    leadingIcon = { Icon(Icons.Filled.Undo, contentDescription = null) },
                    onClick = { a.dismiss(); a.undo() },
                    enabled = a.canUndo,
                )
                DropdownMenuItem(
                    text = { Text(tr("editor.redo")) },
                    leadingIcon = { Icon(Icons.Filled.Redo, contentDescription = null) },
                    onClick = { a.dismiss(); a.redo() },
                    enabled = a.canRedo,
                )
            }
            // Recherche aussi en aperçu : repasse alors en édition puis ouvre la barre.
            DropdownMenuItem(
                text = { Text(tr("editor.search")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.SEARCH) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.toggleSearch()
                },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.replace")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.REPLACE) },
                leadingIcon = { Icon(Icons.Filled.FindReplace, contentDescription = null) },
                onClick = { a.dismiss(); a.openReplace() },
            )
            DropdownMenuItem(
                text = { Text(tr("editor.distractionFree")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.DISTRACTION_FREE) },
                leadingIcon = { Icon(Icons.Filled.Fullscreen, contentDescription = null) },
                onClick = { a.dismiss(); a.toggleDistractionFree() },
            )
            if (!external) {
                DropdownMenuItem(
                    text = { Text(tr("editor.graph")) },
                    leadingIcon = { Icon(Icons.Filled.Hub, contentDescription = null) },
                    onClick = { a.dismiss(); a.open(EditorDialog.GRAPH) },
                )
            }
            if (!previewMode && !external) {
                SubMenuEntry(tr("settings.zettelkastenSection"), Icons.Filled.Numbers) { a.setPage("zettelkasten") }
                DropdownMenuItem(
                    text = { Text(tr("editor.insertImage")) },
                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                    onClick = {
                        a.dismiss()
                        a.pickImage()
                    },
                )
            }
            HorizontalDivider()
            if (external) {
                DropdownMenuItem(
                    text = { Text(tr("editor.plugins")) },
                    leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
                    onClick = { a.dismiss(); state.showPlugins = true },
                )
            }
            if (!external) {
                DropdownMenuItem(
                    text = { Text(tr("editor.plugins")) },
                    trailingIcon = { ShortcutHint(state, ShortcutAction.PLUGINS) },
                    leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
                    onClick = {
                        a.dismiss()
                        a.open(EditorDialog.PLUGIN_RUN)
                    },
                )
                SubMenuEntry(tr("editor.maintenance"), Icons.Filled.Handyman) { a.setPage("maintenance") }
            }
            // Réglages depuis n'importe quelle note ; "retour" y ramène ici (la note
            // est rouverte depuis le disque, d'où la confirmation si modifiée).
            DropdownMenuItem(
                text = { Text(tr("editor.settings")) },
                trailingIcon = { ShortcutHint(state, ShortcutAction.SETTINGS) },
                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.requestLeave { state.openSettings(screen) }
                },
            )
            DropdownMenuItem(
                text = { Text(tr("help.title")) },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) },
                onClick = {
                    a.dismiss()
                    a.requestLeave { state.openHelp(screen) }
                },
            )
        }
    }
}

/** Entrée du menu "⋮" qui ouvre un sous-menu. */
@Composable
internal fun SubMenuEntry(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        onClick = onClick,
    )
}
