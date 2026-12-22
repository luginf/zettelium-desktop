package com.zettelium.app.data.storage

import java.io.File

/**
 * `zettelium.json` à la racine de chaque dépôt : réglages qui doivent suivre le dépôt d'une
 * plateforme à l'autre (aujourd'hui `favorites`, chemins relatifs). Les clés inconnues sont
 * conservées à la réécriture, pour que les autres ports puissent y ajouter les leurs.
 */
object RepoSettingsFile {
    const val NAME = "zettelium.json"
    private const val KEY_FAVORITES = "favorites"

    /** Chemins favoris du dépôt, ou `null` si le fichier ou la clé est absent ou illisible. */
    fun readFavorites(root: File): Set<String>? {
        val list = read(root)?.get(KEY_FAVORITES) as? List<*> ?: return null
        return list.filterIsInstance<String>().toSet()
    }

    /** Écrit [favorites] (triés) en gardant les autres clés ; `false` si l'écriture échoue. */
    fun writeFavorites(root: File, favorites: Set<String>): Boolean = writeKey(root, KEY_FAVORITES, favorites.sorted())

    /** Valeur brute de [key], ou `null` si le fichier ou la clé est absent ou illisible. */
    fun readKey(root: File, key: String): Any? = read(root)?.get(key)

    /** Écrit [value] sous [key] (fichier créé au besoin) en gardant les autres clés ; `false` si le
     *  fichier existant est illisible (jamais écrasé) ou si l'écriture échoue. */
    fun writeKey(root: File, key: String, value: Any?): Boolean {
        val file = File(root, NAME)
        val existing = if (file.exists()) read(root) ?: return false else emptyMap()
        val data = LinkedHashMap<String, Any?>(existing)
        data["version"] = 1
        data[key] = value
        return try {
            file.writeText(Json.write(data) + "\n")
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun read(root: File): Map<String, Any?>? {
        val file = File(root, NAME)
        if (!file.isFile) return null
        return try {
            @Suppress("UNCHECKED_CAST")
            Json.parse(file.readText()) as? Map<String, Any?>
        } catch (_: Exception) {
            null
        }
    }

    /** JSON minimal (objet, tableau, chaîne, nombre, booléen, null), sans dépendance. */
    internal object Json {
        fun parse(text: String): Any? {
            val p = Parser(text)
            val v = p.value()
            p.skipSpace()
            if (p.i != text.length) throw IllegalArgumentException("données après la valeur")
            return v
        }

        fun write(v: Any?, indent: String = ""): String = when (v) {
            null -> "null"
            is String -> quote(v)
            is Boolean, is Number -> v.toString()
            is List<*> ->
                if (v.isEmpty()) "[]"
                else v.joinToString(",\n", "[\n", "\n$indent]") { "$indent  " + write(it, "$indent  ") }
            is Map<*, *> ->
                if (v.isEmpty()) "{}"
                else v.entries.joinToString(",\n", "{\n", "\n$indent}") {
                    "$indent  " + quote(it.key.toString()) + ": " + write(it.value, "$indent  ")
                }
            else -> quote(v.toString())
        }

        private fun quote(s: String): String = buildString {
            append('"')
            for (c in s) when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
            append('"')
        }

        private class Parser(val s: String) {
            var i = 0

            fun skipSpace() {
                while (i < s.length && s[i].isWhitespace()) i++
            }

            fun value(): Any? {
                skipSpace()
                if (i >= s.length) throw IllegalArgumentException("fin inattendue")
                return when (val c = s[i]) {
                    '{' -> obj()
                    '[' -> arr()
                    '"' -> str()
                    't' -> lit("true", true)
                    'f' -> lit("false", false)
                    'n' -> lit("null", null)
                    else -> if (c == '-' || c.isDigit()) num() else throw IllegalArgumentException("caractère $c")
                }
            }

            private fun lit(word: String, v: Any?): Any? {
                if (!s.startsWith(word, i)) throw IllegalArgumentException("littéral invalide")
                i += word.length
                return v
            }

            private fun num(): Any {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
                val t = s.substring(start, i)
                return t.toLongOrNull() ?: t.toDouble()
            }

            private fun str(): String {
                i++
                val sb = StringBuilder()
                while (true) {
                    if (i >= s.length) throw IllegalArgumentException("chaîne non terminée")
                    val c = s[i++]
                    if (c == '"') return sb.toString()
                    if (c != '\\') { sb.append(c); continue }
                    when (val e = s[i++]) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000c')
                        'u' -> { sb.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                        else -> sb.append(e)
                    }
                }
            }

            private fun arr(): List<Any?> {
                i++
                val out = ArrayList<Any?>()
                skipSpace()
                if (s.getOrNull(i) == ']') { i++; return out }
                while (true) {
                    out.add(value())
                    skipSpace()
                    when (s.getOrNull(i++)) {
                        ',' -> continue
                        ']' -> return out
                        else -> throw IllegalArgumentException("tableau invalide")
                    }
                }
            }

            private fun obj(): Map<String, Any?> {
                i++
                val out = LinkedHashMap<String, Any?>()
                skipSpace()
                if (s.getOrNull(i) == '}') { i++; return out }
                while (true) {
                    skipSpace()
                    if (s.getOrNull(i) != '"') throw IllegalArgumentException("clé attendue")
                    val k = str()
                    skipSpace()
                    if (s.getOrNull(i++) != ':') throw IllegalArgumentException("':' attendu")
                    out[k] = value()
                    skipSpace()
                    when (s.getOrNull(i++)) {
                        ',' -> continue
                        '}' -> return out
                        else -> throw IllegalArgumentException("objet invalide")
                    }
                }
            }
        }
    }
}
