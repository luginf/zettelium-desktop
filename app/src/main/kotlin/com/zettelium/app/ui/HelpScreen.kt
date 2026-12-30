package com.zettelium.app.ui

import java.util.Locale
import java.util.ResourceBundle
import androidx.compose.material3.TextButton
import java.awt.Desktop
import java.net.URI
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import com.zettelium.app.parser.Txt2TagsParser
import java.io.File

private const val PROJECT_URL = "https://github.com/luginf/zettelium-desktop"
private const val WEB_URL = "https://github.com/luginf/zettelium-web"
private const val PLUGINS_URL = "https://github.com/luginf/zettelium-plugins"
private const val ANDROID_URL = "https://github.com/luginf/zettelium-android"

private fun openUrl(url: String) {
    runCatching {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
            Desktop.getDesktop().browse(URI(url))
        } else {
            ProcessBuilder("xdg-open", url).start()
        }
    }
}

@Composable
private fun LinkButton(label: String, url: String) {
    Tip(url) { TextButton(onClick = { openUrl(url) }) { Text(label) } }
}

/** Texte d'aide (txt2tags) ; `{{id_action}}` y est remplacé par le raccourci en vigueur. */
fun helpText(language: String, shortcuts: Map<String, String>): String {
    val code = language.takeIf { it in Strings.LANGUAGES } ?: "en"
    val name = "help/help_$code.t2t"
    var text = ShortcutAction::class.java.classLoader.getResource(name)!!.readText(Charsets.UTF_8)
    val noShortcut = ResourceBundle.getBundle("i18n.Messages", Locale.forLanguageTag(code)).getString("help.noShortcut")
    ShortcutAction.entries.forEach { action ->
        val label = Shortcuts.chordFor(shortcuts, action)?.label() ?: noShortcut
        text = text.replace("{{${action.id}}}", label)
    }
    return text
}

@Composable
fun HelpScreen(state: ZetteliumAppState) {
    val language = Strings.currentLocale.language
    val blocks = remember(language, state.config.shortcuts) {
        Txt2TagsParser.parse(helpText(language, state.config.shortcuts), keepBlankLines = true)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            TipIconButton(tr("settings.back"), onClick = { state.screen = state.helpReturn }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = tr("settings.back"))
            }
            Spacer(Modifier.width(8.dp))
            Text(tr("help.title"), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            LinkButton(tr("help.project"), PROJECT_URL)
            LinkButton("Zettelium Android", ANDROID_URL)
            LinkButton("Zettelium Web", WEB_URL)
            LinkButton("Zettelium Plugins", PLUGINS_URL)
        }
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            PreviewContent(
                blocks = blocks,
                baseDir = File("."),
                onOpenZkLink = {},
                modifier = Modifier.widthIn(max = 760.dp).fillMaxSize(),
                header = { HelpLogo() },
            )
        }
    }
}

/** Version et date de publication (voir `build.gradle.kts`). */
private val release: java.util.Properties by lazy {
    java.util.Properties().apply { ShortcutAction::class.java.classLoader.getResourceAsStream("version.properties")?.use { load(it) } }
}

/** Logo et nom en haut de l'aide. */
@Composable
private fun HelpLogo() {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource("help/logo.png"),
            contentDescription = null,
            modifier = Modifier.size(128.dp),
        )
        Text("Zettelium", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 8.dp))
        Text(
            tr("help.version", release.getProperty("version", "?"), release.getProperty("date", "?")),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}
