package com.zettelium.app.plugin

import com.zettelium.app.data.storage.RepoSettingsFile
import java.io.File

/**
 * Réglages des greffons dans la clé `plugins` de `zettelium.json` du dépôt "maison" (dépôt de
 * greffons partagés s'il est désigné, sinon le dépôt courant) : listes ordonnées de noms de
 * fichiers lancés au démarrage et à la création d'une note, valeurs des options par greffon.
 * Même format que les autres ports.
 */
data class PluginSettings(
    val startup: List<String> = emptyList(),
    val onCreate: List<String> = emptyList(),
    val options: Map<String, Map<String, Any?>> = emptyMap(),
) {
    companion object {
        private const val KEY = "plugins"

        fun read(root: File): PluginSettings = parse(RepoSettingsFile.readKey(root, KEY))

        fun write(root: File, settings: PluginSettings): Boolean {
            val options = settings.options.filterValues { it.isNotEmpty() }
            return RepoSettingsFile.writeKey(
                root, KEY, linkedMapOf("startup" to settings.startup, "onCreate" to settings.onCreate, "options" to options),
            )
        }

        fun parse(raw: Any?): PluginSettings {
            val map = raw as? Map<*, *> ?: return PluginSettings()
            fun names(v: Any?) = (v as? List<*>)?.filterIsInstance<String>().orEmpty()
            val options = LinkedHashMap<String, Map<String, Any?>>()
            (map["options"] as? Map<*, *>)?.forEach { (file, values) ->
                if (file is String && values is Map<*, *>) {
                    options[file] = values.entries.filter { it.key is String }.associate { it.key as String to it.value }
                }
            }
            return PluginSettings(names(map["startup"]), names(map["onCreate"]), options)
        }
    }

    /** Enregistre les options de [fileName] ; celles que cette version du greffon ne déclare pas (ou plus) sont gardées. */
    fun withOptions(fileName: String, values: Map<String, Any?>) =
        copy(options = options + (fileName to options[fileName].orEmpty() + values))

    /** Retire [fileName] de tous les réglages (greffon supprimé). */
    fun without(fileName: String) = copy(
        startup = startup - fileName, onCreate = onCreate - fileName, options = options - fileName,
    )
}
