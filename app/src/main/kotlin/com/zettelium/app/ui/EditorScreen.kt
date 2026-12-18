package com.zettelium.app.ui

import androidx.compose.material.icons.filled.Hub
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.filled.Image
import com.zettelium.app.data.storage.ImageFiles
import com.zettelium.app.parser.CustomSyntax
import com.zettelium.app.parser.Attachments
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.ContextMenuDataProvider
import androidx.compose.foundation.ContextMenuItem
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Toc
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Numbers
import androidx.compose.material.icons.filled._123
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zettelium.app.parser.levelOneTitle
import com.zettelium.app.data.Note
import com.zettelium.app.data.storage.ExternalChangeDetector
import com.zettelium.app.data.storage.FileRepositoryAccess
import com.zettelium.app.data.storage.LinkRepair
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.Heading
import com.zettelium.app.parser.Txt2TagsChecklist
import com.zettelium.app.parser.Txt2TagsParser
import com.zettelium.app.parser.Txt2TagsToc
import com.zettelium.app.parser.ZettelkastenLinks
import com.zettelium.app.plugin.PluginChoice
import com.zettelium.app.plugin.PluginEntry
import com.zettelium.app.plugin.PluginHost
import com.zettelium.app.plugin.PluginOutcome
import com.zettelium.app.plugin.openPluginHtmlPage
import com.zettelium.app.plugin.stripPluginCursorMarker
import com.zettelium.app.crypto.NoteCrypto
import com.zettelium.app.data.storage.NoteFavoritesStore
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

