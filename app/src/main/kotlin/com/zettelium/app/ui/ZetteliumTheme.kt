package com.zettelium.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Bascule clair/sombre au niveau application (PLAN.md section 5, gap comblé ici) —
 * `Main.kt` utilisait jusqu'ici `MaterialTheme { ... }` toujours clair. Porte
 * `resolveDarkTheme`/`ZetteliumTheme` depuis `zettelium-android/ui/theme/ZetteliumTheme.kt`
 * (même palette de repli ambre/carte à fiches, mêmes valeurs hexadécimales — identité
 * visuelle cohérente entre les ports), sans la variante couleur dynamique Material You
 * (`dynamicDarkColorScheme`/`dynamicLightColorScheme`, spécifique Android 12+, sans
 * équivalent sur un JVM desktop).
 */
private val ZetteliumLightColorScheme = lightColorScheme(
    primary = Color(0xFF8B5E34),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF6B5A45),
    tertiary = Color(0xFF4C6B5A),
    background = Color(0xFFFFF8F0),
    surface = Color(0xFFFFF8F0),
)

private val ZetteliumDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE0B888),
    onPrimary = Color(0xFF3F2A12),
    secondary = Color(0xFFD5C4A8),
    tertiary = Color(0xFFA8C4B0),
    background = Color(0xFF2B1B0E),
    surface = Color(0xFF2B1B0E),
)

/**
 * Résolution pure (testable en JVM) de [themeMode] ("system"/"light"/"dark",
 * `AppConfigState.themeMode`) en un booléen sombre/clair effectif, sachant si le SYSTÈME
 * d'exploitation est en thème sombre ([systemIsDark], lu par l'appelant composable via
 * `isSystemInDarkTheme()` — non lisible ici, cette fonction n'est pas elle-même
 * `@Composable`). Toute valeur non reconnue retombe sur "system", jamais une exception —
 * cohérent avec `Strings.tr` (clé/valeur inconnue -> repli visible, pas de crash).
 */
fun resolveDarkThemeFor(themeMode: String, systemIsDark: Boolean): Boolean = when (themeMode) {
    "light" -> false
    "dark" -> true
    else -> systemIsDark
}

/** Enrobage `@Composable` de [resolveDarkThemeFor] — partagé entre [ZetteliumTheme] (couleurs
 *  Material3 de l'appli) et `EditorScreen`/`PreviewScreen` (choix de la variante sombre/claire
 *  d'un [EditorColorScheme]), pour ne pas dupliquer le `when` à deux endroits — même principe
 *  que `resolveDarkTheme` côté Android. */
@Composable
fun resolveDarkTheme(themeMode: String): Boolean = resolveDarkThemeFor(themeMode, isSystemInDarkTheme())

/**
 * Thème Material3 de l'appli — respecte [themeMode] (système/clair/sombre,
 * `AppConfigState.themeMode`, réglable dans `SettingsScreen`). Remplace le
 * `MaterialTheme { ... }` par défaut de `Main.kt` (toujours clair avant ce round).
 */
@Composable
fun ZetteliumTheme(themeMode: String, content: @Composable () -> Unit) {
    val colorScheme = if (resolveDarkTheme(themeMode)) ZetteliumDarkColorScheme else ZetteliumLightColorScheme
    MaterialTheme(colorScheme = colorScheme, content = content)
}
