package com.zettelium.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zettelium.app.i18n.Strings
import com.zettelium.app.i18n.tr
import com.zettelium.app.plugin.PluginCatalog
import com.zettelium.app.plugin.RemotePlugin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Greffons publiés en ligne ; installed = noms de fichiers déjà présents.
@Composable
fun OnlinePlugins(installed: Set<String>, onInstall: (RemotePlugin) -> Boolean) {
    var result by remember { mutableStateOf<Result<List<RemotePlugin>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val lang = Strings.currentLocale.language
        result = withContext(Dispatchers.IO) { runCatching { PluginCatalog.fetch(lang) } }
    }
    val plugins = result?.getOrNull()
    val status = when {
        result == null -> "plugins.onlineLoading"
        plugins == null -> "plugins.onlineError"
        failed -> "plugins.onlineInstallFailed"
        else -> null
    }
    if (status != null) Text(tr(status), Modifier.padding(top = 12.dp))
    if (plugins != null) {
        ScrollList(Modifier.fillMaxWidth().height(360.dp).padding(top = 8.dp)) {
            items(plugins, key = { it.fileName }) { plugin ->
                ListItem(
                    headlineContent = { Text(plugin.name) },
                    supportingContent = {
                        Text(if (plugin.description.isEmpty()) plugin.fileName else plugin.description + "\n" + plugin.fileName)
                    },
                    trailingContent = {
                        if (plugin.fileName in installed) {
                            Text(tr("plugins.onlineInstalled"))
                        } else {
                            TextButton(onClick = { failed = !onInstall(plugin) }) { Text(tr("plugins.onlineInstall")) }
                        }
                    },
                )
            }
        }
    }
}
