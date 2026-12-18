package com.zettelium.app.ui

/** Teinte des noms de notes selon la dernière modification : plus récent = plus foncé. */
object NoteAge {
    private const val DAY = 86_400_000L

    /** Opacité du texte : 1 aujourd'hui, puis 0,8 (7 jours), 0,65 (30 jours), 0,5 au-delà. */
    fun alphaFor(lastModified: Long, now: Long = System.currentTimeMillis()): Float {
        val days = (now - lastModified) / DAY
        return when {
            days < 1 -> 1f
            days <= 7 -> 0.8f
            days <= 30 -> 0.65f
            else -> 0.5f
        }
    }
}
