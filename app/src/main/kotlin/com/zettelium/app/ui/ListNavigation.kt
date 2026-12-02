package com.zettelium.app.ui

import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type

/** Parcours d'une liste au clavier : flèches haut/bas, Entrée ouvre. -1 tant qu'aucune flèche. */
class ListNavigation {
    var selected by mutableStateOf(-1)

    fun handle(event: KeyEvent, count: Int, onOpen: (Int) -> Unit): Boolean {
        if (event.type != KeyEventType.KeyDown || event.isCtrlPressed || event.isAltPressed || event.isShiftPressed) return false
        if (count == 0) return false
        when (event.key) {
            Key.DirectionDown -> selected = (selected + 1).coerceAtMost(count - 1)
            Key.DirectionUp -> selected = (selected - 1).coerceIn(0, count - 1)
            Key.Enter, Key.NumPadEnter -> if (selected in 0 until count) onOpen(selected) else return false
            else -> return false
        }
        return true
    }
}

/**
 * Flèches/Entrée dans un dialogue de liste. [requestFocus] false si un champ de texte prend déjà
 * le focus (les touches lui parviennent alors par ce parent). [onBack] : Retour arrière.
 */
@Composable
fun Modifier.dialogListKeys(
    navigation: ListNavigation,
    count: Int,
    requestFocus: Boolean = true,
    onBack: (() -> Unit)? = null,
    onOpen: (Int) -> Unit,
): Modifier {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val keys by rememberUpdatedState { event: KeyEvent ->
        if (onBack != null && event.type == KeyEventType.KeyDown && event.key == Key.Backspace &&
            !event.isCtrlPressed && !event.isAltPressed && !event.isShiftPressed
        ) {
            onBack()
            true
        } else navigation.handle(event, count, onOpen)
    }
    // Quel que soit l'élément qui a le focus (le dialogue n'en a pas toujours), la fenêtre nous transmet les touches.
    DisposableEffect(Unit) {
        val previous = DialogKeys.handler
        DialogKeys.handler = { keys(it) }
        onDispose { DialogKeys.handler = previous }
    }
    // La fenêtre du dialogue peut ne pas être prête à la première demande : réessayer jusqu'au focus.
    if (requestFocus) LaunchedEffect(focused) {
        var tries = 0
        while (!focused && tries++ < 40) {
            runCatching { requester.requestFocus() }
            delay(50)
        }
    }
    return onFocusChanged { focused = it.hasFocus }.onPreviewKeyEvent { keys(it) }.focusRequester(requester).focusable()
}

/** Touches du dialogue de liste ouvert, lues par la fenêtre avant tout élément. */
object DialogKeys {
    var handler: ((KeyEvent) -> Boolean)? = null
}

/** Même teinte que le focus au Tab (indication Material : texte à 10 %). */
@Composable
fun rowSelectionColor(): Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)

/** Couleurs d'une ligne `ListItem` : surlignée si elle est sélectionnée au clavier. */
@Composable
fun rowColors(selected: Boolean): ListItemColors = ListItemDefaults.colors(
    containerColor = if (selected) rowSelectionColor() else Color.Transparent,
)

/** Fait défiler la liste juste assez pour montrer l'élément sélectionné. */
@Composable
fun KeepSelectionVisible(navigation: ListNavigation, listState: LazyListState) {
    LaunchedEffect(navigation.selected) {
        val index = navigation.selected
        if (index < 0) return@LaunchedEffect
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == index }
        val last = info.visibleItemsInfo.lastOrNull() ?: return@LaunchedEffect
        // Un seul défilement par pas : les mesures lues ensuite ne seraient pas encore à jour.
        when {
            item != null && item.offset < 0 -> listState.scrollToItem(index)
            item != null -> {
                val below = item.offset + item.size - info.viewportEndOffset
                if (below > 0) listState.scrollBy(below.toFloat())
            }
            // Ligne juste sous la dernière : même hauteur supposée.
            index == last.index + 1 -> listState.scrollBy((last.offset + 2 * last.size - info.viewportEndOffset).toFloat())
            else -> listState.scrollToItem(index)
        }
    }
}
