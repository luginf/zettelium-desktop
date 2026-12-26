package com.zettelium.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zettelium.app.i18n.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.Collator

/** Dernier dossier parcouru (session), pour rouvrir le sélecteur au même endroit. */
private var lastDirectory: File? = null

/**
 * Sélecteur de dossier ou de fichier de l'application (remplace `JFileChooser`) : suit le thème, la
 * langue et le grossissement de l'interface, identique sous Linux et Windows. [extensions] nul =
 * choix d'un dossier ; sinon choix d'un fichier portant l'une de ces extensions.
 */
@Composable
fun FilePickerDialog(title: String, extensions: Set<String>?, onPick: (File) -> Unit, onDismiss: () -> Unit) {
    var current by remember { mutableStateOf(lastDirectory?.takeIf { it.isDirectory } ?: File(System.getProperty("user.home"))) }
    var pathText by remember { mutableStateOf(current.path) }
    var typing by remember { mutableStateOf(false) }
    var showHidden by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // Contenu avec le dossier dont il vient : pas d'ouverture d'une ligne de l'ancien dossier.
    var listing by remember { mutableStateOf<Pair<File, List<File>?>?>(null) }
    var refresh by remember { mutableStateOf(0) }
    val places = remember { filePickerPlaces() }
    val navigation = remember(current, showHidden) { ListNavigation() }
    val listState = remember(current) { androidx.compose.foundation.lazy.LazyListState() }

    LaunchedEffect(current, showHidden, refresh) {
        val dir = current
        listing = dir to withContext(Dispatchers.IO) { pickerEntries(dir, extensions, showHidden) }
    }
    KeepSelectionVisible(navigation, listState)

    fun go(dir: File) {
        current = dir
        pathText = dir.path
        lastDirectory = dir
        newFolder = null
        error = null
    }

    fun open(file: File) {
        if (file.isDirectory) go(file) else onPick(file)
    }

    fun submitPath() {
        val typed = expandHome(pathText.trim(), File(System.getProperty("user.home")))
        when {
            typed.isDirectory -> go(typed.absoluteFile.normalize())
            extensions != null && typed.isFile && typed.extension.lowercase() in extensions -> onPick(typed.absoluteFile)
            else -> error = tr("picker.notFound")
        }
    }

    fun createFolder() {
        val name = newFolder?.trim().orEmpty()
        val target = File(current, name)
        if (name.isEmpty() || name == "." || name == ".." || name.any { it == '/' || it == '\\' } || !target.mkdir()) {
            error = tr("picker.newFolderFailed")
        } else {
            go(target)
        }
    }

    val loaded = listing?.takeIf { it.first == current }
    val entries = loaded?.second.orEmpty()
    val editing = typing || newFolder != null

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Card(
            Modifier.padding(16.dp).sizeIn(maxWidth = 760.dp, maxHeight = 560.dp).fillMaxSize()
                // Dans un champ de texte, Entrée et Retour arrière gardent leur sens habituel.
                .dialogListKeys(
                    navigation,
                    if (editing) 0 else entries.size,
                    onBack = if (editing) null else ({ current.parentFile?.let { go(it) } }),
                ) { open(entries[it]) },
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TipIconButton(tr("picker.up"), onClick = { current.parentFile?.let { go(it) } }) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = tr("picker.up"))
                    }
                    OutlinedTextField(
                        value = pathText,
                        onValueChange = { pathText = it; error = null },
                        singleLine = true,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp)
                            .onFocusChanged { typing = it.isFocused }
                            .onEnter { submitPath() },
                    )
                    val hiddenLabel = tr(if (showHidden) "picker.hideHidden" else "picker.showHidden")
                    TipIconButton(hiddenLabel, onClick = { showHidden = !showHidden }) {
                        Icon(if (showHidden) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = hiddenLabel)
                    }
                    if (extensions == null) {
                        TipIconButton(tr("picker.newFolder"), onClick = { newFolder = if (newFolder == null) "" else null; error = null }) {
                            Icon(Icons.Filled.CreateNewFolder, contentDescription = tr("picker.newFolder"))
                        }
                    }
                }
                newFolder?.let { name ->
                    val requester = remember { FocusRequester() }
                    LaunchedEffect(Unit) { requester.requestFocus() }
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { newFolder = it; error = null },
                            label = { Text(tr("picker.newFolder")) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).focusRequester(requester).onEnter { createFolder() },
                        )
                        TextButton(onClick = { createFolder() }) { Text(tr("picker.create")) }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp)) }

                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp)) {
                    val wide = maxWidth >= 480.dp
                    Row(Modifier.fillMaxSize()) {
                        if (wide) {
                            ScrollColumn(Modifier.width(180.dp).fillMaxHeight()) {
                                places.forEach { place ->
                                    PickerRow(Icons.Filled.Folder, place.path.takeIf { place.name.isEmpty() } ?: place.name, place == current) { go(place) }
                                }
                            }
                            VerticalDivider(Modifier.padding(horizontal = 8.dp))
                        }
                        when {
                            loaded == null -> LinearProgressIndicator(Modifier.weight(1f))
                            loaded.second == null -> Text(tr("picker.unreadable"), Modifier.weight(1f).padding(12.dp))
                            entries.isEmpty() -> Text(tr("picker.empty"), Modifier.weight(1f).padding(12.dp))
                            else -> ScrollList(Modifier.weight(1f).fillMaxHeight(), listState) {
                                itemsIndexed(entries, key = { _, f -> f.path }) { index, file ->
                                    PickerRow(
                                        if (file.isDirectory) Icons.Filled.Folder else Icons.Filled.Description,
                                        file.name,
                                        index == navigation.selected,
                                    ) { open(file) }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(tr("common.cancel")) }
                    if (extensions == null) {
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { lastDirectory = current; onPick(current) }, enabled = loaded?.second != null) {
                            Text(tr("picker.choose", current.name.ifEmpty { current.path }), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.onEnter(action: () -> Unit) = onPreviewKeyEvent {
    val enter = it.key == Key.Enter || it.key == Key.NumPadEnter
    if (enter && it.type == KeyEventType.KeyDown) action()
    enter
}

@Composable
private fun PickerRow(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    androidx.compose.material3.Surface(
        color = if (selected) rowSelectionColor() else androidx.compose.ui.graphics.Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.small,
    ) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp))
        }
    }
}

/** Dossiers puis fichiers admis ([extensions] nul : dossiers seuls), par nom ; `null` si illisible. */
internal fun pickerEntries(dir: File, extensions: Set<String>?, showHidden: Boolean): List<File>? {
    val children = dir.listFiles() ?: return null
    val byName = compareBy(Collator.getInstance()) { f: File -> f.name }
    val (dirs, files) = children.filter { showHidden || !(it.isHidden || it.name.startsWith(".")) }.partition { it.isDirectory }
    return dirs.sortedWith(byName) +
        if (extensions == null) emptyList() else files.filter { it.extension.lowercase() in extensions }.sortedWith(byName)
}

/** `~` et `~/dossier` désignent le dossier personnel. */
internal fun expandHome(path: String, home: File): File =
    if (path == "~") home else if (path.startsWith("~/")) File(home, path.drop(2)) else File(path)

/** Dossiers usuels de `user-dirs.dirs` (XDG), dans l'ordre d'affichage. */
internal fun parseUserDirs(text: String, home: File): List<File> {
    val found = Regex("""^XDG_(\w+)_DIR="(.*)"""", RegexOption.MULTILINE).findAll(text)
        .associate { it.groupValues[1] to File(it.groupValues[2].replace("\$HOME", home.path)) }
    return listOf("DESKTOP", "DOCUMENTS", "DOWNLOAD", "PICTURES").mapNotNull { found[it] }
}

/** Raccourcis : dossier personnel, dossiers usuels, volumes montés, racines. */
private fun filePickerPlaces(): List<File> {
    val home = File(System.getProperty("user.home"))
    val config = System.getenv("XDG_CONFIG_HOME")?.takeIf { it.isNotBlank() }?.let(::File) ?: File(home, ".config")
    val usual = runCatching { parseUserDirs(File(config, "user-dirs.dirs").readText(), home) }.getOrNull()
        ?: listOf("Desktop", "Documents", "Downloads", "Pictures").map { File(home, it) }
    val user = System.getProperty("user.name")
    val volumes = listOf("/media/$user", "/run/media/$user").flatMap { File(it).listFiles()?.sorted().orEmpty() }
    return (listOf(home) + usual + volumes + File.listRoots().orEmpty()).distinct().filter { it.isDirectory }
}
