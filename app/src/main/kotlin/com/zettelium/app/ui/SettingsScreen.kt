package com.zettelium.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.clickable
import com.zettelium.app.data.storage.AppConfigState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.ZettelkastenLinks

/** Réglages : page principale, plus deux sous-pages (éditeur et aperçu, raccourcis). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: ZetteliumAppState) {
    val config = state.config

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                if (state.settingsPage != SettingsPage.MAIN) {
                    state.settingsPage = SettingsPage.MAIN
                } else {
                    val back = state.settingsReturn
                    state.settingsReturn = Screen.RepositoryList
                    state.screen = back
                }
            }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("settings.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                tr(
                    when (state.settingsPage) {
                        SettingsPage.MAIN -> "settings.title"
                        SettingsPage.EDITOR -> "settings.editorPage"
                        SettingsPage.SHORTCUTS -> "settings.shortcutsSection"
                    },
                ),
                style = MaterialTheme.typography.headlineSmall,
            )
        }

        // `key` : chaque page repart du haut.
        key(state.settingsPage) {
            ScrollColumn(Modifier.fillMaxSize(), Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Column(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 720.dp).fillMaxWidth()) {
                    when (state.settingsPage) {
                        SettingsPage.MAIN -> MainSettings(state)
                        SettingsPage.EDITOR -> EditorSettings(state)
                        SettingsPage.SHORTCUTS -> ShortcutSettings(state)
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainSettings(state: ZetteliumAppState) {
    val config = state.config
            SettingsLink(tr("settings.editorPage")) { state.settingsPage = SettingsPage.EDITOR }
            SettingsLink(tr("settings.shortcutsSection")) { state.settingsPage = SettingsPage.SHORTCUTS }
            Spacer(Modifier.height(16.dp))

            // --- Démarrage ---
            SectionTitle(tr("settings.startupSection"))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    "last_note" to tr("settings.startupNote"),
                    "last_repo" to tr("settings.startupRepo"),
                    "home" to tr("settings.startupHome"),
                )
                modes.forEachIndexed { index, (key, label) ->
                    SegmentedButton(
                        selected = config.startupMode == key,
                        onClick = { state.updateConfig { it.copy(startupMode = key) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    ) { Text(label) }
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = config.tabsEnabled,
                    onCheckedChange = { checked -> state.updateConfig { it.copy(tabsEnabled = checked) } },
                )
                Text(tr("settings.tabsEnabled"))
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = config.ageTint,
                    onCheckedChange = { checked -> state.updateConfig { it.copy(ageTint = checked) } },
                )
                Text(tr("settings.ageTint"))
            }
            if (config.ageTint) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("settings.ageDay1", config.ageDay1) { v: Int -> state.updateConfig { it.copy(ageDay1 = v) } },
                        Triple("settings.ageDay2", config.ageDay2) { v: Int -> state.updateConfig { it.copy(ageDay2 = v) } },
                        Triple("settings.ageDay3", config.ageDay3) { v: Int -> state.updateConfig { it.copy(ageDay3 = v) } },
                    ).forEach { (key, value, set) ->
                        var text by remember(value) { mutableStateOf(value.toString()) }
                        OutlinedTextField(
                            value = text,
                            onValueChange = { t ->
                                val digits = t.filter { c -> c.isDigit() }.take(4)
                                text = digits
                                digits.toIntOrNull()?.let(set)
                            },
                            label = { Text(tr(key)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            SectionTitle(tr("settings.imagesSection"))
            ImageSettings(config) { transform -> state.updateConfig(transform) }
            Spacer(Modifier.height(16.dp))

            // --- Thème (mode clair/sombre/système + palette de couleurs de l'éditeur) ---
            SectionTitle(tr("settings.themeSection"))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val modes = listOf(
                    "system" to tr("settings.languageSystem"),
                    "light" to tr("settings.appThemeLight"),
                    "dark" to tr("settings.appThemeDark"),
                )
                modes.forEachIndexed { index, (key, label) ->
                    SegmentedButton(
                        selected = config.themeMode == key,
                        onClick = { state.updateConfig { it.copy(themeMode = key) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    ) { Text(label) }
                }
            }

            var themeExpanded by remember { mutableStateOf(false) }
            val themeOptions = listOf("material" to tr("settings.themeMaterial")) +
                (EDITOR_COLOR_SCHEMES.keys + config.customEditorSchemes.keys).distinct().map { it to paletteLabel(it, config.customEditorSchemes) }
            ExposedDropdownMenuBox(
                expanded = themeExpanded,
                onExpandedChange = { themeExpanded = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                OutlinedTextField(
                    value = themeOptions.firstOrNull { it.first == config.editorColorScheme }?.second ?: config.editorColorScheme,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.theme")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = themeExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = themeExpanded, onDismissRequest = { themeExpanded = false }) {
                    themeOptions.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                themeExpanded = false
                                state.updateConfig { it.copy(editorColorScheme = key) }
                            },
                        )
                    }
                }
            }

            UiScaleSetting(config.uiScale) { scale -> state.updateConfig { it.copy(uiScale = scale) } }

            // "Modifier les couleurs du thème" — round "inventaire d'UI comparable", demande
            // explicite de l'utilisateur ("rajoute comme sur android la modification de
            // thème sur desktop") : port d'`EditorThemesScreen.kt` Android, jusqu'ici
            // uniquement une palette FIXE ici (`EDITOR_COLOR_SCHEMES`), aucune création de
            // thème personnalisé possible côté desktop.
            TextButton(
                onClick = { state.screen = Screen.EditorThemes },
                modifier = Modifier.padding(top = 4.dp),
            ) { Text(tr("settings.editEditorThemes")) }

            // --- Langue ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.languageSection"))
            var languageExpanded by remember { mutableStateOf(false) }
            val languages = listOf(
                "system" to tr("settings.languageSystem"),
                "fr" to tr("settings.languageFr"),
                "en" to tr("settings.languageEn"),
                "es" to tr("settings.languageEs"),
                "de" to tr("settings.languageDe"),
            )
            ExposedDropdownMenuBox(
                expanded = languageExpanded,
                onExpandedChange = { languageExpanded = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = languages.firstOrNull { it.first == config.appLanguage }?.second ?: languages[0].second,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.language")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = languageExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = languageExpanded, onDismissRequest = { languageExpanded = false }) {
                    languages.forEach { (key, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                languageExpanded = false
                                state.updateConfig { it.copy(appLanguage = key) }
                            },
                        )
                    }
                }
            }

            // --- Fichiers ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.filesSection"))
            var extensionsText by remember(config.noteExtensions) { mutableStateOf(config.noteExtensions.joinToString(", ")) }
            OutlinedTextField(
                value = extensionsText,
                onValueChange = { text ->
                    extensionsText = text
                    val parsed = text.split(",", " ").map { it.trim().removePrefix(".") }.filter { it.isNotEmpty() }
                    if (parsed.isNotEmpty()) state.updateConfig { it.copy(noteExtensions = parsed) }
                },
                label = { Text(tr("settings.extensions")) },
                singleLine = true,
                enabled = !config.allExtensions,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                tr("settings.extensionsHelp"),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )
            var defaultExtExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = defaultExtExpanded,
                onExpandedChange = { defaultExtExpanded = it },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                OutlinedTextField(
                    value = "." + (config.noteExtensions.firstOrNull() ?: "txt"),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.defaultExtension")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = defaultExtExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = defaultExtExpanded, onDismissRequest = { defaultExtExpanded = false }) {
                    (config.noteExtensions + listOf("txt", "md", "t2t")).distinct().forEach { ext ->
                        DropdownMenuItem(
                            text = { Text(".$ext") },
                            onClick = {
                                defaultExtExpanded = false
                                // La première extension de la liste est celle des nouvelles notes.
                                state.updateConfig { it.copy(noteExtensions = listOf(ext) + (it.noteExtensions - ext)) }
                            },
                        )
                    }
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = config.allExtensions,
                    onCheckedChange = { checked -> state.updateConfig { it.copy(allExtensions = checked) } },
                )
                Text(tr("settings.allExtensions"))
            }

            Text(tr("settings.markupPreference"), modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val markups = listOf("txt2tags" to "txt2tags", "markdown" to "Markdown", "custom" to tr("settings.markupCustom"))
                markups.forEachIndexed { index, (key, label) ->
                    SegmentedButton(
                        selected = config.markupPreference == key,
                        onClick = { state.updateConfig { it.copy(markupPreference = key) } },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = markups.size),
                    ) { Text(label) }
                }
            }

            if (config.markupPreference == "custom") {
                val custom = com.zettelium.app.parser.CustomSyntaxConfig.decode(config.customSyntax)
                fun save(c: com.zettelium.app.parser.CustomSyntaxConfig) = state.updateConfig { it.copy(customSyntax = c.encode()) }
                Text(tr("custom.hint"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                @Composable
                fun field(label: String, value: String, onChange: (String) -> Unit) = OutlinedTextField(
                    value = value, onValueChange = onChange, singleLine = true, label = { Text(label) },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
                field(tr("custom.bold"), custom.bold) { save(custom.copy(bold = it.trim())) }
                field(tr("custom.italic"), custom.italic) { save(custom.copy(italic = it.trim())) }
                field(tr("custom.underline"), custom.underline) { save(custom.copy(underline = it.trim())) }
                field(tr("custom.strike"), custom.strike) { save(custom.copy(strike = it.trim())) }
                field(tr("custom.mono"), custom.mono) { save(custom.copy(mono = it.trim())) }
                field(tr("custom.headingMarker"), custom.headingMarker) { save(custom.copy(headingMarker = it.trim())) }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Switch(checked = custom.headingPrefix, onCheckedChange = { save(custom.copy(headingPrefix = it)) })
                    Spacer(Modifier.width(8.dp))
                    Text(tr("custom.headingPrefix"))
                }
                field(tr("custom.comment"), custom.comment) { save(custom.copy(comment = it.trim())) }
                custom.validate()?.let {
                    Text(tr(it), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // --- Recherche ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.searchSection"))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = config.searchAccentSensitive,
                    onCheckedChange = { checked -> state.updateConfig { it.copy(searchAccentSensitive = checked) } },
                )
                Text(tr("settings.searchAccentSensitive"))
            }
            Text(
                tr("settings.searchAccentSensitiveHelp"),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 4.dp),
            )

            // --- Zettelkasten ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.zettelkastenSection"))
            var idPatternText by remember(config.idPattern) { mutableStateOf(config.idPattern) }
            OutlinedTextField(
                value = idPatternText,
                onValueChange = { text ->
                    idPatternText = text
                    state.updateConfig { it.copy(idPattern = text) }
                },
                label = { Text(tr("settings.idPattern")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(tr("settings.idPatternHelp"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            if (config.idPattern != AppConfigState().idPattern) {
                TextButton(onClick = { state.updateConfig { it.copy(idPattern = AppConfigState().idPattern) } }) {
                    Text(tr("settings.idDefault", AppConfigState().idPattern))
                }
            }

            var idFormatText by remember(config.idGenerationFormat) { mutableStateOf(config.idGenerationFormat) }
            OutlinedTextField(
                value = idFormatText,
                onValueChange = { text ->
                    idFormatText = text
                    state.updateConfig { it.copy(idGenerationFormat = text) }
                },
                label = { Text(tr("settings.idFormat")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            Text(tr("settings.idFormatHelp"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            if (config.idGenerationFormat != AppConfigState().idGenerationFormat) {
                TextButton(onClick = { state.updateConfig { it.copy(idGenerationFormat = AppConfigState().idGenerationFormat) } }) {
                    Text(tr("settings.idDefault", AppConfigState().idGenerationFormat))
                }
            }
            val sampleId = remember(idFormatText) { runCatching { ZettelkastenLinks.generateId(format = idFormatText) }.getOrDefault("?") }
            Text(tr("settings.idPreview", sampleId), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))

            // --- Greffons : dépôt "source" dont plugins/ est proposé dans tous les dépôts ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.pluginsSection"))
            var pluginsRepoExpanded by remember { mutableStateOf(false) }
            val noneLabel = tr("settings.globalPluginsRepoNone")
            val pluginsRepoOptions = listOf<Pair<String?, String>>(null to noneLabel) +
                config.repositories.map { it.id to it.displayName }
            ExposedDropdownMenuBox(
                expanded = pluginsRepoExpanded,
                onExpandedChange = { pluginsRepoExpanded = it },
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedTextField(
                    value = pluginsRepoOptions.firstOrNull { it.first == config.globalPluginsRepositoryId }?.second ?: noneLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.globalPluginsRepo")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = pluginsRepoExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = pluginsRepoExpanded, onDismissRequest = { pluginsRepoExpanded = false }) {
                    pluginsRepoOptions.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                pluginsRepoExpanded = false
                                state.updateConfig { it.copy(globalPluginsRepositoryId = id) }
                            },
                        )
                    }
                }
            }
            Text(tr("settings.globalPluginsRepoHelp"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
            val managedRepo = pluginsManagementRepository(state)
            var managedPlugins by remember { mutableStateOf<List<com.zettelium.app.plugin.PluginEntry>?>(null) }
            if (managedRepo != null) {
                val root = java.io.File(managedRepo.rootPath)
                val reload = { managedPlugins = readPluginEntries(com.zettelium.app.data.storage.FileRepositoryAccess.listPluginFiles(root)) }
                TextButton(onClick = reload, modifier = Modifier.padding(top = 4.dp)) { Text(tr("editor.pluginsManage")) }
                managedPlugins?.let { plugins ->
                    PluginsDialog(
                        state = state,
                        repo = managedRepo,
                        plugins = plugins,
                        installRoot = root,
                        reload = reload,
                        onSelect = {},
                        onDismiss = { managedPlugins = null },
                        manageOnly = true,
                        subtitle = tr("plugins.repository", managedRepo.displayName),
                    )
                }
            }

}

@Composable
private fun SettingsLink(label: String, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
    HorizontalDivider()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorSettings(state: ZetteliumAppState) {
    val config = state.config
            // --- Éditeur (police, taille, marges, interligne) ---
            SectionTitle(tr("settings.editorSection"))
            var customFonts by remember { mutableStateOf(CustomFonts.list()) }
            // Réglage auquel la police importée sera appliquée ; nul = sélecteur fermé.
            var importFor by remember { mutableStateOf<String?>(null) }
            importFor?.let { target ->
                FilePickerDialog(
                    title = tr("settings.fontImport"),
                    extensions = setOf("ttf", "otf", "ttc"),
                    onPick = { file ->
                        importFor = null
                        val name = CustomFonts.import(file)
                        if (name == null) {
                            state.notice = tr("settings.fontImportFailed")
                        } else {
                            customFonts = CustomFonts.list()
                            val family = CustomFonts.familyName(name)
                            state.updateConfig { c -> if (target == "editorFont") c.copy(editorFont = family) else c.copy(previewFont = family) }
                        }
                    },
                    onDismiss = { importFor = null },
                )
            }
            var fontExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = fontExpanded, onExpandedChange = { fontExpanded = it }) {
                OutlinedTextField(
                    value = fontLabel(config.editorFont),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.font")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = fontExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = fontExpanded, onDismissRequest = { fontExpanded = false }) {
                    FontMenuItems(
                        selected = config.editorFont,
                        includeDefault = false,
                        customFonts = customFonts,
                        onSelect = { fontExpanded = false; state.updateConfig { c -> c.copy(editorFont = it) } },
                        onImport = {
                            fontExpanded = false
                            importFor = "editorFont"
                        },
                        onDelete = { name ->
                            CustomFonts.delete(name)
                            customFonts = CustomFonts.list()
                            state.updateConfig { c ->
                                c.copy(
                                    editorFont = if (c.editorFont == CustomFonts.familyName(name)) EDITOR_FONTS.first().label else c.editorFont,
                                    previewFont = if (c.previewFont == CustomFonts.familyName(name)) "" else c.previewFont,
                                )
                            }
                        },
                    )
                }
            }
            FloatStepperRow(
                label = tr("settings.fontSize"),
                value = config.editorFontSize,
                step = 1f,
                min = 8f,
                max = 40f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(editorFontSize = it) } },
            )
            FloatStepperRow(
                label = tr("settings.marginHorizontal"),
                value = config.editorMarginHorizontal,
                step = 2f,
                min = 0f,
                max = 64f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(editorMarginHorizontal = it) } },
            )
            FloatStepperRow(
                label = tr("settings.marginVertical"),
                value = config.editorMarginVertical,
                step = 2f,
                min = 0f,
                max = 64f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(editorMarginVertical = it) } },
            )
            FloatStepperRow(
                label = tr("settings.lineSpacing"),
                value = config.editorLineSpacing,
                step = 0.1f,
                min = 0.8f,
                max = 3f,
                decimals = 1,
                onValueChange = { state.updateConfig { c -> c.copy(editorLineSpacing = it) } },
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = config.syntaxHighlighting, onCheckedChange = { checked -> state.updateConfig { c -> c.copy(syntaxHighlighting = checked) } })
                Text(tr("settings.syntaxHighlighting"))
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = config.largeNoteEditor, onCheckedChange = { checked -> state.updateConfig { c -> c.copy(largeNoteEditor = checked) } })
                Text(tr("settings.largeNoteEditor"))
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = config.editorToolbar, onCheckedChange = { checked -> state.updateConfig { c -> c.copy(editorToolbar = checked) } })
                Text(tr("settings.editorToolbar"))
            }
            FloatStepperRow(
                label = tr("settings.distractionMargin"),
                value = config.distractionMarginFactor.toFloat(),
                min = 1f,
                max = 5f,
                step = 1f,
                decimals = 0,
                onValueChange = { v -> state.updateConfig { c -> c.copy(distractionMarginFactor = v.toInt()) } },
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = config.autoSave, onCheckedChange = { checked -> state.updateConfig { c -> c.copy(autoSave = checked) } })
                Text(tr("settings.autoSave"))
            }
            if (config.autoSave) {
                FloatStepperRow(
                    label = tr("settings.autoSaveMinutes"),
                    value = config.autoSaveMinutes.toFloat(),
                    step = 1f,
                    min = 1f,
                    max = 60f,
                    decimals = 0,
                    onValueChange = { v -> state.updateConfig { c -> c.copy(autoSaveMinutes = v.toInt().coerceIn(1, 60)) } },
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = config.softwareRendering, onCheckedChange = { checked -> state.updateConfig { c -> c.copy(softwareRendering = checked) } })
                Text(tr("settings.softwareRendering"))
            }

            // --- Aperçu : rendu de la prévisualisation, indépendant de l'éditeur ---
            Spacer(Modifier.height(16.dp))
            SectionTitle(tr("settings.previewSection"))
            var previewFontExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(expanded = previewFontExpanded, onExpandedChange = { previewFontExpanded = it }) {
                OutlinedTextField(
                    value = fontLabel(config.previewFont),
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(tr("settings.previewFont")) },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = previewFontExpanded) },
                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                )
                DropdownMenu(expanded = previewFontExpanded, onDismissRequest = { previewFontExpanded = false }) {
                    FontMenuItems(
                        selected = config.previewFont,
                        includeDefault = true,
                        customFonts = customFonts,
                        onSelect = { previewFontExpanded = false; state.updateConfig { c -> c.copy(previewFont = it) } },
                        onImport = {
                            previewFontExpanded = false
                            importFor = "previewFont"
                        },
                        onDelete = { name ->
                            CustomFonts.delete(name)
                            customFonts = CustomFonts.list()
                            state.updateConfig { c ->
                                c.copy(
                                    editorFont = if (c.editorFont == CustomFonts.familyName(name)) EDITOR_FONTS.first().label else c.editorFont,
                                    previewFont = if (c.previewFont == CustomFonts.familyName(name)) "" else c.previewFont,
                                )
                            }
                        },
                    )
                }
            }
            FloatStepperRow(
                label = tr("settings.fontSize"),
                value = config.previewFontSize,
                step = 1f,
                min = 10f,
                max = 32f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(previewFontSize = it) } },
            )
            FloatStepperRow(
                label = tr("settings.previewHeadingScale"),
                value = config.previewHeadingScale,
                step = 0.1f,
                min = 0.5f,
                max = 3f,
                decimals = 1,
                onValueChange = { state.updateConfig { c -> c.copy(previewHeadingScale = it) } },
            )
            FloatStepperRow(
                label = tr("settings.lineSpacing"),
                value = config.previewLineSpacing,
                step = 0.1f,
                min = 0.8f,
                max = 3f,
                decimals = 1,
                onValueChange = { state.updateConfig { c -> c.copy(previewLineSpacing = it) } },
            )
            FloatStepperRow(
                label = tr("settings.marginHorizontal"),
                value = config.previewMarginHorizontal,
                step = 4f,
                min = 0f,
                max = 200f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(previewMarginHorizontal = it) } },
            )
            FloatStepperRow(
                label = tr("settings.previewTextIndent"),
                value = config.previewTextIndent,
                step = 4f,
                min = 0f,
                max = 200f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(previewTextIndent = it) } },
            )
            FloatStepperRow(
                label = tr("settings.previewHeadingSpacing"),
                value = config.previewHeadingSpacing,
                step = 2f,
                min = 0f,
                max = 64f,
                decimals = 0,
                onValueChange = { state.updateConfig { c -> c.copy(previewHeadingSpacing = it) } },
            )
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = config.previewLinkTitles,
                    onCheckedChange = { checked -> state.updateConfig { it.copy(previewLinkTitles = checked) } },
                )
                Text(tr("settings.previewLinkTitles"))
            }
}

@Composable
private fun ShortcutSettings(state: ZetteliumAppState) {
    var capturing by remember { mutableStateOf<ShortcutAction?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) { onDispose { state.shortcutCapture = null } }

    fun stop() {
        capturing = null
        state.shortcutCapture = null
    }

    fun start(action: ShortcutAction) {
        capturing = action
        message = null
        state.shortcutCapture = capture@{ chord ->
            if (chord == null) return@capture stop()
            if (!chord.isAssignable()) {
                message = tr("settings.shortcutRefused", chord.label())
                return@capture
            }
            val previous = Shortcuts.actionFor(state.config.shortcuts, chord)?.takeIf { it != action }
            state.updateConfig { it.copy(shortcuts = Shortcuts.assign(it.shortcuts, action, chord)) }
            message = previous?.let { tr("settings.shortcutMoved", chord.label(), tr(it.labelKey)) }
            stop()
        }
    }

    Text(tr("settings.shortcutsHelp"), style = MaterialTheme.typography.bodySmall)
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    ShortcutAction.entries.forEach { action ->
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(tr(action.labelKey), modifier = Modifier.weight(1f))
            TextButton(onClick = { if (capturing == action) stop() else start(action) }) {
                Text(
                    if (capturing == action) tr("settings.shortcutPress")
                    else Shortcuts.chordFor(state.config.shortcuts, action)?.label() ?: tr("settings.shortcutNone"),
                )
            }
            TextButton(onClick = { stop(); state.updateConfig { it.copy(shortcuts = Shortcuts.assign(it.shortcuts, action, null)) } }) {
                Text(tr("settings.shortcutClear"))
            }
        }
    }
    TextButton(onClick = { stop(); message = null; state.updateConfig { it.copy(shortcuts = emptyMap()) } }) {
        Text(tr("settings.shortcutsReset"))
    }
}

/** Curseur de grossissement ; appliqué au relâchement, sinon le curseur bougerait sous la souris. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun UiScaleSetting(value: Float, onChange: (Float) -> Unit) {
    var shown by remember(value) { mutableStateOf(value) }
    // Le changement de taille décale toute la page : ramener le curseur à l'écran pour continuer
    // à l'ajuster (Android : l'activité est recréée, d'où rememberSaveable).
    val view = remember { BringIntoViewRequester() }
    var applied by rememberSaveable { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (applied != value) {
            applied = value
            repeat(2) { withFrameNanos { } }
            view.bringIntoView()
        }
    }
    Column(Modifier.bringIntoViewRequester(view)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            Text(tr("settings.uiScale", "%.1f".format(shown)), modifier = Modifier.weight(1f))
            if (value != 1f) TextButton(onClick = { onChange(1f) }) { Text(tr("settings.uiScaleReset")) }
        }
        Slider(
            value = shown,
            onValueChange = { shown = normalizeUiScale(it) },
            onValueChangeFinished = { onChange(shown) },
            valueRange = UI_SCALE_MIN..UI_SCALE_MAX,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
}

/**
 * Saisie numérique directe (`OutlinedTextField`, clavier décimal) + boutons +/- — gap d'audit
 * round 4 comblé : Android (`FloatStepperRow`, round 23 de son CLAUDE.md) propose les deux
 * mécanismes ensemble pour taille de police/marges/interligne, desktop n'avait aucun réglage
 * pour ces trois valeurs avant ce round. Valeur clampée à [min]/[max] à chaque frappe valide
 * (pas seulement à la perte de focus, plus simple ici et sans effet de bord perceptible sur un
 * `OutlinedTextField` Compose Desktop standard — contrairement à l'`EditText` natif Android,
 * réaffecter la valeur ne perturbe pas la connexion IME/le focus).
 */
