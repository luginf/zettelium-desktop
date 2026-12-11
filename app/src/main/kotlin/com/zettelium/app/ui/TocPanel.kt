package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.style.TextOverflow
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
 * Fenêtre modale (`Dialog`, même convention que `BacklinksPanel`/`TagBrowserPanel`) ; l'épingle
 * ([onPin]) la remplace par [PinnedTocPanel]. [onSelect] reçoit l'INDEX de
 * l'entrée choisie dans [entries] (pas directement l'entrée) : `EditorScreen.navigateToToc`
 * en a besoin pour retrouver le bloc `Heading` correspondant via `headingBlockIndices`
 * (même correspondance 1-pour-1 que côté Android, voir doc de `Txt2TagsToc`). Un titre est
 * indenté selon son niveau (`entry.level`, 1 = le moins indenté).
 */
@Composable
fun TocPanel(entries: List<TocEntry>, onSelect: (Int) -> Unit, onDismiss: () -> Unit, onPin: () -> Unit) {
    val navigation = remember { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 280.dp, max = 420.dp).dialogListKeys(navigation, entries.size) { onSelect(it) }) {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tr("editor.tocTitle"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TipIconButton(tr("editor.tocPin"), onClick = onPin) {
                    Icon(Icons.Outlined.PushPin, contentDescription = tr("editor.tocPin"))
                }
            }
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

/**
 * Table des matières épinglée à droite de la note. Rien n'y prend le focus : la frappe reste dans
 * l'éditeur. [current] : entrée où se trouve le curseur (ou le haut de l'aperçu), -1 avant la première.
 */
@Composable
internal fun PinnedTocPanel(entries: List<TocEntry>, current: () -> Int, onSelect: (Int) -> Unit, onUnpin: () -> Unit) {
    val listState = rememberLazyListState()
    val latest by rememberUpdatedState(current)
    val selected by remember { derivedStateOf { latest() } }
    LaunchedEffect(selected) {
        if (selected >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == selected }) listState.scrollToItem(selected)
    }
    Row(Modifier.fillMaxHeight().width(220.dp)) {
        VerticalDivider()
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    tr("editor.tocTitle"),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TipIconButton(tr("editor.tocUnpin"), onClick = onUnpin, modifier = Modifier.focusProperties { canFocus = false }) {
                    Icon(Icons.Filled.PushPin, contentDescription = tr("editor.tocUnpin"))
                }
            }
            if (entries.isEmpty()) {
                Text(tr("editor.tocEmpty"), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
            } else {
                ScrollList(Modifier.weight(1f).fillMaxWidth(), listState) {
                    itemsIndexed(entries) { index, entry ->
                        Text(
                            entry.title.ifBlank { "…" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (index == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.fillMaxWidth()
                                .focusProperties { canFocus = false }
                                .clickable { onSelect(index) }
                                .padding(start = (12 + (entry.level - 1) * 12).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
