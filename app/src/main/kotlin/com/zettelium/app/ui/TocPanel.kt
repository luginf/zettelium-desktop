package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.TocEntry

/**
 * Table des matières de la note ouverte (gap Phase 6quater/PLAN.md comblé — `Txt2TagsToc`
 * était porté/testé depuis le round 1 mais sans aucun panneau UI, voir CLAUDE.md round 4).
 * Fenêtre modale (`Dialog`, même convention que `BacklinksPanel`/`TagBrowserPanel`), pas un
 * panneau permanent — garde le plein écran pour l'édition. [onSelect] reçoit l'INDEX de
 * l'entrée choisie dans [entries] (pas directement l'entrée) : `EditorScreen.navigateToToc`
 * en a besoin pour retrouver le bloc `Heading` correspondant via `headingBlockIndices`
 * (même correspondance 1-pour-1 que côté Android, voir doc de `Txt2TagsToc`). Un titre est
 * indenté selon son niveau (`entry.level`, 1 = le moins indenté).
 */
@Composable
fun TocPanel(entries: List<TocEntry>, onSelect: (Int) -> Unit, onDismiss: () -> Unit) {
    val navigation = remember { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 280.dp, max = 420.dp).dialogListKeys(navigation, entries.size) { onSelect(it) }) {
            Text(
                tr("editor.tocTitle"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            if (entries.isEmpty()) {
                Text(tr("editor.tocEmpty"), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            } else {
                ScrollList(Modifier.fillMaxWidth().padding(bottom = 8.dp), listState) {
                    itemsIndexed(entries) { index, entry ->
                        ListItem(
                            headlineContent = { Text(entry.title.ifBlank { "…" }) },
                            colors = rowColors(index == navigation.selected),
                            modifier = Modifier
                                .padding(start = ((entry.level - 1) * 16).dp)
                                .clickable { onSelect(index) },
                        )
                    }
                }
            }
        }
    }
}
