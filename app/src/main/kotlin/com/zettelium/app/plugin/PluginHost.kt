package com.zettelium.app.plugin

import com.zettelium.app.data.storage.RepoSettingsFile
import org.graalvm.polyglot.Context
import java.io.File

// Un greffon listé (menu "Greffons") — displayName = Plugin.name si lisible, sinon le nom
// de fichier.
data class PluginEntry(val file: File, val displayName: String, val hasOptions: Boolean = false, val needsNewerApp: Boolean = false, val scope: String = SCOPE_NOTE)

/** Champs d'application (`Plugin.scope`) : absent ou inconnu = note ouverte. */
const val SCOPE_GLOBAL = "global"
const val SCOPE_REPOSITORY = "repository"
const val SCOPE_NOTE = "note"
const val SCOPE_SELECTION = "selection"

/** [context] : note ouverte, dépôt sans note, ou hors dépôt. [hasSelection] : texte sélectionné dans la note. */
fun pluginScopeAllows(scope: String, context: String, hasSelection: Boolean = false): Boolean = when (scope) {
    SCOPE_GLOBAL -> true
    SCOPE_REPOSITORY -> context != SCOPE_GLOBAL
    SCOPE_SELECTION -> context == SCOPE_NOTE && hasSelection
    else -> context == SCOPE_NOTE
}

data class PluginInfo(val name: String?, val scope: String, val hasOptions: Boolean)

// Option déclarée par Plugin.options : [type] `text`, `longtext`, `bool` ou `choice` ; [default] est
// un String (Boolean pour `bool`) ; [choices] = (id, libellé).
data class PluginOption(val key: String, val label: String, val type: String, val default: Any?, val choices: List<Pair<String, String>>)

// Normalisation et résolution de Plugin.options (même logique que le web et Android), évaluées
// avant chaque script qui s'en sert.
private const val OPTIONS_LIB = """
var __normOptions = function (options, lang) {
  var loc = function (v, l) { if (v && typeof v === 'object') { var r = v[l] != null ? v[l] : v.en; if (r == null) { for (var k in v) { r = v[k]; break; } } return r; } return v; };
  var out = [];
  if (!Array.isArray(options)) return out;
  options.forEach(function (o) {
    if (!o || typeof o.key !== 'string' || !o.key) return;
    var type = ['text', 'longtext', 'bool', 'choice'].indexOf(o.type) >= 0 ? o.type : 'text';
    var label = loc(o.label, lang);
    var choices = [];
    if (type === 'choice' && Array.isArray(o.choices)) {
      o.choices.forEach(function (c) {
        if (c == null) return;
        var id = typeof c === 'object' ? c.id : c;
        if (id == null) return;
        var cl = typeof c === 'object' ? loc(c.label, lang) : c;
        choices.push({ id: String(id), label: String(cl == null ? id : cl) });
      });
      if (!choices.length) type = 'text';
    }
    var def = o['default'];
    if (type === 'bool') def = !!def;
    else if (type === 'choice') def = choices.some(function (c) { return c.id === String(def); }) ? String(def) : choices[0].id;
    else def = def == null ? '' : String(def);
    out.push({ key: o.key, label: String(label == null ? o.key : label), type: type, 'default': def, choices: choices });
  });
  return out;
};
var __resolveOptions = function (declared, saved) {
  var out = {};
  declared.forEach(function (o) {
    var v = saved && saved[o.key];
    if (o.type === 'bool') out[o.key] = typeof v === 'boolean' ? v : o['default'];
    else if (o.type === 'choice') out[o.key] = o.choices.some(function (c) { return c.id === v; }) ? v : o['default'];
    else out[o.key] = typeof v === 'string' ? v : o['default'];
  });
  return out;
};
"""

private const val OPTIONS_SCRIPT = """
(function (lang) {
  return JSON.stringify(typeof Plugin !== 'undefined' ? __normOptions(Plugin.options, lang) : []);
})
"""

