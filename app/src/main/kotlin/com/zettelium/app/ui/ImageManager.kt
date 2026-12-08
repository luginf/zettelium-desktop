package com.zettelium.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zettelium.app.data.storage.ImageAudit
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.Attachments
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Surface as SkiaSurface
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Note dont on gère les images : [path] relatif au dépôt, [folder] son dossier, [text] son texte courant. */
class ImageManagerNote(val path: String, val folder: String, val text: () -> String)

private fun kb(bytes: Long) = ((bytes + 1023) / 1024).toInt()

/** Vignette d'au plus [side] pixels, sans garder le bitmap plein format. */
private fun loadThumbnail(file: File, side: Int = 112): ImageBitmap? = runCatching {
    val image = org.jetbrains.skia.Image.makeFromEncoded(file.readBytes())
    val scale = minOf(1f, side.toFloat() / maxOf(image.width, image.height))
    val w = (image.width * scale).toInt().coerceAtLeast(1)
    val h = (image.height * scale).toInt().coerceAtLeast(1)
    val surface = SkiaSurface.makeRasterN32Premul(w, h)
    surface.canvas.drawImageRect(
        image, org.jetbrains.skia.Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
        org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()),
        org.jetbrains.skia.SamplingMode.LINEAR, null, true,
    )
    surface.makeImageSnapshot().toComposeImageBitmap()
}.getOrNull()

@Composable
private fun Thumbnail(file: File) {
    val bitmap by produceThumbnail(file)
    Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(56.dp)) }
    }
}

@Composable
private fun produceThumbnail(file: File): androidx.compose.runtime.State<ImageBitmap?> {
    val state = remember(file) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file) { state.value = withContext(Dispatchers.IO) { loadThumbnail(file) } }
    return state
}

/**
 * Gestion des images : celles de la note ([note], effacer une à une) et les orphelines du dépôt
 * (aucune note ne les cite). [onNoteImageDeleted] reçoit le chemin dépôt d'une image de la note
 * effacée (l'éditeur en retire la ligne) ; [onChanged] : le contenu du dépôt a changé.
 * Les fichiers sont effacés définitivement, après confirmation.
 */
