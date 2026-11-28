package com.zettelium.app.plugin

import java.awt.Desktop
import java.io.File

// Même politique qu'Android/web : scripts et styles inline seulement, aucun réseau.
private const val PLUGIN_CSP =
    "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; media-src data: blob:"

// Enveloppe le corps HTML d'un greffon dans une page complète portant la CSP ci-dessus.
fun pluginHtmlDocument(title: String, body: String): String =
    "<!doctype html><html><head><meta charset=\"utf-8\"><title>${escapeHtml(title)}</title>" +
        "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
        "<meta http-equiv=\"Content-Security-Policy\" content=\"$PLUGIN_CSP\">" +
        "</head><body>$body</body></html>"

private fun escapeHtml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

// Écrit la page dans un fichier temporaire et l'ouvre dans le navigateur système. false si
// aucun navigateur n'a pu être lancé.
fun openPluginHtmlPage(title: String, body: String): Boolean = try {
    val file = File.createTempFile("zettelium-plugin-", ".html")
    file.deleteOnExit()
    file.writeText(pluginHtmlDocument(title, body), Charsets.UTF_8)
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(file.toURI())
    } else {
        ProcessBuilder("xdg-open", file.absolutePath).start()
    }
    true
} catch (e: Exception) {
    false
}
