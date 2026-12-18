package com.zettelium.app.ui

/** Réglage de la teinte par ancienneté : interrupteur et trois seuils en jours. */
data class AgeTintSettings(val enabled: Boolean = true, val day1: Int = 7, val day2: Int = 30, val day3: Int = 180)

/** Teinte des noms de notes selon la dernière modification : plus récent = plus foncé. */
object NoteAge {
    private const val DAY = 86_400_000L

    /** Opacité du texte : 1 sous le seuil 1, puis 0,65 (seuil 2), 0,45 (seuil 3), 0,3 au-delà. */
    fun alphaFor(lastModified: Long, settings: AgeTintSettings = AgeTintSettings(), now: Long = System.currentTimeMillis()): Float {
        if (!settings.enabled) return 1f
        val (d1, d2, d3) = listOf(settings.day1, settings.day2, settings.day3).map { it.coerceAtLeast(0) }.sorted()
        val days = (now - lastModified) / DAY
        return when {
            days < d1 -> 1f
            days <= d2 -> 0.65f
            days <= d3 -> 0.45f
            else -> 0.3f
        }
    }

    fun alphaFor(lastModified: Long, now: Long): Float = alphaFor(lastModified, AgeTintSettings(), now)
}
