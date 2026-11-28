package com.zettelium.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.tr

private val COLOR_LABEL_KEYS = listOf(
    "scheme.colorLabelBackground", "scheme.colorLabelText", "scheme.colorLabelSelection",
    "scheme.colorLabelHeading", "scheme.colorLabelComment", "scheme.colorLabelMarkup",
)

private fun EditorColorScheme.darkList() = listOf(background, text, selection, heading, comment, markup)
private fun EditorColorScheme.lightList() = listOf(backgroundAlt, textAlt, selectionAlt, headingAlt, commentAlt, markupAlt)

private fun schemeFromLists(dark: List<String>, light: List<String>) = EditorColorScheme(
    background = dark[0], text = dark[1], selection = dark[2],
    heading = dark[3], comment = dark[4], markup = dark[5],
    backgroundAlt = light[0], textAlt = light[1], selectionAlt = light[2],
    headingAlt = light[3], commentAlt = light[4], markupAlt = light[5],
)

private fun parseHex(hex: String): Color? {
    val s = hex.trim().removePrefix("#")
    return try {
        if (s.length != 6) null else Color(0xFF000000.toInt() or s.toInt(16))
    } catch (_: Exception) {
        null
    }
}

/**
 * Gestion des thèmes de couleurs de l'éditeur (liste + éditeur) — round "inventaire d'UI
 * comparable", demande explicite de l'utilisateur ("rajoute comme sur android la
 * modification de thème sur desktop") : port quasi verbatim d'`EditorThemesScreen.kt`
 * Android, adapté à `ZetteliumAppState`/`Screen` (pas de callbacks/`AppSettings` ici) et
 * `tr()` (pas de `stringResource`).
 */
@Composable
fun EditorThemesScreen(state: ZetteliumAppState) {
    val config = state.config
    val customSchemes = config.customEditorSchemes
    val activeScheme = config.editorColorScheme

    // null = liste ; non-null = Pair(nomOriginal, couleurs) — nomOriginal="" signifie nouveau thème.
    var editing by remember { mutableStateOf<Pair<String, EditorColorScheme>?>(null) }

    val useDarkTheme = resolveDarkTheme(config.themeMode)

    val editState = editing
    if (editState != null) {
        val (origName, baseColors) = editState
        EditorThemeEditor(
            originalName = origName,
            initialColors = baseColors,
            initialTab = if (useDarkTheme) 0 else 1,
            onSave = { newName, colors ->
                // Si le thème renommé était actif, la sentinelle "material" ne doit jamais
                // rester orpheline sur un nom disparu — même garde-fou que la suppression
                // directe depuis la liste (voir onDelete plus bas).
                if (origName.isNotEmpty() && origName !in EDITOR_COLOR_SCHEMES && origName != newName) {
                    state.updateConfig { it.copy(customEditorSchemes = it.customEditorSchemes - origName) }
                    if (state.config.editorColorScheme == origName) state.updateConfig { it.copy(editorColorScheme = "material") }
                }
                state.updateConfig { it.copy(customEditorSchemes = it.customEditorSchemes + (newName to colors)) }
                editing = null
            },
            onCancel = { editing = null },
        )
    } else {
        EditorThemeList(
            allSchemes = EDITOR_COLOR_SCHEMES + customSchemes,
            customSchemeNames = customSchemes.keys,
            activeScheme = activeScheme,
            onSelect = { state.updateConfig { cfg -> cfg.copy(editorColorScheme = it) } },
            onEdit = { name ->
                val base = customSchemes[name] ?: EDITOR_COLOR_SCHEMES[name] ?: EDITOR_COLOR_SCHEMES.getValue("default")
                editing = name to base
            },
            onNew = { editing = "" to EDITOR_COLOR_SCHEMES.getValue("default") },
            onDuplicate = { name, colors -> state.updateConfig { it.copy(customEditorSchemes = it.customEditorSchemes + (name to colors)) } },
            onDelete = { name ->
                state.updateConfig { it.copy(customEditorSchemes = it.customEditorSchemes - name) }
                if (state.config.editorColorScheme == name) state.updateConfig { it.copy(editorColorScheme = "material") }
            },
            onBack = { state.screen = Screen.Settings },
        )
    }
}