// Enveloppe appelée avec (text, cursor, selection, choice, lang, noteName, optionsJson, markup) : normalise le retour de
// Plugin.action en lignes lisibles par parsePluginOutput. Dupliquée côté Android/web.
private const val RUN_SCRIPT = """
(function (text, cursor, selection, choice, lang, noteName, optionsJson, markup) {
  var options = __resolveOptions(__normOptions(Plugin.options, lang), JSON.parse(optionsJson || '{}'));
  var r = Plugin.action(text, cursor, selection, choice, lang, noteName, options, markup);
  var flat = function (s) { return String(s == null ? '' : s).replace(/[\r\n]+/g, ' '); };
  if (typeof r === 'string') return 'T\n' + r;
  if (r && typeof r === 'object') {
    if (typeof r.message === 'string') return 'M\n' + r.message;
    if (typeof r.renameImages === 'string') return 'R\n' + r.renameImages;
    var t = r.timer;
    if (t && typeof t === 'object') {
      var out = 'C\n' + (t.repeat ? '1' : '0') + '\n' + flat(t.title), ph = t.phases || [];
      for (var i = 0; i < ph.length; i++) out += '\n' + Math.round(+ph[i].seconds || 0) + '\t' + flat(ph[i].label).replace(/\t/g, ' ');
      return out;
    }
    var n = r.newNote;
    if (n && typeof n.name === 'string') return 'N\n' + (n.selectStart | 0) + '\n' + flat(n.name);
    var d = r.display;
    if (d && d.kind === 'html' && typeof d.html === 'string') return 'H\n' + flat(d.title) + '\n' + d.html;
    if (d && d.modules && d.modules.length) {
      return 'D\n' + (d.kind === 'bars' ? 'bars' : 'matrix') + '\n' + flat(d.title) + '\n' + flat(d.caption) + '\n' + d.modules.join('\n');
    }
  }
  return null;
})
"""

private const val CHOICES_SCRIPT = """
(function (lang, optionsJson) {
  var __loc = function (v, l) { if (v && typeof v === 'object') { var r = v[l] != null ? v[l] : v.en; if (r == null) { for (var k in v) { r = v[k]; break; } } return r; } return v; };
  var c = (typeof Plugin !== 'undefined' && Plugin.choices) || [];
  if (typeof Plugin !== 'undefined' && typeof Plugin.choicesFor === 'function') {
    try {
      var f = Plugin.choicesFor(__resolveOptions(__normOptions(Plugin.options, lang), JSON.parse(optionsJson || '{}')));
      if (Array.isArray(f) && f.length) c = f;
    } catch (e) {}
  }
  var flat = function (s) { return String(s).replace(/[\t\r\n]+/g, ' '); };
  var out = [];
  for (var i = 0; i < c.length; i++) {
    if (c[i] && c[i].id != null) out.push(flat(c[i].id) + '\t' + flat(__loc(c[i].label, lang) == null ? c[i].id : __loc(c[i].label, lang)));
  }
  return out.join('\n');
})
"""

// Plugin.name (chaîne ou {en, fr}) dans la langue demandée.
private const val NAME_SCRIPT = """
(function (lang) {
  var __loc = function (v, l) { if (v && typeof v === 'object') { var r = v[l] != null ? v[l] : v.en; if (r == null) { for (var k in v) { r = v[k]; break; } } return r; } return v; };
  var n = typeof Plugin !== 'undefined' ? __loc(Plugin.name, lang) : null;
  return typeof n === 'string' ? n : null;
})
"""

// Nom, champ d'application et présence d'options, en une seule évaluation du greffon.
private const val INFO_SCRIPT = """
(function (lang) {
  var __loc = function (v, l) { if (v && typeof v === 'object') { var r = v[l] != null ? v[l] : v.en; if (r == null) { for (var k in v) { r = v[k]; break; } } return r; } return v; };
  if (typeof Plugin === 'undefined') return '';
  var n = __loc(Plugin.name, lang);
  var s = ['global', 'repository', 'selection'].indexOf(Plugin.scope) >= 0 ? Plugin.scope : 'note';
  var o = __normOptions(Plugin.options, lang).length ? 'y' : 'n';
  return s + '\n' + o + '\n' + (typeof n === 'string' ? n : '');
})
"""

private val DESCRIPTION_SCRIPT = NAME_SCRIPT.replace("Plugin.name", "Plugin.description")

// Moteur GraalJS (org.graalvm.polyglot:js), une instance par appel, jamais réutilisée —
// même principe qu'Android/web. allowAllAccess(false) : aucune capacité hôte (réseau,
// fichiers, JVM), même isolation que QuickJS côté Android.
object PluginHost {
    private fun newContext(): Context =
        Context.newBuilder("js")
            .allowAllAccess(false)
            .option("engine.WarnInterpreterOnly", "false")
            .build()

