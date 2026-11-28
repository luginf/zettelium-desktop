package com.zettelium.app.ui

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.platform.Typeface
import com.zettelium.app.data.storage.AppConfig
import java.io.File

/**
 * Polices importées par l'utilisateur (Réglages > importer une police), copiées dans
 * `<config>/fonts/`. Référencées par `"custom:<nom de fichier>"` dans les réglages de police
 * (éditeur et aperçu), à côté des familles de [EDITOR_FONTS]. Port de `CustomFonts.kt` Android.
 */
object CustomFonts {
    const val PREFIX = "custom:"
    private val EXTENSIONS = setOf("ttf", "otf", "ttc")
    private val cache = HashMap<String, FontFamily>()

    /** Injectable pour les tests. */
    var dir: File = File(AppConfig.configDir(), "fonts")

    fun list(): List<String> =
        dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }?.map { it.name }?.sorted() ?: emptyList()

    fun familyName(fileName: String) = PREFIX + fileName

    fun label(fileName: String) = fileName.substringBeforeLast('.')

    private fun load(file: File): FontFamily? = runCatching {
        org.jetbrains.skia.FontMgr.Companion.default.makeFromFile(file.path)?.let { FontFamily(Typeface(it)) }
    }.getOrNull()

    /** Copie [source] ; renvoie son nom de fichier, ou `null` si invalide/illisible. */
    fun import(source: File): String? {
        val name = source.name.replace(Regex("[^A-Za-z0-9._ -]"), "_")
        if (name.substringAfterLast('.', "").lowercase() !in EXTENSIONS) return null
        dir.mkdirs()
        val tmp = File(dir, "$name.tmp")
        return runCatching {
            source.copyTo(tmp, overwrite = true)
            if (load(tmp) == null) return null
            val target = File(dir, name)
            target.delete()
            if (!tmp.renameTo(target)) return null
            cache.remove(name)
            name
        }.getOrNull().also { tmp.delete() }
    }

    fun delete(fileName: String) {
        File(dir, fileName).delete()
        cache.remove(fileName)
    }

    /** `null` si [familyName] n'est pas une police importée, ou si son fichier est absent/illisible. */
    fun customFamily(familyName: String): FontFamily? {
        if (!familyName.startsWith(PREFIX)) return null
        val name = familyName.removePrefix(PREFIX)
        return cache[name] ?: File(dir, name).takeIf { it.isFile }?.let(::load)?.also { cache[name] = it }
    }
}

/** Libellé de [EDITOR_FONTS] ou `custom:<fichier>` -> famille ; `null` si inconnue/disparue. */
fun resolveFontFamily(name: String): FontFamily? =
    EDITOR_FONTS.firstOrNull { it.label == name }?.family ?: CustomFonts.customFamily(name)
