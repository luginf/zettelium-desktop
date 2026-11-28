package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.data.Note
import com.zettelium.app.i18n.tr

/**
 * Liste des notes qui référencent, via `[[cible|zkId]]`, l'ID Zettelkasten de la note
 * actuellement ouverte (PLAN.md Phase 5). Affichée dans une fenêtre modale (`Dialog`,
 * voir `TagBrowserPanel.kt` pour le même choix), pas intégrée en permanence dans la mise
 * en page de l'éditeur — garde le plein écran pour l'édition.
 */
@Composable
fun BacklinksPanel(backlinks: List<Note>, onOpenNote: (Note) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 280.dp, max = 420.dp)) {
            Text(
                tr("backlinks.title", backlinks.size),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            if (backlinks.isEmpty()) {
                Text(tr("backlinks.empty"), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    items(backlinks, key = { it.repositoryId + "/" + it.path }) { note ->
                        ListItem(
                            headlineContent = { Text(note.fileName) },
                            supportingContent = { if (note.title != note.fileName) Text(note.title) },
                            modifier = Modifier.clickable { onOpenNote(note) },
                        )
                    }
                }
            }
        }
    }
}
