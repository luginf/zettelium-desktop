package com.zettelium.app.i18n

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale
import java.util.ResourceBundle

/**
 * i18n FR/EN via `java.util.ResourceBundle` — mécanisme suggéré par PLAN.md section 6,
 * confirmé ici comme le plus adapté à Compose Desktop : ni `strings.xml`
 * (Android, résolu par `stringResource`/`AppCompatDelegate`) ni dictionnaire JS chargé au
 * runtime (`zettelium-web/src/i18n.js`) n'ont d'équivalent direct sur un JVM desktop pur,
 * mais `ResourceBundle` est un mécanisme standard du JDK — aucune dépendance
 * supplémentaire, fichiers `.properties` dans `src/main/resources/i18n/`
 * (`Messages_fr.properties` langue par défaut, `Messages_en.properties`), lus en UTF-8
 * (comportement par défaut de `PropertyResourceBundle` depuis le JDK 9).
 *
 * [currentLocale] est un état Compose ([mutableStateOf]), pas une simple variable —
 * [tr] le lit à chaque appel, donc TOUT composable qui appelle [tr] (directement ou via la
 * fonction top-level du même nom) recompose automatiquement au changement de langue —
 * pas besoin d'un mécanisme de recréation d'activité façon `AppCompatDelegate`
 * (spécifique Android, sans équivalent ici).
 */
object Strings {
    var currentLocale: Locale by mutableStateOf(resolveLocale("system"))
        private set

    /** [languageCode] : `"system"`/`"fr"`/`"en"` — voir `AppConfigState.appLanguage`. */
    fun setLanguage(languageCode: String) {
        currentLocale = resolveLocale(languageCode)
    }

    private fun resolveLocale(languageCode: String): Locale = when (languageCode) {
        "fr" -> Locale.FRENCH
        "en" -> Locale.ENGLISH
        else -> if (Locale.getDefault().language == "fr") Locale.FRENCH else Locale.ENGLISH
    }

    /**
     * Traduit [key] dans la langue courante, avec [args] substitués façon `String.format`
     * (mêmes gabarits `%1$s`/`%1$d` que les fichiers `.properties`). Retombe sur [key]
     * lui-même si absent du bundle — jamais d'exception pour une clé manquante, cohérent
     * avec le reste de la famille (retour visible plutôt que crash sur un oubli de
     * traduction).
     */
    fun tr(key: String, vararg args: Any): String {
        val bundle = ResourceBundle.getBundle("i18n.Messages", currentLocale)
        val pattern = if (bundle.containsKey(key)) bundle.getString(key) else key
        return if (args.isEmpty()) pattern else String.format(currentLocale, pattern, *args)
    }
}

/** Raccourci top-level — évite `Strings.tr(...)` répété dans chaque écran. */
fun tr(key: String, vararg args: Any): String = Strings.tr(key, *args)