/**
 * Éditeur — `BasicTextField` Compose Desktop (PLAN.md décision 5), PAS de composant
 * virtualisé façon `FlingEditText` (contrainte Android absente ici). Étendu Phase 3-5 par
 * rapport au squelette round 1 : coloration syntaxique ([SyntaxHighlightTransformation]),
 * bascule aperçu ([PreviewContent]), annuler/rétablir ([EditorUndoStack]), recherche dans
 * la note ([EditorSearch]), insertion d'ID/lien Zettelkasten, panneau de backlinks
 * ([BacklinksPanel]), cases à cocher interactives en aperçu ([Txt2TagsChecklist]), et un
 * garde-fou "enregistrer avant de quitter" (gap noté Phase 2, comblé ici).
 *
 * `TextFieldValue` (pas juste `String`) : nécessaire pour piloter la sélection depuis du
 * code (sauter à une correspondance de recherche, positionner le curseur après une
 * insertion) — un simple `String` + `remember { mutableStateOf(...) }` ne le permettrait
 * pas. La coloration syntaxique passe par un `VisualTransformation` à `OffsetMapping
 * .Identity` (voir `SyntaxHighlighting.kt`) : elle ne change jamais la longueur du texte
 * affiché, donc aucun risque de désynchronisation curseur/frappe (piège Android rounds
 * 15/19bis/20 — classe de problème qui n'existe pas avec ce mécanisme).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun EditorScreen(state: ZetteliumAppState, screen: Screen.Editor) {
    val repo = state.repositoryById(screen.repositoryId)
    if (repo == null) {
        state.screen = Screen.RepositoryList
        return
    }
    val root = File(repo.rootPath)
    val file = File(root, screen.relativePath)
    val config = state.config

    // Garde-fou : ni image ni autre binaire dans l'éditeur (ancien onglet compris).
    if (remember(screen.relativePath) { ImageFiles.isUnreadable(file) }) {
        Column(Modifier.padding(24.dp)) {
            Text(tr("editor.notText", file.name))
            TextButton(onClick = { state.screen = Screen.Browser(repo.id, screen.relativePath.substringBeforeLast('/', "")) }) { Text("OK") }
        }
        return
    }

    var textFieldValue by remember(screen.relativePath) { mutableStateOf(TextFieldValue("")) }
    var loaded by remember(screen.relativePath) { mutableStateOf(false) }
    var dirty by remember(screen.relativePath) { mutableStateOf(false) }
    // Réglage GLOBAL (pas par note, voir `AppConfigState.previewModeEnabled`) — gap Android
    // round 44 comblé : retour utilisateur "le mode prévisualisation devrait rester fixe même
    // lorsqu'on change de page ou de note, il faut la décocher explicitement". Avant ce round,
    // c'était un `remember(screen.relativePath)` local, réinitialisé à chaque note.
    val previewMode = state.config.previewModeEnabled
    var showSearch by remember(screen.relativePath) { mutableStateOf(false) }
    var searchQuery by remember(screen.relativePath) { mutableStateOf("") }
    var searchFocusRequest by remember { mutableStateOf(0) }
    var showLinkPicker by remember { mutableStateOf(false) }
    var showBacklinks by remember { mutableStateOf(false) }
    var showGraph by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }
    // Incrémenté pour rendre le focus à l'éditeur après une action de la table des matières.
    var editorFocusRequest by remember { mutableStateOf(0) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    // Sous-menu affiché dans le menu "⋮" : null (menu principal), "maintenance" ou "zettelkasten".
    var overflowPage by remember { mutableStateOf<String?>(null) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showEncryptDialog by remember { mutableStateOf(false) }
    var showDecryptConfirm by remember { mutableStateOf(false) }
    // Notes chiffrées façon QOwnNotes (`NoteCrypto`, port de `EditorViewModel` Android) :
    // `isEncrypted` = le fichier sera (re)chiffré à l'enregistrement ; `cryptoPassword` = mot de
    // passe de session (jamais persisté) ; `pendingUnlock` = contenu brut + bloc en attente de
    // mot de passe (l'éditeur reste masqué, `loaded` = false, tant qu'il n'est pas résolu).
    var isEncrypted by remember(screen.relativePath) { mutableStateOf(false) }
    var cryptoPassword by remember(screen.relativePath) { mutableStateOf<String?>(null) }
    var pendingUnlock by remember(screen.relativePath) { mutableStateOf<Pair<String, NoteCrypto.EncryptedBlockMatch>?>(null) }
    var unlockFailed by remember(screen.relativePath) { mutableStateOf(false) }
    var unlockBusy by remember(screen.relativePath) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var showBackupRestore by remember { mutableStateOf(false) }
    var showPluginRun by remember { mutableStateOf(false) }
    var tagPickerTags by remember { mutableStateOf<List<Pair<String, Int>>?>(null) }
    var pluginEntries by remember { mutableStateOf<List<PluginEntry>>(emptyList()) }
    var pluginChoicePending by remember { mutableStateOf<Pair<PluginEntry, List<PluginChoice>>?>(null) }
    var imageRename by remember(screen.relativePath) { mutableStateOf<ImageRenameRequest?>(null) }
    var bigImage by remember(screen.relativePath) { mutableStateOf<File?>(null) }
    var showImageManager by remember(screen.relativePath) { mutableStateOf(false) }
    var pluginDisplay by remember { mutableStateOf<PluginOutcome.Display?>(null) }
    var pluginNewNote by remember(screen.relativePath) { mutableStateOf<TextFieldValue?>(null) }
    var editorMessage by remember(screen.relativePath) { mutableStateOf<String?>(null) }
    var pendingLeaveAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // Id d'un lien maintenu dans l'aperçu : attend le choix onglet courant / nouvel onglet.
    var pendingLinkChoice by remember { mutableStateOf<String?>(null) }
    val undoStackHolder = remember(screen.relativePath) { mutableStateOf<EditorUndoStack?>(null) }
    val previewListState = remember(screen.relativePath) { LazyListState() }

    // Détection de modification externe (PLAN.md section 5, gap comblé ici) — voir
    // `ExternalChangeDetector` pour la logique de décision pure. `baselineMtime` : mtime du
    // fichier tel que vu au dernier chargement/écriture réussi PAR CETTE session d'édition
    // (porte `EditorState.Loaded.baselineMtime` d'Android). `ignoredExternalMtime` : mtime
    // d'un conflit déjà écarté explicitement par l'utilisateur (bouton "Annuler"), pour ne pas
    // renotifier en boucle tant que le disque ne change pas à nouveau.
    var baselineMtime by remember(screen.relativePath) { mutableStateOf(0L) }
    var ignoredExternalMtime by remember(screen.relativePath) { mutableStateOf<Long?>(null) }
    var conflictSource by remember(screen.relativePath) { mutableStateOf<ExternalConflictSource?>(null) }
    var externalReloadedNotice by remember(screen.relativePath) { mutableStateOf(false) }
    var pendingSaveCompletion by remember(screen.relativePath) { mutableStateOf<(() -> Unit)?>(null) }

    /** Texte à afficher pour le contenu disque [raw] : déchiffré si la note est chiffrée et
     *  qu'un mot de passe de session fonctionne ; `null` si un mot de passe est requis
     *  ([pendingUnlock] est alors posé). */
    fun decodeDisk(raw: String): String? {
        val block = NoteCrypto.findEncryptedBlock(raw)
        val envelope = block?.envelope
        if (block == null || envelope == null) {
            isEncrypted = false
            return raw
        }
        val plaintext = cryptoPassword?.let { NoteCrypto.decrypt(envelope, it) }
        if (plaintext != null) {
            isEncrypted = true
            return NoteCrypto.buildDecryptedText(raw, block, plaintext)
        }
        cryptoPassword = null
        pendingUnlock = raw to block
        return null
    }

    fun showDecoded(text: String) {
        textFieldValue = TextFieldValue(text)
        undoStackHolder.value = EditorUndoStack(text)
        dirty = false
        baselineMtime = if (file.exists()) file.lastModified() else 0L
        ignoredExternalMtime = null
    }

    /** `false` si un mot de passe est requis (voir [decodeDisk]). */
    fun loadFromDisk(): Boolean {
        val text = decodeDisk(if (file.exists()) FileRepositoryAccess.readNote(file) else "") ?: return false
        showDecoded(text)
        return true
    }

    LaunchedEffect(screen.relativePath) {
        val text = if (file.exists()) FileRepositoryAccess.readNote(file) else ""
        val shown = decodeDisk(text)
        baselineMtime = if (file.exists()) file.lastModified() else 0L
        ignoredExternalMtime = null
        if (shown == null) return@LaunchedEffect
        showDecoded(shown)
        loaded = true
        val initialQuery = screen.initialSearchQuery
        if (initialQuery.isNullOrEmpty() && screen.initialLine > 0) {
            var offset = 0
            repeat(screen.initialLine) {
                val nl = shown.indexOf('\n', offset)
                if (nl >= 0) offset = nl + 1
            }
            textFieldValue = TextFieldValue(shown, TextRange(offset))
        }
        if (!initialQuery.isNullOrEmpty()) {
            showSearch = true
            searchQuery = initialQuery
            val matches = EditorSearch.findMatches(shown, initialQuery)
            if (matches.isNotEmpty()) {
                val start = matches[0]
                textFieldValue = TextFieldValue(shown, TextRange(start, start + initialQuery.length))
            }
        }
    }

    // Mémorise note + ligne du curseur (rouvertes au prochain lancement), avec un léger délai
    // pour ne pas écrire à chaque déplacement.
    val cursorLine = remember(textFieldValue.text, textFieldValue.selection.end) {
        val t = textFieldValue.text
        val end = textFieldValue.selection.end.coerceIn(0, t.length)
        var n = 0
        for (i in 0 until end) if (t[i] == '\n') n++
        n
    }
    LaunchedEffect(screen.relativePath, loaded, cursorLine) {
        if (!loaded) return@LaunchedEffect
        delay(400)
        state.ensureTab(repo.id, screen.relativePath)
        state.setLastOpened(repo.id, screen.relativePath, cursorLine)
    }

    // Vérification périodique légère (équivalent desktop d'`ON_RESUME` Android — pas
    // d'événement de reprise de fenêtre direct et fiable en Compose Desktop 1.7.1, voir
    // PLAN.md section 5) : re-vérifie le mtime disque toutes les 3s tant que cette note est
    // ouverte. Sans modification locale, rechargement silencieux (rien à perdre) ; avec des
    // modifications locales en cours, ouvre le même dialogue à 3 choix que la sauvegarde
    // manuelle. Coût négligeable (un seul `File.lastModified()`, pas de lecture de contenu)
    // à l'échelle documentée du projet.
    LaunchedEffect(screen.relativePath) {
        while (true) {
            delay(3000)
            if (!loaded || conflictSource != null) continue
            val diskMtime = if (file.exists()) file.lastModified() else 0L
            when (ExternalChangeDetector.evaluate(diskMtime, baselineMtime, ignoredExternalMtime, dirty)) {
                ExternalChangeDetector.Action.SILENT_RELOAD -> {
                    val keep = textFieldValue.selection
                    if (loadFromDisk()) {
                        baselineMtime = diskMtime
                        val len = textFieldValue.text.length
                        textFieldValue = textFieldValue.copy(
                            selection = TextRange(keep.start.coerceIn(0, len), keep.end.coerceIn(0, len)),
                        )
                        externalReloadedNotice = true
                    } else loaded = false
                }
                ExternalChangeDetector.Action.CONFLICT -> conflictSource = ExternalConflictSource.BACKGROUND
                ExternalChangeDetector.Action.NONE -> {}
            }
        }
    }

    fun applyNewText(newText: String, cursor: Int) {
        textFieldValue = TextFieldValue(newText, TextRange(cursor))
        dirty = true
        undoStackHolder.value?.push(newText)
    }

    // Le champ replie sa sélection quand il perd le focus (menu "⋮", dialogue Greffons) : on
    // la retient pour la rétablir, sinon un greffon n'a plus de sélection à traiter.
    var editorFocused by remember { mutableStateOf(false) }
    var collapsedFrom by remember { mutableStateOf<TextRange?>(null) }

    fun updateContent(newValue: TextFieldValue) {
        val changed = newValue.text != textFieldValue.text
        val old = textFieldValue.selection
        val isFocusLossCollapse = !changed && !old.collapsed && newValue.selection.collapsed &&
            newValue.selection.start in old.min..old.max
        if (isFocusLossCollapse && !editorFocused) return
        collapsedFrom = if (isFocusLossCollapse) old else null
        // Continuation automatique du marqueur de liste à l'Entrée (`EditorFormatting
        // .continueListOnNewline`, porté round 1, jamais câblé avant round 4 — gap d'audit
        // comblé ici) : ne se déclenche que sur une frappe Entrée ISOLÉE (un seul "\n" ajouté
        // au texte précédent, rien d'autre changé), jamais sur un collage multi-lignes — même
        // précaution qu'Android (`TextWatcher.onTextChanged`, `before == 0 && count == 1`).
        if (changed) {
            val cursor = newValue.selection.end
            val isIsolatedEnter = newValue.text.length == textFieldValue.text.length + 1 &&
                cursor > 0 && newValue.text.getOrNull(cursor - 1) == '\n' &&
                newValue.text.removeRange(cursor - 1, cursor) == textFieldValue.text
            if (isIsolatedEnter) {
                val continuation = EditorFormatting.continueListOnNewline(newValue.text, cursor)
                if (continuation != null) {
                    val (continuedText, continuedCursor) = continuation
                    textFieldValue = TextFieldValue(continuedText, TextRange(continuedCursor))
                    dirty = true
                    undoStackHolder.value?.push(continuedText)
                    return
                }
            }
        }
        textFieldValue = newValue
        if (changed) {
            dirty = true
            undoStackHolder.value?.push(newValue.text)
        }
    }

    /** Applique une transformation pure de `EditorFormatting` (encadrement/préfixe/titre/
     *  indentation) à la sélection courante — point d'entrée unique du menu "Mise en forme"
     *  ci-dessous, gap d'audit round 4 comblé (`EditorFormatting` était porté/testé mais
     *  jamais appelé depuis l'UI). */
    fun applyFormatting(transform: (String, Int, Int) -> Triple<String, Int, Int>) {
        val sel = textFieldValue.selection
        val (newText, newStart, newEnd) = transform(textFieldValue.text, sel.min, sel.max)
        textFieldValue = TextFieldValue(newText, TextRange(newStart, newEnd))
        dirty = true
        undoStackHolder.value?.push(newText)
    }

    /** "Aller à l'ID Zettelkasten" (menu "Mise en forme") — gap d'audit round 4 comblé :
     *  `ZettelkastenLinks.findBodyIdOccurrence` était déjà porté/testé (Android round 26) mais
     *  jamais appelé côté desktop. Localise la première occurrence de l'ID propre de la note
     *  dans le CORPS (pas les liens `[[cible|id]]` existants) et y positionne la sélection. */
    fun goToOwnId() {
        val idRegex = runCatching { Regex(config.idPattern.trim()) }.getOrNull()
        val range = idRegex?.let { ZettelkastenLinks.findBodyIdOccurrence(textFieldValue.text, it) }
        if (range != null) {
            textFieldValue = textFieldValue.copy(selection = TextRange(range.first, range.last + 1))
        } else {
            editorMessage = tr("editor.goToIdNotFound")
        }
    }

    /** "Évaluer" (menu "Mise en forme") — dispatch par forme de sélection (`MathExprEval`,
     *  porté/testé, jamais câblé avant ce round : gap d'audit round 4 comblé). Remplace la
     *  sélection par `MathExprEval.formatResult` en cas de succès ; en cas d'échec, affiche le
     *  message d'erreur sous la barre d'appli (pas de Snackbar dans ce projet) sans toucher au
     *  texte. */
    fun evaluateSelection() {
        val sel = textFieldValue.selection
        if (sel.collapsed) return
        val expression = textFieldValue.text.substring(sel.min, sel.max)
        when (val result = MathExprEval.evaluate(expression)) {
            is SExprEval.Result.Success -> {
                val replacement = MathExprEval.formatResult(expression, result)
                val newText = textFieldValue.text.replaceRange(sel.min, sel.max, replacement)
                applyNewText(newText, sel.min + replacement.length)
            }
            is SExprEval.Result.Failure -> editorMessage = tr("editor.evalError", result.message)
        }
    }

    fun performSave() {
        val password = cryptoPassword
        val diskText = if (isEncrypted && password != null) NoteCrypto.encryptNoteText(textFieldValue.text, password) else textFieldValue.text
        FileRepositoryAccess.writeNote(file, diskText)
        dirty = false
        baselineMtime = if (file.exists()) file.lastModified() else 0L
        ignoredExternalMtime = null
        state.indexer.indexNote(repo, file, config.idPattern)
    }

    fun reloadFromDisk() {
        if (!loadFromDisk()) loaded = false
    }

    fun unlock(password: String) {
        val (raw, block) = pendingUnlock ?: return
        val envelope = block.envelope ?: return
        unlockBusy = true
        scope.launch {
            val plaintext = withContext(Dispatchers.Default) { NoteCrypto.decrypt(envelope, password) }
            unlockBusy = false
            if (plaintext == null) {
                unlockFailed = true
                return@launch
            }
            cryptoPassword = password
            isEncrypted = true
            unlockFailed = false
            pendingUnlock = null
            showDecoded(NoteCrypto.buildDecryptedText(raw, block, plaintext))
            loaded = true
        }
    }

    /** Annuler la demande de mot de passe : contenu brut (bloc chiffré intact), sans mot de passe. */
    fun viewEncryptedWithoutPassword() {
        val (raw, _) = pendingUnlock ?: return
        pendingUnlock = null
        isEncrypted = true
        showDecoded(raw)
        loaded = true
    }

    /**
     * [onSaved] n'est appelé qu'une fois l'écriture réellement effectuée (ou immédiatement
     * s'il n'y avait rien à enregistrer) — jamais si un conflit externe interrompt la
     * sauvegarde (voir [ExternalChangeDetector]). Avant d'écrire, compare le mtime disque
     * réel à [baselineMtime] : s'ils divergent, un autre processus a modifié le fichier
     * depuis le dernier chargement/écriture connu de CETTE session — écraser sans prévenir
     * perdrait ce changement. Dans ce cas, [conflictSource] est levé et [pendingSaveCompletion]
     * mémorise [onSaved] pour être rappelé seulement si l'utilisateur choisit "Écraser" dans
     * le dialogue (voir plus bas) — "Recharger"/"Annuler" laissent l'utilisateur sur l'éditeur
     * sans exécuter [onSaved].
     */
    fun save(onSaved: () -> Unit = {}) {
        if (!dirty) {
            onSaved()
            return
        }
        val diskMtime = if (file.exists()) file.lastModified() else 0L
        val action = ExternalChangeDetector.evaluate(diskMtime, baselineMtime, ignoredExternalMtime, dirty = true)
        if (action == ExternalChangeDetector.Action.CONFLICT) {
            conflictSource = ExternalConflictSource.SAVE
            pendingSaveCompletion = onSaved
            return
        }
        performSave()
        onSaved()
    }

    fun renameCurrent(newName: String) {
        save {
            val oldPath = screen.relativePath
            val renamed = FileRepositoryAccess.renameNote(file, newName, config.noteExtensions)
            if (renamed != null) {
                state.onNoteRenamed(repo, oldPath, renamed)
                state.replaceCurrentTab(repo.id, FileRepositoryAccess.relativePath(root, renamed))
            } else {
                editorMessage = tr("editor.renameFailed")
            }
        }
    }

    // Garde-fou "enregistrer avant de quitter" au niveau FENÊTRE (fermeture système, voir
    // Main.kt) — complète le garde-fou local `requestLeave` (navigation interne à l'appli,
    // ci-dessous), gap noté Phase 2 comblé ici. `saveCurrentEditor` est retiré à la
    // fermeture de cet écran (changement de note ou sortie de l'éditeur) : jamais de
    // référence vers un `save()` d'une composition déjà partie.
    //
    // Limite connue et documentée (PLAN.md section 5) : `Main.kt` appelle `exitApplication()`
    // juste après avoir invoqué `saveCurrentEditor`, qu'un conflit externe ait été détecté ou
    // non — si un conflit surgit exactement à la fermeture de la fenêtre, l'écriture est
    // annulée (le fichier externe n'est jamais écrasé silencieusement, ce qui reste le risque
    // de perte de données le plus grave que ce round comble) mais les modifications locales en
    // cours sont perdues faute de pouvoir attendre une résolution interactive avant que le
    // process ne quitte. Cas rare (double coïncidence : fermeture ET modification externe au
    // même instant) non résolu plus avant — le flux normal (bouton Enregistrer, sortie interne
    // via `requestLeave`) reste, lui, entièrement protégé.
    LaunchedEffect(dirty) {
        state.hasUnsavedChanges = dirty
        state.saveCurrentEditor = if (dirty) { { save() } } else null
    }
    // Enregistrement automatique : jamais si le fichier a changé sur le disque (conflit à arbitrer à la main).
    LaunchedEffect(config.autoSave, config.autoSaveMinutes, screen.relativePath) {
        if (!config.autoSave) return@LaunchedEffect
        while (true) {
            delay(config.autoSaveMinutes.coerceIn(1, 60) * 60_000L)
            if (!dirty || !loaded || conflictSource != null || pendingUnlock != null) continue
            val diskMtime = if (file.exists()) file.lastModified() else 0L
            val action = ExternalChangeDetector.evaluate(diskMtime, baselineMtime, ignoredExternalMtime, dirty = true)
            if (action != ExternalChangeDetector.Action.CONFLICT) save()
        }
    }
    DisposableEffect(screen.relativePath) {
        onDispose {
            state.hasUnsavedChanges = false
            state.saveCurrentEditor = null
        }
    }

    fun requestLeave(action: () -> Unit) {
        if (dirty) pendingLeaveAction = action else action()
    }
    // Barre d'onglets / Ctrl+Tab / Ctrl+W (hors de ce composable) passent par le même garde-fou.
    DisposableEffect(screen.relativePath, dirty) {
        state.requestLeaveHook = { action -> requestLeave(action) }
        onDispose { state.requestLeaveHook = null }
    }

    fun insertAtCursor(insertion: String) {
        val sel = textFieldValue.selection
        val newText = textFieldValue.text.replaceRange(sel.min, sel.max, insertion)
        applyNewText(newText, sel.min + insertion.length)
    }

    fun undo() {
        val stack = undoStackHolder.value ?: return
        val previous = stack.undo() ?: return
        val cursor = textFieldValue.selection.start.coerceAtMost(previous.length)
        textFieldValue = TextFieldValue(previous, TextRange(cursor))
        dirty = true
    }

    fun redo() {
        val stack = undoStackHolder.value ?: return
        val next = stack.redo() ?: return
        val cursor = textFieldValue.selection.start.coerceAtMost(next.length)
        textFieldValue = TextFieldValue(next, TextRange(cursor))
        dirty = true
    }

    /** Menu contextuel (clic droit) sur la sélection du champ de texte — retour utilisateur
     *  explicite : ces actions de mise en forme n'ont pas leur place dans le menu "⋮" (qui
     *  concerne la NOTE entière : historique, recherche, liens), elles concernent la
     *  SÉLECTION courante, exactement comme le menu contextuel natif (`ActionMode`) d'Android
     *  sur une sélection de texte. `ContextMenuDataProvider` (Compose Desktop) ajoute ces
     *  entrées à la volée AU-DESSUS du menu Couper/Copier/Coller natif du `BasicTextField`
     *  (jamais un remplacement) — même principe qu'Android, qui ajoute ses items à l'
     *  `ActionMode` système plutôt que de le remplacer. Recalculé à CHAQUE ouverture du menu
     *  (pas de `remember` : le lambda `items` n'est invoqué qu'au clic droit, donc lit déjà
     *  l'état le plus frais sans coût de recomposition). Même ordre qu'Android : suivre le
     *  lien (conditionnel) -> titres 1-3 -> gras/italique/souligné/barré -> commentaire ->
     *  liste/case à cocher -> indenter/désindenter -> date -> évaluer (conditionnel, sélection
     *  non vide) ; "Aller à l'ID"/annuler/rétablir/rechercher/insérer ID ou lien/sauvegardes
     *  restent dans le menu "⋮" (Android les place lui aussi dans son propre menu "Plus
     *  d'actions", jamais dans le menu contextuel de sélection).
     */
    val indexScope = rememberCoroutineScope()

    /** Résout un ID après indexation (à la demande) du dépôt. */
    fun withNoteById(zkId: String, action: (Note) -> Unit) {
        indexScope.launch {
            state.ensureIndexedAsync(repo)
            state.indexer.findByZkId(repo.id, zkId)?.let(action)
        }
    }

    val noteFolder = screen.relativePath.substringBeforeLast('/', "")
    val noteStem = FileRepositoryAccess.baseName(file.name)
    fun noteId(): String? = runCatching { ZettelkastenLinks.extractId(file.name, textFieldValue.text, Regex(config.idPattern.trim())) }.getOrNull()

    /** [maxKb] ou [maxSide] > 0 : réduire l'image avant de l'importer. */
    fun insertImage(source: File, maxKb: Int = 0, maxSide: Int = 0) {
        val resize = maxKb > 0 || maxSide > 0
        indexScope.launch {
            var ext = source.extension.lowercase().let { if (it == "jpeg") "jpg" else it }
            val bytes = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = source.readBytes()
                    if (!resize) raw else ImageFiles.shrink(raw, ext == "png", maxKb * 1024, maxSide)
                }.getOrNull()
            }
            if (resize && ext != "png") ext = "jpg"
            val path = bytes?.let {
                val idBase = if (state.config.imageNaming == "id") noteId() ?: noteStem else null
                runCatching {
                    ImageFiles.import(root, noteFolder, state.config.imageLocation == "media", it, source.nameWithoutExtension, ext, idBase)
                }.getOrNull()
            }
            if (path == null) {
                editorMessage = tr("image.insertFailed")
            } else {
                insertAtCursor(Attachments.syntax(path, state.config.markupPreference == "markdown"))
            }
        }
    }

    fun pickImage() {
        val source = chooseImageFile() ?: return
        val maxKb = state.config.imageMaxKb
        when {
            !Attachments.isImageName(source.name) -> editorMessage = tr("image.insertFailed")
            maxKb > 0 && source.length() > maxKb * 1024L -> bigImage = source
            else -> insertImage(source)
        }
    }

    /** Images (chemins relatifs au dépôt) citées dans la note et présentes sur le disque. */
    fun existingImages(): List<String> = Attachments.imageRefs(textFieldValue.text)
        .mapNotNull { Attachments.resolve(noteFolder, it.second) }.distinct().filter { File(root, it).isFile }

    fun imagePathAt(min: Int, max: Int): String? = Attachments.imageRefs(textFieldValue.text)
        .firstOrNull { (range, _) -> min <= range.last + 1 && max >= range.first }?.second

    fun editorContextMenuItems(): List<ContextMenuItem> {
        val markdown = state.config.markupPreference == "markdown"
        val text = textFieldValue.text
        val sel = textFieldValue.selection
        val items = mutableListOf<ContextMenuItem>()
        imagePathAt(sel.min, sel.max)?.let { shown ->
            items += ContextMenuItem(tr("editor.renameImage")) {
                val path = Attachments.resolve(noteFolder, shown)
                if (path != null && File(root, path).isFile) imageRename = ImageRenameRequest(listOf(path))
                else editorMessage = tr("image.missing")
            }
        }
        items += ContextMenuItem(tr("editor.insertImage")) { pickImage() }
        ZettelkastenLinks.linkAt(text, sel.min, sel.max)?.let { link ->
            items += ContextMenuItem(tr("editor.formatFollowLink")) {
                withNoteById(link.zkId) { note ->
                    requestLeave { state.replaceCurrentTab(repo.id, note.path) }
                }
            }
        }
        ZettelkastenLinks.linkAt(text, sel.min, sel.max)?.takeIf { state.config.tabsEnabled }?.let { link ->
            items += ContextMenuItem(tr("editor.formatFollowLinkTab")) {
                withNoteById(link.zkId) { note ->
                    requestLeave { state.openNoteInTab(repo.id, note.path) }
                }
            }
        }
        items += ContextMenuItem(tr("editor.formatHeading1")) { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 1, markdown) } }
        items += ContextMenuItem(tr("editor.formatHeading2")) { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 2, markdown) } }
        items += ContextMenuItem(tr("editor.formatHeading3")) { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 3, markdown) } }
        items += ContextMenuItem(tr("editor.formatBold")) { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.bold()) } }
        items += ContextMenuItem(tr("editor.formatItalic")) { applyFormatting { t, s, e -> EditorFormatting.toggleItalic(t, s, e, markdown) } }
        items += ContextMenuItem(tr("editor.formatUnderline")) { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.underline()) } }
        items += ContextMenuItem(tr("editor.formatStrikethrough")) { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.strike(markdown)) } }
        items += ContextMenuItem(tr("editor.formatComment")) { applyFormatting { t, s, e -> EditorFormatting.toggleComment(t, s, e, markdown) } }
        items += ContextMenuItem(tr("editor.formatList")) { applyFormatting { t, s, e -> EditorFormatting.toggleLinePrefix(t, s, e, "- ") } }
        items += ContextMenuItem(tr("editor.formatChecklist")) { applyFormatting { t, s, e -> EditorFormatting.toggleLinePrefix(t, s, e, "- [ ] ") } }
        items += ContextMenuItem(tr("editor.formatIndent")) { applyFormatting { t, s, e -> EditorFormatting.indentListLines(t, s, e) } }
        items += ContextMenuItem(tr("editor.formatDedent")) { applyFormatting { t, s, e -> EditorFormatting.dedentListLines(t, s, e) } }
        items += ContextMenuItem(tr("editor.formatDate")) { insertAtCursor(LocalDate.now().toString()) }
        if (!sel.collapsed) {
            items += ContextMenuItem(tr("editor.formatEval")) { evaluateSelection() }
        }
        return items
    }

    /** "Créer une sauvegarde"/"Restaurer une sauvegarde" (menu historique) — gap d'audit
     *  round 4 comblé : `FileRepositoryAccess.createBackup`/`.listBackupsFor` étaient déjà
     *  portés/corrects (round 1) mais jamais appelés depuis `EditorScreen`. Une sauvegarde
     *  fige le contenu ACTUELLEMENT SUR DISQUE (pas les modifications en cours non
     *  enregistrées) — cohérent avec Android (`createBackup` copie le fichier existant, pas
     *  l'état mémoire du ViewModel). */
    fun createBackup() {
        if (!file.exists()) return
        val backup = FileRepositoryAccess.createBackup(root, file)
        editorMessage = tr("editor.backupCreated", backup.name)
    }

    /** Charge le contenu d'une sauvegarde COMME UNE FRAPPE NORMALE (`applyNewText` : marque
     *  `dirty`, alimente la pile annuler/rétablir) plutôt que d'écraser directement le
     *  fichier — l'utilisateur garde la main via "Enregistrer" (et les garde-fous existants :
     *  conflit externe, confirmation de sortie), même précaution qu'Android round 17. */
    fun restoreBackup(backup: File) {
        val raw = FileRepositoryAccess.readNote(backup)
        // Une sauvegarde d'une note chiffrée est chiffrée aussi : la déchiffrer avec le mot de passe de session.
        val block = if (cryptoPassword != null) NoteCrypto.findEncryptedBlock(raw) else null
        val plaintext = block?.envelope?.let { NoteCrypto.decrypt(it, cryptoPassword!!) }
        val text = if (block != null && plaintext != null) NoteCrypto.buildDecryptedText(raw, block, plaintext) else raw
        applyNewText(text, text.length)
        showBackupRestore = false
    }

    // Fusionne plugins/ du dépôt courant avec ceux du dépôt "source partagée" désigné dans
    // les réglages — dépôt courant prioritaire en cas de nom identique.
    fun collectPluginFiles(): List<File> {
        val local = FileRepositoryAccess.listPluginFiles(root)
        val globalId = config.globalPluginsRepositoryId
        if (globalId == null || globalId == repo.id) return local
        val globalRepo = state.repositoryById(globalId) ?: return local
        val remote = FileRepositoryAccess.listPluginFiles(File(globalRepo.rootPath))
        val localNames = local.map { it.name }.toSet()
        return (local + remote.filter { it.name !in localNames }).sortedBy { it.name.lowercase() }
    }

    fun loadPlugins() {
        pluginEntries = readPluginEntries(collectPluginFiles())
    }

    // Exécute le greffon sur le contenu actuel de la note : un texte de remplacement est
    // appliqué comme une frappe normale (applyNewText), même précaution que restaureBackup
    // ci-dessus ; un message ou un affichage ne touchent pas la note.
    fun runPlugin(plugin: PluginEntry, choice: String) {
        pluginChoicePending = null
        val source = runCatching { FileRepositoryAccess.readNote(plugin.file) }.getOrNull() ?: return
        val selection = textFieldValue.selection
        val cursor = selection.min
        var selected = textFieldValue.text.substring(selection.min, selection.max)
        if (selected.isEmpty() && PluginHost.usesClipboard(source)) {
            selected = runCatching {
                java.awt.Toolkit.getDefaultToolkit().systemClipboard.getData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String
            }.getOrNull().orEmpty()
        }
        when (val outcome = PluginHost.runAction(
            source, textFieldValue.text, cursor, selected, choice, Strings.currentLocale.language, FileRepositoryAccess.baseName(file.name),
        )) {
            null -> editorMessage = tr("editor.pluginFailed")
            is PluginOutcome.Message -> editorMessage = outcome.text
            is PluginOutcome.Timer -> {
                val now = System.currentTimeMillis()
                state.timerNow = now
                state.timerFlashUntil = 0
                state.pluginTimer = com.zettelium.app.plugin.RunningTimer(outcome.spec, now)
            }
            is PluginOutcome.Display -> pluginDisplay = outcome
            is PluginOutcome.NewNote -> {
                val dir = file.parentFile ?: root
                val name = FileRepositoryAccess.freeNoteName(dir, outcome.name, config.noteExtensions)
                pluginNewNote = TextFieldValue(name, TextRange(outcome.selectStart.coerceAtMost(name.length), name.length))
            }
            is PluginOutcome.RenameImages -> {
                val present = existingImages()
                if (present.isEmpty()) editorMessage = tr("image.missing")
                else imageRename = ImageRenameRequest(present, outcome.mode, bulk = true)
            }
            is PluginOutcome.Html ->
                if (!openPluginHtmlPage(outcome.title, outcome.html)) editorMessage = tr("editor.pluginBrowserFailed")
            is PluginOutcome.Replace -> {
                val (newText, newCursor) = stripPluginCursorMarker(outcome.text, cursor)
                applyNewText(newText, newCursor.coerceIn(0, newText.length))
            }
        }
    }

    /** Renomme les fichiers puis les liens : ici dans la note (enregistrée), ailleurs sur disque. */
    fun renameImages(renames: Map<String, String>) {
        val done = ImageFiles.renameFiles(root, renames)
        if (done.isNotEmpty()) {
            val newText = Attachments.rewrite(textFieldValue.text, noteFolder, done)
            if (newText != textFieldValue.text) {
                applyNewText(newText, textFieldValue.selection.start.coerceAtMost(newText.length))
                save()
            }
            scope.launch {
                withContext(Dispatchers.IO) {
                    LinkRepair.repairImageLinks(
                        repo, state.indexer, done, screen.relativePath, state.config.noteExtensions, state.config.allExtensions, state.config.idPattern,
                    )
                }
            }
        }
        editorMessage = tr("image.renamed", done.size)
    }

    // Sélection d'un greffon : s'il déclare des choix (Plugin.choices), les demande d'abord.
    fun selectPlugin(plugin: PluginEntry) {
        showPluginRun = false
        val source = runCatching { FileRepositoryAccess.readNote(plugin.file) }.getOrNull() ?: return
        val choices = PluginHost.readChoices(source, Strings.currentLocale.language)
        if (choices.isEmpty()) runPlugin(plugin, "") else pluginChoicePending = plugin to choices
    }

    // Correspondances recalculées à chaque frappe/changement de requête — pas de cache
    // séparé, `EditorSearch.findMatches` est un simple scan O(n), négligeable à la taille
    // d'une note zettelkasten (PLAN.md décision 5).
    val matches = remember(textFieldValue.text, searchQuery) { EditorSearch.findMatches(textFieldValue.text, searchQuery) }

    fun jumpToMatch(delta: Int) {
        if (matches.isEmpty()) return
        val current = matches.indexOf(textFieldValue.selection.min).let { if (it >= 0) it else 0 }
        val next = ((current + delta) % matches.size + matches.size) % matches.size
        val start = matches[next]
        textFieldValue = textFieldValue.copy(selection = TextRange(start, start + searchQuery.length))
    }

    val markdown = state.config.markupPreference == "markdown"
    val customKey = if (state.config.markupPreference == "custom") state.config.customSyntax else ""
    // Analyse complète (~400 ms pour 90 000 mots) : seulement pour l'aperçu, jamais à la frappe.
    val blocks = remember(if (previewMode) textFieldValue.text else null, markdown, customKey, previewMode) {
        if (!previewMode) emptyList() else runCatching { Txt2TagsParser.parse(textFieldValue.text, keepBlankLines = true, markdown = markdown) }.getOrDefault(emptyList())
    }
    val checklistIndices = remember(blocks) { Txt2TagsChecklist.assignIndices(blocks) }

    fun toggleChecklistItem(index: Int) {
        val newText = Txt2TagsChecklist.toggle(textFieldValue.text, index) ?: return
        applyNewText(newText, textFieldValue.selection.start.coerceAtMost(newText.length))
    }

    // Table des matières (gap Phase 6quater/PLAN.md comblé, `Txt2TagsToc` déjà porté/testé
    // depuis le round 1 sans jamais avoir de panneau UI) — `headingBlockIndices` fait
    // correspondre l'index d'une entrée de TOC à l'index de son bloc `Heading` dans `blocks`
    // (même ordre garanti par construction : même détection, même document), pour faire
    // défiler l'aperçu jusqu'au bon bloc, même mécanisme qu'Android (`EditorScreen.kt`).
    // Fixé à l'ouverture de la note : changer d'éditeur en cours de frappe ferait perdre le focus.
    val largeEditor = remember(screen.relativePath, loaded) { loaded && config.largeNoteEditor && textFieldValue.text.length > LARGE_NOTE_CHARS }
    // Gros texte : table des matières recalculée après une pause (et à l'ouverture du panneau), pas à chaque frappe.
    var tocText by remember(screen.relativePath) { mutableStateOf(textFieldValue.text) }
    LaunchedEffect(textFieldValue.text, largeEditor) {
        if (largeEditor) { delay(500); tocText = textFieldValue.text }
    }
    LaunchedEffect(showToc) { if (showToc) tocText = textFieldValue.text }
    val tocSource = if (largeEditor) tocText else textFieldValue.text
    val tocEntries = remember(tocSource, markdown, customKey) { runCatching { Txt2TagsToc.build(tocSource, markdown) }.getOrDefault(emptyList()) }
    // Les liens ne servent qu'aux titres affichés en aperçu.
    val linkIds = remember(if (previewMode) textFieldValue.text else "") { ZettelkastenLinks.findLinks(textFieldValue.text.takeIf { previewMode } ?: "").map { it.zkId }.toSet() }
    var linkTitles by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(linkIds, previewMode, config.previewLinkTitles, markdown, customKey) {
        if (!previewMode || !config.previewLinkTitles || linkIds.isEmpty()) {
            linkTitles = emptyMap()
            return@LaunchedEffect
        }
        state.ensureIndexedAsync(repo)
        // Titres de niveau 1 des notes liées, lus sur le disque.
        linkTitles = withContext(Dispatchers.IO) {
            linkIds.mapNotNull { zkId ->
                val note = state.indexer.findByZkId(repo.id, zkId) ?: return@mapNotNull null
                runCatching { levelOneTitle(FileRepositoryAccess.readNote(File(root, note.path)), markdown) }
                    .getOrNull()?.let { zkId to it }
            }.toMap()
        }
    }
    // Retour de l'aperçu à l'édition : le curseur va au texte affiché en haut de l'aperçu.
    var wasPreview by remember(screen.relativePath) { mutableStateOf(previewMode) }
    var alignCursorTop by remember(screen.relativePath) { mutableStateOf(false) }
    LaunchedEffect(previewMode) {
        if (wasPreview && !previewMode && loaded) {
            val text = textFieldValue.text
            val first = previewListState.firstVisibleItemIndex
            val parsed = withContext(Dispatchers.Default) {
                runCatching { Txt2TagsParser.parse(text, keepBlankLines = true, markdown = markdown) }.getOrDefault(emptyList())
            }
            val offset = sourceOffsetOfBlock(text, parsed, first)
            if (first > 0 && text == textFieldValue.text) {
                textFieldValue = textFieldValue.copy(selection = TextRange(offset))
                alignCursorTop = true
            }
        }
        wasPreview = previewMode
    }
    val headingBlockIndices = remember(blocks) { blocks.withIndex().filter { it.value is Heading }.map { it.index } }
    val coroutineScope = rememberCoroutineScope()

    // Épinglée : F11 et le bouton de la barre masquent ou réaffichent le panneau.
    fun toggleToc() {
        if (config.tocPinned) state.tocHidden = !state.tocHidden else showToc = true
    }

    fun navigateToToc(index: Int) {
        showToc = false
        val entry = tocEntries.getOrNull(index) ?: return
        if (previewMode) {
            val blockIndex = headingBlockIndices.getOrNull(index) ?: return
            coroutineScope.launch { previewListState.animateScrollToItem(blockIndex) }
        } else {
            val target = entry.charOffset.coerceIn(0, textFieldValue.text.length)
            textFieldValue = textFieldValue.copy(selection = TextRange(target))
            // Le titre choisi en haut de la vue (l'éditeur des gros fichiers fait défiler lui-même).
            if (!largeEditor) alignCursorTop = true
            editorFocusRequest++
        }
    }

    val shortcutHandler by rememberUpdatedState { action: ShortcutAction ->
        var handled = loaded
        if (loaded) when (action) {
            ShortcutAction.PLUGINS -> { loadPlugins(); showPluginRun = true }
            ShortcutAction.SEARCH -> {
                if (previewMode) state.updateConfig { it.copy(previewModeEnabled = false) }
                showSearch = true
                searchFocusRequest++
            }
            ShortcutAction.INSERT_ID ->
                if (previewMode) handled = false else insertAtCursor(ZettelkastenLinks.generateId(format = config.idGenerationFormat))
            ShortcutAction.INSERT_LINK -> if (previewMode) handled = false else showLinkPicker = true
            ShortcutAction.GO_TO_ID -> if (previewMode) handled = false else goToOwnId()
            ShortcutAction.PREVIEW -> state.updateConfig { it.copy(previewModeEnabled = !it.previewModeEnabled) }
            ShortcutAction.TOC -> toggleToc()
            ShortcutAction.BACKLINKS -> showBacklinks = true
            ShortcutAction.FAVORITE -> state.toggleFavorite(repo.id, screen.relativePath)
            ShortcutAction.RENAME -> showRenameDialog = true
            ShortcutAction.CREATE_BACKUP -> createBackup()
            ShortcutAction.RESTORE_BACKUP -> showBackupRestore = true
            ShortcutAction.SETTINGS -> requestLeave { state.openSettings(screen) }
            else -> handled = false
        }
        handled
    }
    DisposableEffect(Unit) {
        state.editorShortcuts = { shortcutHandler(it) }
        onDispose { state.editorShortcuts = null }
    }

    // Calculé seulement à l'ouverture du panneau des backlinks hissé ici (pas seulement calculé à l'ouverture du panneau) pour
    // afficher un badge sur l'icône de la barre d'appli, comme Android (`BadgedBox`).
    // Calculé seulement à l'ouverture du panneau (parcourt tout le dépôt) : le badge
    // apparaît ensuite. `null` = pas encore calculé.
    var backlinks by remember(screen.relativePath) { mutableStateOf<List<Note>?>(null) }
    LaunchedEffect(showBacklinks, screen.relativePath) {
        if (!showBacklinks) return@LaunchedEffect
        state.ensureIndexedAsync(repo)
        val idRegex = runCatching { Regex(config.idPattern.trim()) }.getOrDefault(ZettelkastenLinks.DEFAULT_ID_REGEX)
        val text = textFieldValue.text
        backlinks = withContext(Dispatchers.IO) {
            ZettelkastenLinks.extractId(file.name, text, idRegex)
                ?.let { LinkRepair.findBacklinks(repo, state.indexer, it, screen.relativePath) } ?: emptyList()
        }
    }

    // Palette de couleurs de l'éditeur (Phase 6) — sentinelle "material" = pas de palette
    // fixe, couleurs Material3 par défaut (suit `Main.kt`/`ZetteliumTheme` automatiquement,
    // clair ou sombre). Les 8 palettes NOMMÉES choisissent maintenant entre leur variante
    // sombre et leur variante `Alt` (claire) selon le même thème résolu ([resolveDarkTheme],
    // round 3 — gap PLAN.md section 5 comblé ici, auparavant câblées en dur sur la variante
    // sombre quel que soit le thème de l'application).
    val isDarkTheme = resolveDarkTheme(config.themeMode)
    val scheme = resolvePalette(config.editorColorScheme, config.customEditorSchemes)
    val fontFamily = resolveFontFamily(config.editorFont) ?: EDITOR_FONTS.first().family
    val backgroundColor = hexColor(if (isDarkTheme) scheme.background else scheme.backgroundAlt)
    val textColor = hexColor(if (isDarkTheme) scheme.text else scheme.textAlt)
    val headingColor = hexColor(if (isDarkTheme) scheme.heading else scheme.headingAlt)
    val commentColor = hexColor(if (isDarkTheme) scheme.comment else scheme.commentAlt)
    val markupColor = hexColor(if (isDarkTheme) scheme.markup else scheme.markupAlt)

    // Gros fichier : relayer tout le texte avec des dizaines de milliers de styles coûte ~100 ms par
    // frappe ; on ne colore que la zone visible (+ marge), recalculée au défilement.
    val largeNote = textFieldValue.text.length > LARGE_NOTE_CHARS
    var highlightWindow by remember(screen.relativePath) { mutableStateOf<IntRange?>(null) }
    val highlightOn = config.syntaxHighlighting
    val transformation: androidx.compose.ui.text.input.VisualTransformation = remember(headingColor, commentColor, markupColor, markdown, customKey, largeNote, highlightWindow, highlightOn) {
        if (highlightOn) SyntaxHighlightTransformation(headingColor, commentColor, markupColor, markdown, largeNote, highlightWindow)
        else TabsOnlyTransformation(commentColor)
    }
    // Voir doc de `maxHeadingSizeProportion` : sans ce plancher, une `lineHeight` calculée
    // seulement depuis `editorFontSize`/`editorLineSpacing` compresserait un titre de niveau 1
    // (le plus gros, `1.5em`) plus qu'un titre de niveau 3 — le bug de rendu rapporté
    // ("titres de niveau supérieur plus petits que les titres inférieurs").
    val headingSizeMultiplier = remember(textFieldValue.text, markdown, customKey, highlightOn, largeEditor) { if (highlightOn && !largeEditor) maxHeadingSizeProportion(textFieldValue.text, markdown) else 1f }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TipIconButton(tr("editor.back"), onClick = {
                requestLeave {
                    val folder = FileRepositoryAccess.folderPathOf(screen.relativePath)
                    state.screen = Screen.Browser(repo.id, folder)
                }
            }) { Icon(Icons.Filled.ArrowBack, contentDescription = tr("editor.back")) }
            Spacer(Modifier.width(8.dp))
            Text(
                file.name + if (dirty) " *" else "",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f),
            )
            // Icônes visibles directement dans la barre : TOC / backlinks / aperçu /
            // enregistrer + un seul menu "⋮" pour tout le reste — gap de fidélité comblé
            // (retour utilisateur explicite : desktop gardait "l'ancien menu", une rangée
            // d'icônes séparées pour chaque action, alors qu'Android a déjà consolidé sa
            // barre d'appli d'éditeur à cette structure précise, voir `EditorScreen.kt`
            // d'Android). Tout le reste (annuler/rétablir, rechercher, insérer ID/lien,
            // mise en forme, sauvegardes horodatées) vit désormais dans le menu "⋮".
            PluginTimerChip(state, onInsert = { if (!previewMode) insertAtCursor(it) })
            if (loaded) {
                TipIconButton(tr("editor.toc"), enabled = config.tocPinned || tocEntries.isNotEmpty(), onClick = { toggleToc() }) {
                    Icon(Icons.AutoMirrored.Filled.Toc, contentDescription = tr("editor.toc"))
                }
                TipIconButton(tr("editor.backlinks"), onClick = { showBacklinks = true }) {
                    val count = backlinks?.size ?: 0
                    if (count > 0) {
                        BadgedBox(badge = { Badge { Text(count.toString()) } }) {
                            Icon(Icons.Filled.AccountTree, contentDescription = tr("editor.backlinks"))
                        }
                    } else {
                        Icon(Icons.Filled.AccountTree, contentDescription = tr("editor.backlinks"))
                    }
                }
                TipIconButton(tr("editor.preview"), onClick = {
                    state.updateConfig { it.copy(previewModeEnabled = !it.previewModeEnabled) }
                }) {
                    Icon(
                        if (previewMode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = tr("editor.preview"),
                    )
                }
                if (isEncrypted) {
                    Icon(
                        Icons.Filled.Lock,
                        contentDescription = tr("editor.encryptedIndicator"),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
                TipIconButton(tr("editor.save"), onClick = { save() }) {
                    Icon(Icons.Filled.Save, contentDescription = tr("editor.save"))
                }
                Box {
                    TipIconButton(tr("editor.moreActions"), onClick = { overflowPage = null; showOverflowMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = tr("editor.moreActions"))
                    }
                    // Mise en forme (titres/gras/.../évaluer) retirée de ce menu (retour
                    // utilisateur explicite) : ces actions concernent la SÉLECTION courante
                    // dans le texte, pas la note entière — elles vivent désormais dans le menu
                    // contextuel du clic droit sur le champ de texte, voir
                    // [editorContextMenuItems] et son usage sur le `BasicTextField` plus bas,
                    // même principe qu'Android (menu contextuel natif `ActionMode` sur une
                    // sélection, distinct du menu "Plus d'actions" de la barre d'appli).
                    DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                        if (overflowPage == "zettelkasten") {
                            DropdownMenuItem(
                                text = { Text(tr("settings.zettelkastenSection"), style = MaterialTheme.typography.titleSmall) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                                onClick = { overflowPage = null },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(tr("editor.insertId")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.INSERT_ID) },
                                leadingIcon = { Icon(Icons.Filled._123, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    insertAtCursor(ZettelkastenLinks.generateId(format = config.idGenerationFormat))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.insertLink")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.INSERT_LINK) },
                                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showLinkPicker = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.goToId")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.GO_TO_ID) },
                                leadingIcon = { Icon(Icons.Filled.GpsFixed, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    goToOwnId()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.insertTag")) },
                                leadingIcon = { Icon(Icons.Filled.Numbers, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    scope.launch {
                                        state.ensureIndexedAsync(repo)
                                        tagPickerTags = state.indexer.tagCounts(listOf(repo))
                                    }
                                },
                            )
                        } else if (overflowPage == "maintenance") {
                            DropdownMenuItem(
                                text = { Text(tr("editor.maintenance"), style = MaterialTheme.typography.titleSmall) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                                onClick = { overflowPage = null },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(tr("editor.renameNote")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.RENAME) },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showRenameDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.noteInfo")) },
                                leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showInfoDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.deleteNote")) },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showDeleteDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.manageImages")) },
                                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showImageManager = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.createBackup")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.CREATE_BACKUP) },
                                leadingIcon = { Icon(Icons.Filled.History, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    createBackup()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.restoreBackup")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.RESTORE_BACKUP) },
                                leadingIcon = { Icon(Icons.Filled.Restore, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showBackupRestore = true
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
                                    showOverflowMenu = false
                                    state.toggleFavorite(repo.id, screen.relativePath)
                                },
                            )
                            // Chiffrement façon QOwnNotes : l'action proposée dépend de l'état courant.
                            if (!isEncrypted) {
                                DropdownMenuItem(
                                    text = { Text(tr("editor.encryptNote")) },
                                    leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showEncryptDialog = true
                                    },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text(tr("editor.decryptNote")) },
                                    leadingIcon = { Icon(Icons.Filled.LockOpen, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDecryptConfirm = true
                                    },
                                )
                            }
                        } else {
                            if (!previewMode) {
                                DropdownMenuItem(
                                    text = { Text(tr("editor.undo")) },
                                    leadingIcon = { Icon(Icons.Filled.Undo, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; undo() },
                                    enabled = undoStackHolder.value?.canUndo == true,
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("editor.redo")) },
                                    leadingIcon = { Icon(Icons.Filled.Redo, contentDescription = null) },
                                    onClick = { showOverflowMenu = false; redo() },
                                    enabled = undoStackHolder.value?.canRedo == true,
                                )
                            }
                            // Recherche aussi en aperçu : repasse alors en édition puis ouvre la barre.
                            DropdownMenuItem(
                                text = { Text(tr("editor.search")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.SEARCH) },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    if (previewMode) {
                                        state.updateConfig { it.copy(previewModeEnabled = false) }
                                        showSearch = true
                                    } else {
                                        showSearch = !showSearch
                                    }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("editor.graph")) },
                                leadingIcon = { Icon(Icons.Filled.Hub, contentDescription = null) },
                                onClick = { showOverflowMenu = false; showGraph = true },
                            )
                            if (!previewMode) {
                                SubMenuEntry(tr("settings.zettelkastenSection"), Icons.Filled.Numbers) { overflowPage = "zettelkasten" }
                                DropdownMenuItem(
                                    text = { Text(tr("editor.insertImage")) },
                                    leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        pickImage()
                                    },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(tr("editor.plugins")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.PLUGINS) },
                                leadingIcon = { Icon(Icons.Filled.Build, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    loadPlugins()
                                    showPluginRun = true
                                },
                            )
                            SubMenuEntry(tr("editor.maintenance"), Icons.Filled.Handyman) { overflowPage = "maintenance" }
                            // Réglages depuis n'importe quelle note ; "retour" y ramène ici (la note
                            // est rouverte depuis le disque, d'où la confirmation si modifiée).
                            DropdownMenuItem(
                                text = { Text(tr("editor.settings")) },
                                trailingIcon = { ShortcutHint(state, ShortcutAction.SETTINGS) },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    requestLeave { state.openSettings(screen) }
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(tr("help.title")) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    requestLeave { state.openHelp(screen) }
                                },
                            )
                        }
                    }
                }
            }
        }
        bigImage?.let { source ->
            ImageTooBigDialog(
                sizeKb = (source.length() / 1024).toInt(),
                maxKb = config.imageMaxKb,
                dimensions = remember(source) { runCatching { ImageFiles.dimensions(source.readBytes()) }.getOrNull() },
                canResize = source.extension.lowercase() != "gif",
                onResize = { kb, side -> bigImage = null; insertImage(source, kb, side) },
                onKeep = { bigImage = null; insertImage(source) },
                onDismiss = { bigImage = null },
            )
        }
        if (showImageManager) {
            ImageManagerDialog(
                root = root, extensions = config.noteExtensions, allExtensions = config.allExtensions,
                note = ImageManagerNote(screen.relativePath, noteFolder) { textFieldValue.text },
                onNoteImageDeleted = { path ->
                    val newText = Attachments.removeImageLines(textFieldValue.text, noteFolder, path)
                    if (newText != textFieldValue.text) applyNewText(newText, textFieldValue.selection.start.coerceAtMost(newText.length))
                },
                onChanged = {},
                onClose = { showImageManager = false },
            )
        }
        imageRename?.let { request ->
            ImageRenameDialog(
                request = request,
                plan = { paths, mode, name, indexed ->
                    val base = when (mode) { "note" -> noteStem; "id" -> noteId() ?: noteStem; else -> name }
                    Attachments.planRenames(paths, base, indexed) { ImageFiles.folderFiles(root, it) }
                },
                onConfirm = { imageRename = null; renameImages(it) },
                onDismiss = { imageRename = null },
            )
        }
        editorMessage?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
        }

        if (showSearch && !previewMode) {
            val searchFocus = remember { FocusRequester() }
            // (Ré)ouverture : texte précédent sélectionné, la frappe le remplace.
            var searchField by remember { mutableStateOf(TextFieldValue(searchQuery)) }
            LaunchedEffect(searchFocusRequest) {
                searchField = searchField.copy(selection = TextRange(0, searchField.text.length))
                searchFocus.requestFocus()
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                OutlinedTextField(
                    value = searchField,
                    onValueChange = { searchField = it; searchQuery = it.text },
                    label = { Text(tr("editor.searchPlaceholder")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).focusRequester(searchFocus).onPreviewKeyEvent {
                        // Échap : ferme la recherche et revient au texte.
                        (it.key == Key.Escape && it.type == KeyEventType.KeyDown).also { escape -> if (escape) showSearch = false }
                    },
                )
                Text(
                    if (matches.isEmpty()) tr("editor.searchNoResults") else tr(
                        "editor.searchCount",
                        (matches.indexOf(textFieldValue.selection.min).let { if (it >= 0) it else 0 }) + 1,
                        matches.size,
                    ),
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                TipIconButton(tr("editor.searchPrev"), onClick = { jumpToMatch(-1) }, enabled = matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = tr("editor.searchPrev"))
                }
                TipIconButton(tr("editor.searchNext"), onClick = { jumpToMatch(1) }, enabled = matches.isNotEmpty()) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = tr("editor.searchNext"))
                }
                TipIconButton(tr("editor.searchClose"), onClick = { showSearch = false }) {
                    Icon(Icons.Filled.Close, contentDescription = tr("editor.searchClose"))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (state.indexingCount > 0 || (showBacklinks && backlinks == null)) LinearProgressIndicator(Modifier.fillMaxWidth().padding(bottom = 4.dp))

        if (loaded) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (previewMode) {
                    // Le poids va sur une boîte : `PreviewContent` ne le transmettrait pas à la ligne.
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        PreviewContent(
                            blocks = blocks,
                            baseDir = file.parentFile ?: root,
                            onOpenZkLink = { zkId ->
                                withNoteById(zkId) { note ->
                                    requestLeave { state.replaceCurrentTab(repo.id, note.path) }
                                }
                            },
                            theme = scheme.let {
                                PreviewTheme(
                                    background = backgroundColor,
                                    text = textColor,
                                    heading = headingColor,
                                    link = markupColor,
                                    comment = commentColor,
                                    codeBackground = hexColor(if (isDarkTheme) it.selection else it.selectionAlt),
                                    tableBorder = commentColor,
                                )
                            },
                            checklistIndices = checklistIndices,
                            onToggleChecklistItem = { toggleChecklistItem(it) },
                            modifier = Modifier.fillMaxSize(),
                            style = PreviewStyle(
                                fontFamilyName = config.previewFont,
                                fontSizeSp = config.previewFontSize,
                                headingScale = config.previewHeadingScale,
                                lineSpacing = config.previewLineSpacing,
                                marginHorizontalDp = config.previewMarginHorizontal,
                                textIndentDp = config.previewTextIndent,
                                headingSpacingDp = config.previewHeadingSpacing,
                            ),
                            listState = previewListState,
                            onOpenTag = { tag -> requestLeave { state.screen = Screen.Search(repo.id, SearchMode.TAG, tag) } },
                            onLongPressZkLink = if (state.config.tabsEnabled) { zkId -> pendingLinkChoice = zkId } else null,
                            linkTitles = linkTitles,
                        )
                    }
                } else if (largeEditor) {
                    val selectionColor = hexColor(if (isDarkTheme) scheme.selection else scheme.selectionAlt)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(backgroundColor)) {
                        LargeTextEditor(
                            value = textFieldValue,
                            onValueChange = { updateContent(it) },
                            style = LargeEditorStyle(
                                textColor = textColor, backgroundColor = backgroundColor, headingColor = headingColor,
                                commentColor = commentColor, markupColor = markupColor, selectionColor = selectionColor,
                                fontName = config.editorFont, fontSize = config.editorFontSize,
                                lineSpacing = config.editorLineSpacing,
                                marginH = config.editorMarginHorizontal.toInt(), marginV = config.editorMarginVertical.toInt(),
                                highlight = highlightOn, markdown = markdown,
                            ),
                            modifier = Modifier.fillMaxSize(),
                            menuItems = { editorContextMenuItems() },
                            onShortcut = { state.runShortcut(it) },
                            onUndo = { undo() },
                            onRedo = { redo() },
                            onFocusChanged = { editorFocused = it },
                            focusKey = if (!showSearch && pendingUnlock == null) screen.relativePath to editorFocusRequest else null,
                            releaseFocus = showSearch,
                            hidden = showLinkPicker || showBacklinks || showToc || showOverflowMenu || showRenameDialog ||
                                showEncryptDialog || showDecryptConfirm || pendingUnlock != null || showBackupRestore ||
                                showPluginRun || tagPickerTags != null || pluginChoicePending != null || imageRename != null ||
                                bigImage != null || showImageManager || pluginDisplay != null || pluginNewNote != null ||
                                pendingLeaveAction != null || pendingLinkChoice != null || conflictSource != null ||
                                externalReloadedNotice,
                        )
                    }
                } else {
                    val editorScroll = rememberScrollState(0)
                    val noScrollResponder = remember(editorScroll) {
                        object : BringIntoViewResponder {
                            override fun calculateRectForParent(localRect: Rect): Rect =
                                Rect(0f, editorScroll.value.toFloat(), 1f, editorScroll.value + 1f)
                            override suspend fun bringChildIntoView(localRect: () -> Rect?) {}
                        }
                    }
                    var editorLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
                    var editorWidthPx by remember { mutableStateOf(0) }
                    val editorImages = rememberEditorImages(config.editorImagePreview && !previewMode && !largeEditor, textFieldValue.text, root, noteFolder, editorWidthPx)
                    var zoomedImage by remember { mutableStateOf<EditorImage?>(null) }
                    val density = LocalDensity.current
                    val shownTransformation = if (editorImages.isEmpty()) transformation else EditorImageTransformation(
                        transformation,
                        editorImages.map { it.line to editorImageLineHeight(it, density) },
                    )
                    // Curseur actif dès l'ouverture, sauf si la barre de recherche attend la frappe.
                    val editorFocus = remember { FocusRequester() }
                    LaunchedEffect(screen.relativePath, pendingUnlock, showSearch, editorFocusRequest) {
                        if (!showSearch && pendingUnlock == null) editorFocus.requestFocus()
                    }
                    LaunchedEffect(textFieldValue.selection, editorFocused) {
                        val sel = textFieldValue.selection
                        if (!editorFocused || sel.collapsed || sel.max > textFieldValue.text.length) return@LaunchedEffect
                        delay(150) // pas à chaque pas d'un glisser
                        PrimarySelection.current.write(textFieldValue.text.substring(sel.min, sel.max))
                    }
                    var viewportPx by remember { mutableStateOf(0) }
                    val padTopPx = with(LocalDensity.current) { config.editorMarginVertical.dp.roundToPx() }
                    // Garde le curseur visible (le BasicTextField ne fait pas défiler le conteneur parent) :
                    // sans cela, taper en bas de la note laissait le texte sous la zone visible.
                    LaunchedEffect(textFieldValue.selection, textFieldValue.text, editorLayout, viewportPx) {
                        val layout = editorLayout ?: return@LaunchedEffect
                        if (viewportPx == 0 || layout.layoutInput.text.length != textFieldValue.text.length) return@LaunchedEffect
                        val rect = layout.getCursorRect(textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length))
                        val top = rect.top.toInt() + padTopPx
                        val bottom = rect.bottom.toInt() + padTopPx
                        val current = editorScroll.value
                        if (bottom > current + viewportPx) editorScroll.scrollTo(bottom - viewportPx + padTopPx)
                        else if (top < current) editorScroll.scrollTo((top - padTopPx).coerceAtLeast(0))
                    }
                    // Retour de l'aperçu : la ligne du curseur en haut de la zone visible.
                    LaunchedEffect(alignCursorTop, editorLayout, viewportPx) {
                        val layout = editorLayout ?: return@LaunchedEffect
                        if (!alignCursorTop || viewportPx == 0 || layout.layoutInput.text.length != textFieldValue.text.length) return@LaunchedEffect
                        val rect = layout.getCursorRect(textFieldValue.selection.end.coerceIn(0, textFieldValue.text.length))
                        editorScroll.scrollTo(rect.top.toInt().coerceAtLeast(0))
                        alignCursorTop = false
                    }
                    LaunchedEffect(largeNote, viewportPx) {
                        if (!largeNote) { highlightWindow = null; return@LaunchedEffect }
                        snapshotFlow { editorScroll.value to editorLayout }.collect { (scroll, layout) ->
                            if (layout == null || viewportPx == 0 || layout.layoutInput.text.length != textFieldValue.text.length) return@collect
                            val top = layout.getOffsetForPosition(Offset(0f, (scroll - padTopPx).coerceAtLeast(0).toFloat()))
                            val bottom = layout.getOffsetForPosition(Offset(0f, (scroll - padTopPx + viewportPx).coerceAtLeast(0).toFloat()))
                            val w = highlightWindow
                            if (w != null && w.first <= top && w.last >= bottom) return@collect
                            highlightWindow = (top - HIGHLIGHT_MARGIN_CHARS).coerceAtLeast(0)..(bottom + HIGHLIGHT_MARGIN_CHARS)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(backgroundColor)
                            .onSizeChanged { viewportPx = it.height },
                    ) {
                      Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(editorScroll)
                            .padding(horizontal = config.editorMarginHorizontal.dp, vertical = config.editorMarginVertical.dp)
                            // Le BasicTextField demande lui-même à rendre visible son curseur, avec un rectangle
                            // périmé juste après un clic : le parent défilait alors vers le haut. On répond
                            // "déjà visible" ; le défilement est géré par l'effet ci-dessus.
                            .bringIntoViewResponder(noScrollResponder),
                      ) {
                        // Taille/interligne configurables (Réglages > Éditeur) — gap d'audit
                        // round 4 comblé : la taille était figée à `bodyLarge.fontSize`, aucun
                        // réglage de marge/interligne n'existait avant ce round (Android les a
                        // depuis le round 10/23 : `IntStepperRow`/`FloatStepperRow`).
                        ContextMenuDataProvider(items = { editorContextMenuItems() }) {
                            BasicTextField(
                                value = textFieldValue,
                                onValueChange = { updateContent(it) },
                                visualTransformation = shownTransformation,
                                textStyle = TextStyle(
                                    color = textColor,
                                    fontFamily = fontFamily,
                                    fontSize = config.editorFontSize.sp,
                                    lineHeight = (config.editorFontSize * maxOf(config.editorLineSpacing, headingSizeMultiplier)).sp,
                                ),
                                cursorBrush = SolidColor(textColor),
                                onTextLayout = { editorLayout = it },
                                modifier = Modifier.fillMaxWidth().focusRequester(editorFocus)
                                    .onSizeChanged { editorWidthPx = it.width }
                                    // Flèches haut/bas autour d'une image affichée : sinon bloquées par l'espace réservé.
                                    .onPreviewKeyEvent { event ->
                                        val up = event.key == androidx.compose.ui.input.key.Key.DirectionUp
                                        if (editorImages.isEmpty() || event.type != androidx.compose.ui.input.key.KeyEventType.KeyDown ||
                                            event.isShiftPressed || event.isCtrlPressed || event.isAltPressed ||
                                            !(up || event.key == androidx.compose.ui.input.key.Key.DirectionDown) ||
                                            !textFieldValue.selection.collapsed
                                        ) return@onPreviewKeyEvent false
                                        val target = Attachments.arrowNearImage(textFieldValue.text, editorImages.map { it.line }, textFieldValue.selection.start, up)
                                            ?: return@onPreviewKeyEvent false
                                        textFieldValue = textFieldValue.copy(selection = TextRange(target))
                                        true
                                    }
                                    // Clic milieu : colle la sélection primaire à l'endroit cliqué.
                                    .onPointerEvent(PointerEventType.Press, PointerEventPass.Initial) { event ->
                                        if (event.button != PointerButton.Tertiary) return@onPointerEvent
                                        val layout = editorLayout ?: return@onPointerEvent
                                        val pasted = PrimarySelection.current.read()?.replace("\r\n", "\n")
                                        if (pasted.isNullOrEmpty()) return@onPointerEvent
                                        val change = event.changes.first()
                                        change.consume()
                                        val text = textFieldValue.text
                                        val at = layout.getOffsetForPosition(change.position).coerceIn(0, text.length)
                                        editorFocus.requestFocus()
                                        applyNewText(text.substring(0, at) + pasted + text.substring(at), at + pasted.length)
                                    }
                                    .onFocusChanged { focus ->
                                    editorFocused = focus.isFocused
                                    val lost = collapsedFrom
                                    if (!focus.isFocused && lost != null && textFieldValue.selection.collapsed &&
                                        textFieldValue.selection.start in lost.min..lost.max && lost.max <= textFieldValue.text.length
                                    ) {
                                        textFieldValue = textFieldValue.copy(selection = lost)
                                    }
                                    collapsedFrom = null
                                },
                            )
                        }
                        EditorImagesOverlay(editorImages, editorLayout, textFieldValue.text.length) { zoomedImage = it }
                      }
                      ContentScrollbar(editorScroll)
                      zoomedImage?.let { image ->
                          val full = remember(image) { loadRepoImage(root, noteFolder, image.line.path) ?: image.bitmap }
                          ZoomableImageDialog(full, Attachments.decode(image.line.path).substringAfterLast('/')) { zoomedImage = null }
                      }
                    }
                }
                if (config.tocPinned && !state.tocHidden) {
                    PinnedTocPanel(
                        entries = tocEntries,
                        current = {
                            if (previewMode) headingBlockIndices.indexOfLast { it <= previewListState.firstVisibleItemIndex }
                            else tocEntries.indexOfLast { it.charOffset <= textFieldValue.selection.start }
                        },
                        onSelect = { navigateToToc(it) },
                        onUnpin = {
                            state.updateConfig { it.copy(tocPinned = false) }
                            editorFocusRequest++
                        },
                    )
                }
            }

        if (config.editorToolbar && !previewMode) {
            val markdown = config.markupPreference == "markdown"
            val actions: List<Triple<String, String, () -> Unit>> = listOf(
                Triple("H1", "editor.formatHeading1") { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 1, markdown) } },
                Triple("H2", "editor.formatHeading2") { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 2, markdown) } },
                Triple("H3", "editor.formatHeading3") { applyFormatting { t, s, e -> EditorFormatting.toggleHeading(t, s, e, 3, markdown) } },
                Triple("B", "editor.formatBold") { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.bold()) } },
                Triple("I", "editor.formatItalic") { applyFormatting { t, s, e -> EditorFormatting.toggleItalic(t, s, e, markdown) } },
                Triple("U", "editor.formatUnderline") { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.underline()) } },
                Triple("S", "editor.formatStrikethrough") { applyFormatting { t, s, e -> EditorFormatting.wrapInline(t, s, e, CustomSyntax.strike(markdown)) } },
                Triple("%", "editor.formatComment") { applyFormatting { t, s, e -> EditorFormatting.toggleComment(t, s, e, markdown) } },
                Triple("-", "editor.formatList") { applyFormatting { t, s, e -> EditorFormatting.toggleLinePrefix(t, s, e, "- ") } },
                Triple("[ ]", "editor.formatChecklist") { applyFormatting { t, s, e -> EditorFormatting.toggleLinePrefix(t, s, e, "- [ ] ") } },
                Triple(">", "editor.formatIndent") { applyFormatting { t, s, e -> EditorFormatting.indentListLines(t, s, e) } },
                Triple("<", "editor.formatDedent") { applyFormatting { t, s, e -> EditorFormatting.dedentListLines(t, s, e) } },
                Triple("@", "editor.formatDate") { insertAtCursor(LocalDate.now().toString()) },
            )
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .horizontalScroll(rememberScrollState()),
            ) {
                for ((label, tip, action) in actions) {
                    Tip(tr(tip)) {
                        TextButton(
                            onClick = action,
                            modifier = Modifier.focusProperties { canFocus = false },
                            colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        ) { Text(label, fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
        }
    }

    var linkPickerReady by remember { mutableStateOf(false) }
    LaunchedEffect(showLinkPicker) {
        linkPickerReady = false
        if (showLinkPicker) {
            state.ensureIndexedAsync(repo)
            linkPickerReady = true
        }
    }

    if (showLinkPicker && linkPickerReady) {
        LinkPickerDialog(
            entries = state.indexer.entries(repo.id).filter { it.zkId != null && it.path != screen.relativePath },
            onPick = { note ->
                showLinkPicker = false
                val target = ZettelkastenLinks.linkTarget(note.fileName, repo.includeExtensionInLinks)
                insertAtCursor(ZettelkastenLinks.formatLink(target, note.zkId!!))
            },
            onDismiss = { showLinkPicker = false },
        )
    }

    val shownBacklinks = backlinks
    if (showBacklinks && shownBacklinks != null) {
        BacklinksPanel(
            backlinks = shownBacklinks,
            onOpenNote = { note ->
                showBacklinks = false
                requestLeave { state.replaceCurrentTab(repo.id, note.path) }
            },
            onDismiss = { showBacklinks = false },
        )
    }

    if (showGraph) {
        GraphDialog(
            state = state,
            repo = repo,
            centerPath = screen.relativePath,
            onOpenNote = { path ->
                showGraph = false
                requestLeave { state.replaceCurrentTab(repo.id, path) }
            },
            onDismiss = { showGraph = false },
        )
    }

    if (showToc) {
        TocPanel(
            entries = tocEntries,
            onSelect = { navigateToToc(it) },
            onDismiss = { showToc = false },
            onPin = {
                showToc = false
                state.tocHidden = false
                state.updateConfig { it.copy(tocPinned = true) }
                editorFocusRequest++
            },
        )
    }

    if (showInfoDialog) {
        val bytes = file.length()
        val size = if (bytes < 1024) "$bytes o" else String.format("%.1f Ko (%d o)", bytes / 1024.0, bytes)
        val modified = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.MEDIUM)
            .format(java.util.Date(file.lastModified()))
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text(tr("editor.noteInfo")) },
            text = {
                Column {
                    Text(file.name, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Text(tr("editor.infoSize", size))
                    Text(tr("editor.infoModified", modified))
                }
            },
            confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text(tr("common.ok")) } },
        )
    }
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(tr("browser.deleteConfirmTitle")) },
            text = { Text(tr("browser.deleteConfirmMessage", file.name)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    val relPath = screen.relativePath
                    if (FileRepositoryAccess.deleteNote(file)) {
                        state.hasUnsavedChanges = false
                        state.saveCurrentEditor = null
                        state.onNoteDeleted(repo, relPath)
                        state.closeTab(EditorTab(repo.id, relPath))
                    } else {
                        editorMessage = tr("editor.deleteFailed")
                    }
                }) { Text(tr("common.delete")) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(tr("editor.cancel")) } },
        )
    }
    if (showRenameDialog) {
        RenameNoteDialog(
            currentName = file.name,
            onRename = { showRenameDialog = false; renameCurrent(it) },
            onDismiss = { showRenameDialog = false },
        )
    }
    if (pendingUnlock != null) {
        NotePasswordDialog(
            error = unlockFailed,
            busy = unlockBusy,
            onSubmit = { unlock(it) },
            onDismiss = { viewEncryptedWithoutPassword() },
        )
    }
    if (showEncryptDialog) {
        EncryptNoteDialog(
            onConfirm = { password ->
                showEncryptDialog = false
                cryptoPassword = password
                isEncrypted = true
                dirty = true
            },
            onDismiss = { showEncryptDialog = false },
        )
    }
    if (showDecryptConfirm) {
        DecryptNoteConfirmDialog(
            onConfirm = {
                showDecryptConfirm = false
                cryptoPassword = null
                isEncrypted = false
                dirty = true
            },
            onDismiss = { showDecryptConfirm = false },
        )
    }

    if (showBackupRestore) {
        val backups = remember(screen.relativePath) { FileRepositoryAccess.listBackupsFor(root, file) }
        BackupRestoreDialog(
            backups = backups,
            onRestore = { restoreBackup(it) },
            onDismiss = { showBackupRestore = false },
        )
    }

    if (showPluginRun) {
        // Installation dans le dépôt de greffons partagés s'il y en a un, sinon le dépôt courant.
        PluginsDialog(
            state = state,
            plugins = pluginEntries,
            installRoot = config.globalPluginsRepositoryId?.let { state.repositoryById(it) }?.let { File(it.rootPath) } ?: root,
            reload = { loadPlugins() },
            onSelect = { selectPlugin(it) },
            onDismiss = { showPluginRun = false },
        )
    }

    tagPickerTags?.let { tags ->
        TagPickerDialog(
            tags = tags,
            onPick = { name ->
                tagPickerTags = null
                val sel = textFieldValue.selection
                insertAtCursor(EditorFormatting.tagInsertion(textFieldValue.text, sel.min, sel.max, name))
            },
            onDismiss = { tagPickerTags = null },
        )
    }

    pluginChoicePending?.let { (plugin, choices) ->
        PluginChoiceDialog(
            title = plugin.displayName,
            choices = choices,
            onSelect = { runPlugin(plugin, it.id) },
            onDismiss = { pluginChoicePending = null },
        )
    }

    pluginNewNote?.let { initial ->
        NewNoteDialog(
            initial = initial,
            onCreate = { typed ->
                pluginNewNote = null
                val name = FileRepositoryAccess.ensureExtension(typed, config.noteExtensions)
                val target = File(file.parentFile ?: root, name)
                if (target.exists()) {
                    editorMessage = tr("browser.duplicateExists", name)
                } else {
                    requestLeave {
                        FileRepositoryAccess.writeNote(target, "")
                        state.indexer.indexNote(repo, target, config.idPattern)
                        state.openNoteInTab(repo.id, FileRepositoryAccess.relativePath(root, target))
                    }
                }
            },
            onDismiss = { pluginNewNote = null },
        )
    }

    pluginDisplay?.let { display ->
        PluginDisplayDialog(display = display, onDismiss = { pluginDisplay = null })
    }

    pendingLinkChoice?.let { zkId ->
        AlertDialog(
            onDismissRequest = { pendingLinkChoice = null },
            title = { Text(tr("editor.linkOpenTitle")) },
            text = {
                Column {
                    TextButton(onClick = {
                        pendingLinkChoice = null
                        withNoteById(zkId) { note -> requestLeave { state.replaceCurrentTab(repo.id, note.path) } }
                    }) { Text(tr("editor.linkOpenCurrent")) }
                    TextButton(onClick = {
                        pendingLinkChoice = null
                        withNoteById(zkId) { note -> requestLeave { state.openNoteInTab(repo.id, note.path) } }
                    }) { Text(tr("editor.linkOpenNewTab")) }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingLinkChoice = null }) { Text(tr("editor.cancel")) } },
        )
    }

    pendingLeaveAction?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingLeaveAction = null },
            title = { Text(tr("editor.unsavedTitle")) },
            text = { Text(tr("editor.unsavedMessage")) },
            confirmButton = {
                TextButton(onClick = {
                    pendingLeaveAction = null
                    // `save { action() }` : si un conflit externe surgit ici, `action()`
                    // (quitter l'éditeur) n'est exécuté qu'après résolution — voir `save()`.
                    save { action() }
                }) { Text(tr("editor.saveAndLeave")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingLeaveAction = null }) { Text(tr("editor.cancel")) }
                    TextButton(onClick = {
                        pendingLeaveAction = null
                        action()
                    }) { Text(tr("editor.discard")) }
                }
            },
        )
    }

    if (externalReloadedNotice) {
        AlertDialog(
            onDismissRequest = { externalReloadedNotice = false },
            title = { Text(tr("editor.externalChangeTitle")) },
            text = { Text(tr("editor.externalReloaded")) },
            confirmButton = { TextButton(onClick = { externalReloadedNotice = false }) { Text(tr("common.ok")) } },
        )
    }

    conflictSource?.let {
        val diskMtimeNow = if (file.exists()) file.lastModified() else 0L
        AlertDialog(
            onDismissRequest = {
                ignoredExternalMtime = diskMtimeNow
                pendingSaveCompletion = null
                conflictSource = null
            },
            title = { Text(tr("editor.externalChangeTitle")) },
            text = { Text(tr("editor.externalChangeMessage")) },
            confirmButton = {
                TextButton(onClick = {
                    performSave()
                    val completion = pendingSaveCompletion
                    pendingSaveCompletion = null
                    conflictSource = null
                    completion?.invoke()
                }) { Text(tr("editor.externalChangeOverwrite")) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        ignoredExternalMtime = diskMtimeNow
                        pendingSaveCompletion = null
                        conflictSource = null
                    }) { Text(tr("editor.cancel")) }
                    TextButton(onClick = {
                        reloadFromDisk()
                        pendingSaveCompletion = null
                        conflictSource = null
                    }) { Text(tr("editor.externalChangeReload")) }
                }
            },
        )
    }
}

