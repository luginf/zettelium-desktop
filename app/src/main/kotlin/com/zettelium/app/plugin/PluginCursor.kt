package com.zettelium.app.plugin

// Marqueur qu'un greffon peut inclure une fois dans son résultat pour repositionner le
// curseur — porté à l'identique d'Android (ui/PluginCursor.kt).
const val PLUGIN_CURSOR_MARKER = "{{cursor}}"

// Retire la première occurrence du marqueur et calcule le curseur correspondant ; sinon
// renvoie result/fallbackCursor inchangés.
fun stripPluginCursorMarker(result: String, fallbackCursor: Int): Pair<String, Int> {
    val index = result.indexOf(PLUGIN_CURSOR_MARKER)
    if (index < 0) return result to fallbackCursor
    val stripped = result.removeRange(index, index + PLUGIN_CURSOR_MARKER.length)
    return stripped to index
}