@Composable
private fun EditorThemeList(
    allSchemes: Map<String, EditorColorScheme>,
    customSchemeNames: Set<String>,
    activeScheme: String,
    onSelect: (String) -> Unit,
    onEdit: (String) -> Unit,
    onNew: () -> Unit,
    onDuplicate: (String, EditorColorScheme) -> Unit,
    onDelete: (String) -> Unit,
    onBack: () -> Unit,
) {
    var duplicating by remember { mutableStateOf<Pair<String, EditorColorScheme>?>(null) }
    var dupName by remember { mutableStateOf("") }
    var dupError by remember { mutableStateOf("") }

    duplicating?.let { (origName, origColors) ->
        AlertDialog(
            onDismissRequest = { duplicating = null },
            title = { Text(tr("scheme.duplicateTitle")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(tr("scheme.duplicatePrompt", origName), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = dupName,
                        onValueChange = { dupName = it; dupError = "" },
                        singleLine = true,
                        isError = dupError.isNotEmpty(),
                        supportingText = if (dupError.isNotEmpty()) { { Text(dupError) } } else null,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = dupName.trim()
                    when {
                        n.isEmpty() -> dupError = tr("scheme.duplicateErrorEmpty")
                        allSchemes.containsKey(n) -> dupError = tr("scheme.duplicateErrorExists", n)
                        else -> {
                            onDuplicate(n, origColors)
                            duplicating = null
                        }
                    }
                }) { Text(tr("scheme.duplicateCreate")) }
            },
            dismissButton = {
                TextButton(onClick = { duplicating = null }) { Text(tr("editor.cancel")) }
            },
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("settings.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(tr("scheme.listTitle"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            IconButton(onClick = onNew) {
                Icon(Icons.Filled.Add, contentDescription = tr("scheme.newDesc"))
            }
        }
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(allSchemes.entries.toList(), key = { it.key }) { (name, colors) ->
                EditorThemeRow(
                    name = name,
                    colors = colors,
                    isActive = name == activeScheme,
                    isCustom = name in customSchemeNames,
                    onSelect = { onSelect(name) },
                    onEdit = { onEdit(name) },
                    onDuplicate = { dupName = "${name}_copy"; dupError = ""; duplicating = name to colors },
                    onDelete = { onDelete(name) },
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun EditorThemeRow(
    name: String,
    colors: EditorColorScheme,
    isActive: Boolean,
    isCustom: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .clickable(onClick = onSelect)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ColorSwatch(colors.background)
        Spacer(Modifier.width(3.dp))
        ColorSwatch(colors.heading)
        Spacer(Modifier.width(3.dp))
        ColorSwatch(colors.backgroundAlt)
        Spacer(Modifier.width(12.dp))
        Text(
            text = name.replaceFirstChar { it.uppercase() },
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (isActive) {
            Icon(
                Icons.Filled.Check,
                contentDescription = tr("scheme.activeDesc"),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = onDuplicate, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.ContentCopy, contentDescription = tr("scheme.duplicateDesc"), modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = tr("scheme.editDesc"), modifier = Modifier.size(18.dp))
        }
        if (isCustom) {
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = tr("scheme.deleteDesc"), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun ColorSwatch(hex: String, size: Dp = 18.dp, onClick: (() -> Unit)? = null) {
    Box(
        modifier = Modifier
            .size(size)
            .background(parseHex(hex) ?: Color.Gray)
            .border(0.5.dp, Color.Gray.copy(alpha = 0.4f))
            .let { m -> if (onClick != null) m.clickable(onClick = onClick) else m },
    )
}

@Composable
private fun EditorThemeEditor(
    originalName: String,
    initialColors: EditorColorScheme,
    initialTab: Int,
    onSave: (name: String, colors: EditorColorScheme) -> Unit,
    onCancel: () -> Unit,
) {
    var nameField by remember(originalName) { mutableStateOf(originalName) }
    var darkFields by remember(originalName) { mutableStateOf(initialColors.darkList()) }
    var lightFields by remember(originalName) { mutableStateOf(initialColors.lightList()) }
    var selectedTab by remember(originalName) { mutableStateOf(initialTab) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) {
                Icon(Icons.Filled.ArrowBack, contentDescription = tr("editor.cancel"))
            }
            Spacer(Modifier.width(8.dp))
            Text(
                if (originalName.isEmpty()) tr("scheme.editorTitleNew") else tr("scheme.editorTitleEdit", originalName),
                style = MaterialTheme.typography.headlineSmall,
            )
        }
        OutlinedTextField(
            value = nameField,
            onValueChange = { nameField = it },
            label = { Text(tr("scheme.nameLabel")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(tr("scheme.tabDark")) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(tr("scheme.tabLight")) })
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
        ) {
            COLOR_LABEL_KEYS.forEachIndexed { i, labelKey ->
                val value = if (selectedTab == 0) darkFields[i] else lightFields[i]
                ColorField(
                    label = tr(labelKey),
                    value = value,
                    onValueChange = { v ->
                        if (selectedTab == 0) darkFields = darkFields.toMutableList().also { it[i] = v }
                        else lightFields = lightFields.toMutableList().also { it[i] = v }
                    },
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            OutlinedButton(onClick = onCancel) { Text(tr("editor.cancel")) }
            Button(
                onClick = { onSave(nameField.trim(), schemeFromLists(darkFields, lightFields)) },
                enabled = nameField.isNotBlank(),
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(tr("scheme.save"))
            }
        }
    }
}

@Composable
private fun ColorField(label: String, value: String, onValueChange: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }

    if (showPicker) {
        ColorPickerDialog(
            initialHex = value,
            onConfirm = { hex -> onValueChange(hex); showPicker = false },
            onDismiss = { showPicker = false },
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = label, modifier = Modifier.width(92.dp), style = MaterialTheme.typography.bodySmall)
        ColorSwatch(value, size = 28.dp, onClick = { showPicker = true })
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            modifier = Modifier.weight(1f),
            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            isError = value.isNotEmpty() && parseHex(value) == null,
        )
    }
}