@Composable
fun ImageManagerDialog(
    root: File,
    extensions: List<String>,
    allExtensions: Boolean,
    note: ImageManagerNote?,
    onNoteImageDeleted: (String) -> Unit,
    onChanged: () -> Unit,
    onClose: () -> Unit,
) {
    var tab by remember { mutableStateOf(0) }
    var audit by remember { mutableStateOf<ImageAudit.Result?>(null) }
    var scanned by remember { mutableStateOf(0) }
    var version by remember { mutableStateOf(0) }
    val cancelled = remember { AtomicBoolean(false) }

    LaunchedEffect(version) {
        audit = null
        scanned = 0
        audit = withContext(Dispatchers.IO) {
            ImageAudit.scan(root, extensions, allExtensions, progress = { scanned = it }, cancelled = { cancelled.get() })
        }
    }
    DisposableEffect(Unit) { onDispose { cancelled.set(true) } }

    var message by remember { mutableStateOf<String?>(null) }
    var confirmOne by remember { mutableStateOf<String?>(null) }   // chemin dépôt
    var confirmMany by remember { mutableStateOf<List<ImageAudit.ImageInfo>?>(null) }
    var checked by remember { mutableStateOf(setOf<String>()) }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.medium, tonalElevation = 6.dp, modifier = Modifier.widthIn(min = 420.dp, max = 640.dp).heightIn(max = 600.dp)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("imageManager.title"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text(tr("image.close")) }
                }
                if (note != null) {
                    TabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(tr("imageManager.thisNote")) })
                        Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(tr("imageManager.orphans")) })
                    }
                }
                val result = audit
                if (result == null) {
                    Text(tr("imageManager.scanning", scanned), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 4.dp)) }
                if (note != null && tab == 0) {
                    NoteImages(root, note, result, onDelete = { confirmOne = it })
                } else {
                    OrphanImages(root, result, checked, onCheck = { path, on -> checked = if (on) checked + path else checked - path },
                        onSelectAll = { all -> checked = if (all) result?.orphans?.mapTo(HashSet()) { it.path } ?: emptySet() else emptySet() },
                        onDelete = { confirmMany = it })
                }
            }
        }
    }

    confirmOne?.let { path ->
        val image = audit?.images?.firstOrNull { it.path == path }
        val others = image?.let { audit?.usedBy(it, note?.path) }.orEmpty()
        AlertDialog(
            onDismissRequest = { confirmOne = null },
            title = { Text(tr("imageManager.deleteOne", path.substringAfterLast('/'))) },
            text = {
                Column {
                    Text(tr("imageManager.removeLink"))
                    if (others.isNotEmpty()) Text(tr("imageManager.stillUsed", others.take(5).joinToString(", ") + if (others.size > 5) "..." else ""), Modifier.padding(top = 8.dp))
                    Text(tr("imageManager.permanent"), Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmOne = null
                    if (File(root, path).delete()) {
                        onNoteImageDeleted(path)
                        onChanged()
                        message = tr("imageManager.deleted", 1)
                        version++
                    }
                }) { Text(tr("imageManager.delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmOne = null }) { Text(tr("image.cancel")) } },
        )
    }
    confirmMany?.let { images ->
        AlertDialog(
            onDismissRequest = { confirmMany = null },
            title = { Text(tr("imageManager.deleteMany", images.size, images.sumOf { kb(it.sizeBytes) })) },
            text = { Text(tr("imageManager.permanent")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmMany = null
                    val done = images.count { File(root, it.path).delete() }
                    checked = emptySet()
                    onChanged()
                    message = tr("imageManager.deleted", done)
                    version++
                }) { Text(tr("imageManager.delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmMany = null }) { Text(tr("image.cancel")) } },
        )
    }
}

@Composable
private fun NoteImages(root: File, note: ImageManagerNote, audit: ImageAudit.Result?, onDelete: (String) -> Unit) {
    // Images citées par la texte courant de la note, présentes ou non sur le disque.
    val paths = remember(audit) {
        Attachments.imageRefs(note.text()).mapNotNull { Attachments.resolve(note.folder, it.second) }.distinct()
    }
    if (paths.isEmpty()) {
        Text(tr("imageManager.noneNote"), Modifier.padding(vertical = 12.dp))
        return
    }
    LazyColumn(Modifier.padding(top = 8.dp)) {
        items(paths) { path ->
            val file = File(root, path)
            val info = audit?.images?.firstOrNull { it.path == path }
            val others = info?.let { audit.usedBy(it, note.path) }.orEmpty()
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Thumbnail(file)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (file.isFile) "${kb(file.length())} Ko" else tr("imageManager.missing"),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (file.isFile) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                    if (others.isNotEmpty()) {
                        Text(tr("imageManager.usedElsewhere", others.take(3).joinToString(", ") + if (others.size > 3) "..." else ""), style = MaterialTheme.typography.bodySmall)
                    }
                }
                // Effacer seulement une fois les autres notes analysées : sinon on ne sait pas qui l'utilise.
                IconButton(enabled = file.isFile && audit != null, onClick = { onDelete(path) }) {
                    Icon(Icons.Filled.Delete, contentDescription = tr("imageManager.delete"))
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun OrphanImages(
    root: File,
    audit: ImageAudit.Result?,
    checked: Set<String>,
    onCheck: (String, Boolean) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onDelete: (List<ImageAudit.ImageInfo>) -> Unit,
) {
    if (audit == null) return
    val orphans = audit.orphans
    Text(tr("imageManager.orphansHint"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
    if (audit.encrypted + audit.unreadable > 0) {
        Text(tr("imageManager.encryptedWarning", audit.encrypted + audit.unreadable), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
    }
    if (orphans.isEmpty()) {
        Text(tr("imageManager.noneOrphans"), Modifier.padding(vertical = 12.dp))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
        TextButton(onClick = { onSelectAll(true) }) { Text(tr("imageManager.selectAll")) }
        TextButton(onClick = { onSelectAll(false) }) { Text(tr("imageManager.selectNone")) }
        Box(Modifier.weight(1f))
        TextButton(enabled = checked.isNotEmpty(), onClick = { onDelete(orphans.filter { it.path in checked }) }) {
            Text(tr("imageManager.deleteChecked", checked.size))
        }
    }
    LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(orphans) { image ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = image.path in checked, onCheckedChange = { onCheck(image.path, it) })
                Thumbnail(File(root, image.path))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(image.path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${kb(image.sizeBytes)} Ko", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider()
        }
    }
}