    // null = erreur JS, Plugin/action absent, résultat inexploitable ou contexte non créé —
    // jamais d'exception propagée. selection = texte sélectionné ("" si aucun), choice = id
    // choisi parmi Plugin.choices ("" si le greffon n'en déclare pas), lang = langue de l'appli
    // ("en"/"fr"), 5e paramètre d'action ; noteName = nom de la note sans extension, 6e ; markup =
    // balisage de l'éditeur ("txt2tags", "markdown" ou "custom"), 8e.
    fun runAction(source: String, text: String, cursor: Int, selection: String = "", choice: String = "", lang: String = "en", noteName: String = "", options: Map<String, Any?> = emptyMap(), markup: String = "txt2tags"): PluginOutcome? = if (PluginApi.needsNewerApp(source)) PluginOutcome.NeedsNewerApp else try {
        newContext().use { context ->
            context.eval("js", source)
            context.eval("js", OPTIONS_LIB)
            val result = context.eval("js", RUN_SCRIPT).execute(text, cursor, selection, choice, lang, noteName, RepoSettingsFile.Json.write(options), markup)
            parsePluginOutput(if (result.isString) result.asString() else null)
        }
    } catch (e: Exception) {
        null
    }

    // Plugin.choices, ou Plugin.choicesFor(options) s'il existe, lus sans exécuter action.
    fun readChoices(source: String, lang: String = "en", options: Map<String, Any?> = emptyMap()): List<PluginChoice> = try {
        newContext().use { context ->
            context.eval("js", source)
            context.eval("js", OPTIONS_LIB)
            val result = context.eval("js", CHOICES_SCRIPT).execute(lang, RepoSettingsFile.Json.write(options))
            parsePluginChoices(if (result.isString) result.asString() else null)
        }
    } catch (e: Exception) {
        emptyList()
    }

    // Plugin.options normalisées (vide si absentes ou invalides), lues sans exécuter action.
    fun readOptions(source: String, lang: String = "en"): List<PluginOption> = try {
        newContext().use { context ->
            context.eval("js", source)
            context.eval("js", OPTIONS_LIB)
            val raw = context.eval("js", OPTIONS_SCRIPT).execute(lang).asString()
            (RepoSettingsFile.Json.parse(raw) as? List<*>).orEmpty().mapNotNull { item ->
                val m = item as? Map<*, *> ?: return@mapNotNull null
                val choices = (m["choices"] as? List<*>).orEmpty().mapNotNull { c ->
                    (c as? Map<*, *>)?.let { (it["id"] as? String ?: return@let null) to (it["label"] as? String ?: "") }
                }
                PluginOption(m["key"] as? String ?: return@mapNotNull null, m["label"] as? String ?: "", m["type"] as? String ?: "text", m["default"], choices)
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    // Ce que la liste des greffons affiche ; greffon illisible : valeurs par défaut.
    fun readInfo(source: String, lang: String = "en"): PluginInfo = try {
        newContext().use { context ->
            context.eval("js", source)
            context.eval("js", OPTIONS_LIB)
            val parts = context.eval("js", INFO_SCRIPT).execute(lang).asString().split('\n', limit = 3)
            if (parts.size < 3) PluginInfo(null, SCOPE_NOTE, false)
            else PluginInfo(parts[2].trim().ifBlank { null }, parts[0], parts[1] == "y")
        }
    } catch (e: Exception) {
        PluginInfo(null, SCOPE_NOTE, false)
    }

    // Plugin.name pour le menu "Greffons" (repli sur le nom de fichier côté appelant).
    fun readName(source: String, lang: String = "en"): String? = readText(source, NAME_SCRIPT, lang)

    // Plugin.description, affichée par la recherche en ligne.
    fun readDescription(source: String, lang: String = "en"): String? = readText(source, DESCRIPTION_SCRIPT, lang)

    private fun readText(source: String, script: String, lang: String): String? = try {
        newContext().use { context ->
            context.eval("js", source)
            val name = context.eval("js", script).execute(lang)
            if (name.isString) name.asString().trim().ifBlank { null } else null
        }
    } catch (e: Exception) {
        null
    }

    // Plugin.clipboardFallback === true : l'hôte remplace une sélection vide par le presse-papiers.
    fun usesClipboard(source: String): Boolean = try {
        newContext().use { context ->
            context.eval("js", source)
            context.eval("js", "(typeof Plugin !== 'undefined' && Plugin.clipboardFallback === true) ? 'y' : 'n'").asString() == "y"
        }
    } catch (e: Exception) {
        false
    }
}