/** Origine d'un conflit de modification externe détecté ([ExternalChangeDetector]) — pilote
 *  seulement si une complétion en attente doit être rappelée à "Écraser" (voir `save()`), pas
 *  le contenu du dialogue lui-même (identique dans les deux cas). */
private const val LARGE_NOTE_CHARS = 100_000
private const val HIGHLIGHT_MARGIN_CHARS = 15_000

private enum class ExternalConflictSource { SAVE, BACKGROUND }

/** `#RRGGBB` -> `Color` Compose, sans dépendre d'`android.graphics.Color`. */
private fun hexColor(hex: String): Color = runCatching {
    val cleaned = hex.removePrefix("#")
    val rgb = cleaned.toLong(16).toInt()
    Color((0xFF shl 24) or rgb)
}.getOrDefault(Color.Unspecified)

/** Sélecteur filtrable pour "insérer un lien" (Phase 5) — filtre par nom de fichier OU
 *  par ID Zettelkasten (cas d'usage : coller un ID copié depuis une autre fiche). */
@Composable
private fun LinkPickerDialog(entries: List<Note>, onPick: (Note) -> Unit, onDismiss: () -> Unit) {
    var filter by remember { mutableStateOf("") }
    val filtered = remember(entries, filter) {
        val q = filter.lowercase()
        if (q.isBlank()) entries else entries.filter { it.fileName.lowercase().contains(q) || (it.zkId?.contains(q) == true) }
    }
    val navigation = remember(filtered) { ListNavigation() }
    val listState = rememberLazyListState()
    KeepSelectionVisible(navigation, listState)
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fieldFocus.requestFocus() }
    Dialog(onDismissRequest = onDismiss) {
        Card(modifier = Modifier.widthIn(min = 320.dp, max = 480.dp).dialogListKeys(navigation, filtered.size, requestFocus = false) { onPick(filtered[it]) }) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(tr("editor.linkPickerTitle"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text(tr("editor.linkPickerFilter")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).focusRequester(fieldFocus),
                )
                if (filtered.isEmpty()) {
                    Text(tr("editor.linkPickerEmpty"), modifier = Modifier.padding(top = 12.dp))
                } else {
                    // `fill = false` : le bouton Annuler reste visible sous une longue liste.
                    ScrollList(Modifier.weight(1f, fill = false).fillMaxWidth().padding(top = 8.dp), listState) {
                        itemsIndexed(filtered, key = { _, n -> n.repositoryId + "/" + n.path }) { index, note ->
                            ListItem(
                                headlineContent = { Text(note.fileName) },
                                supportingContent = { note.zkId?.let { Text(it) } },
                                colors = rowColors(index == navigation.selected),
                                modifier = Modifier.clickable { onPick(note) },
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(tr("editor.linkPickerCancel")) }
                }
            }
        }
    }
}

@Composable
private fun ShortcutHint(state: ZetteliumAppState, action: ShortcutAction) {
    Shortcuts.chordFor(state.config.shortcuts, action)?.let {
        Text(it.label(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Entrée du menu "⋮" qui ouvre un sous-menu. */
@Composable
private fun SubMenuEntry(label: String, icon: ImageVector, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        onClick = onClick,
    )
}