@Composable
private fun FloatStepperRow(
    label: String,
    value: Float,
    step: Float,
    min: Float,
    max: Float,
    decimals: Int,
    onValueChange: (Float) -> Unit,
) {
    var text by remember(value) { mutableStateOf(formatStepperValue(value, decimals)) }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(label, modifier = Modifier.weight(1f))
        IconButton(onClick = { onValueChange((value - step).coerceIn(min, max)) }) {
            Icon(Icons.Filled.Remove, contentDescription = null)
        }
        OutlinedTextField(
            value = text,
            onValueChange = { newText ->
                text = newText
                newText.toFloatOrNull()?.let { onValueChange(it.coerceIn(min, max)) }
            },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.widthIn(min = 64.dp, max = 72.dp),
        )
        IconButton(onClick = { onValueChange((value + step).coerceIn(min, max)) }) {
            Icon(Icons.Filled.Add, contentDescription = null)
        }
    }
}

private fun formatStepperValue(value: Float, decimals: Int): String =
    if (decimals <= 0) value.toInt().toString() else "%.${decimals}f".format(value)

private fun paletteLabel(name: String, custom: Map<String, EditorColorScheme>): String =
    if (name == "default" && name !in custom) tr("settings.themeClassic") else name

/** Libellé affiché d'une référence de police (`""` = défaut, `custom:<fichier>` = nom sans extension). */
private fun fontLabel(family: String): String = when {
    family.isEmpty() -> tr("settings.previewFontDefault")
    family.startsWith(CustomFonts.PREFIX) -> CustomFonts.label(family.removePrefix(CustomFonts.PREFIX))
    else -> family
}

