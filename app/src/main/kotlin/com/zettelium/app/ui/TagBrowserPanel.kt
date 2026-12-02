package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.remember
import androidx.compose.material3.Card
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.i18n.tr

/**
 * Liste des tags distincts (portée courante de [SearchScreen]) avec leur nombre
 * d'occurrences, du plus fréquent au moins fréquent — permet de parcourir les tags
 * existants plutôt que de devoir en deviner/taper un de mémoire. Clic pour lancer une
 * recherche par ce tag.
 *
 * Rendu dans un `androidx.compose.ui.window.Dialog` (pas de `ModalBottomSheet` façon
 * Android — une feuille qui glisse depuis le bas ne correspond à aucune convention
 * desktop ; `Dialog` est le mécanisme cross-platform standard de Compose pour un
 * panneau modal ici, cohérent avec `RepositoryPickerScreen`/`JFileChooser` qui utilise
 * déjà une fenêtre modale native pour un besoin similaire).
 */
@Composable
fun TagBrowserPanel(tagCounts: List<Pair<String, Int>>, onSelect: (String) -> Unit, onDismiss: () -> Unit) {
    val navigation = remember { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 280.dp, max = 420.dp).dialogListKeys(navigation, tagCounts.size) { onSelect(tagCounts[it].first) }) {
            Text(
                tr("search.tagsTitle"),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            if (tagCounts.isEmpty()) {
                Text(tr("search.tagsEmpty"), modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
            } else {
                ScrollList(Modifier.fillMaxWidth().padding(bottom = 8.dp), listState) {
                    itemsIndexed(tagCounts, key = { _, t -> t.first }) { index, (tag, count) ->
                        ListItem(
                            headlineContent = { Text("#$tag") },
                            trailingContent = { Text(count.toString()) },
                            colors = rowColors(index == navigation.selected),
                            modifier = Modifier.clickable { onSelect(tag) },
                        )
                    }
                }
            }
        }
    }
}
