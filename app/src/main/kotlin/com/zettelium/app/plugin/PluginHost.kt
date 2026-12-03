package com.zettelium.app.plugin

import org.graalvm.polyglot.Context
import java.io.File

// Un greffon listé (menu "Greffons") — displayName = Plugin.name si lisible, sinon le nom
// de fichier.
data class PluginEntry(val file: File, val displayName: String)

// Enveloppe appelée avec (text, cursor, selection, choice, lang, noteName) : normalise le retour de
// Plugin.action en lignes lisibles par parsePluginOutput. Dupliquée côté Android/web.
private const val RUN_SCRIPT = """
(function (text, cursor, selection, choice, lang, noteName) {
  var r = Plugin.action(text, cursor, selection, choice, lang, noteName);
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
(function (lang) {
  var __loc = function (v, l) { if (v && typeof v === 'object') { var r = v[l] != null ? v[l] : v.en; if (r == null) { for (var k in v) { r = v[k]; break; } } return r; } return v; };
  var c = (typeof Plugin !== 'undefined' && Plugin.choices) || [];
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
    // ("en"/"fr"), 5e paramètre d'action ; noteName = nom de la note sans extension, 6e.
    fun runAction(source: String, text: String, cursor: Int, selection: String = "", choice: String = "", lang: String = "en", noteName: String = ""): PluginOutcome? = try {
        newContext().use { context ->
            context.eval("js", source)
            val result = context.eval("js", RUN_SCRIPT).execute(text, cursor, selection, choice, lang, noteName)
            parsePluginOutput(if (result.isString) result.asString() else null)
        }
    } catch (e: Exception) {
        null
    }

    // Plugin.choices (vide si absent ou invalide), lu sans exécuter action.
    fun readChoices(source: String, lang: String = "en"): List<PluginChoice> = try {
        newContext().use { context ->
            context.eval("js", source)
            val result = context.eval("js", CHOICES_SCRIPT).execute(lang)
            parsePluginChoices(if (result.isString) result.asString() else null)
        }
    } catch (e: Exception) {
        emptyList()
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