/** Entrées du menu de police : [Par défaut], polices génériques, polices importées (avec suppression), import. */
@Composable
private fun FontMenuItems(
    selected: String,
    includeDefault: Boolean,
    customFonts: List<String>,
    onSelect: (String) -> Unit,
    onImport: () -> Unit,
    onDelete: (String) -> Unit,
) {
    @Composable
    fun entry(label: String, family: String, trailing: (@Composable () -> Unit)? = null) {
        DropdownMenuItem(
            text = { Text(label) },
            leadingIcon = { if (family == selected) Icon(Icons.Filled.Check, contentDescription = null) },
            trailingIcon = trailing,
            onClick = { onSelect(family) },
        )
    }
    if (includeDefault) entry(tr("settings.previewFontDefault"), "")
    EDITOR_FONTS.forEach { entry(it.label, it.label) }
    customFonts.forEach { fileName ->
        entry(CustomFonts.label(fileName), CustomFonts.familyName(fileName)) {
            IconButton(onClick = { onDelete(fileName) }) {
                Icon(Icons.Filled.Delete, contentDescription = tr("settings.fontDelete"))
            }
        }
    }
    HorizontalDivider()
    DropdownMenuItem(
        text = { Text(tr("settings.fontImport")) },
        leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null) },
        onClick = onImport,
    )
}
