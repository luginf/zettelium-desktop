package com.zettelium.app.data.storage

/**
 * Décision pure "que faire face à un fichier de note modifié en dehors de Zettelium" —
 * porte l'esprit d'`EditorViewModel.checkForExternalChanges`/`save` (Android, round 5 de son
 * CLAUDE.md) sur ce port : avant ce module, `EditorScreen.save()` écrivait toujours sans
 * condition, écrasant silencieusement un changement fait par un autre processus (édition sur
 * un autre poste via synchronisation, un autre outil, etc.) — gap documenté PLAN.md section 5.
 *
 * Extrait en fonction pure (pas de `java.io.File` ici, juste des `Long`/`Boolean`) pour être
 * testable en JVM sans fichiers temporaires — la logique est un pur arbre de décision sur des
 * mtimes déjà lus par l'appelant (`EditorScreen`, qui lit `file.lastModified()`).
 *
 * Piège Android déjà documenté à ne pas réintroduire : `baselineMtime`/l'état "dirty" doivent
 * être relus APRÈS toute suspension d'E/S, jamais capturés avant — non applicable tel quel ici
 * (ce port est synchrone, pas de coroutine à faire attention), mais le même principe justifie
 * de laisser l'appelant (pas ce module) décider du moment exact de la lecture du mtime disque.
 */
object ExternalChangeDetector {
    enum class Action {
        /** Rien à faire — soit aucune baseline connue, soit le disque n'a pas changé. */
        NONE,

        /** Le disque a changé mais la note n'a aucune modification locale non enregistrée —
         *  rien à perdre à recharger silencieusement depuis le disque (même principe
         *  qu'Android : "sans modification locale, rechargement silencieux"). */
        SILENT_RELOAD,

        /** Le disque a changé ET la note porte des modifications locales non enregistrées —
         *  un choix explicite de l'utilisateur est nécessaire (Écraser/Recharger/Annuler). */
        CONFLICT,
    }

    /**
     * @param diskMtime mtime réel du fichier sur le disque au moment de l'appel (`0L` si le
     *   fichier n'existe pas/n'a pas pu être lu).
     * @param baselineMtime mtime du fichier tel que vu au dernier chargement/écriture réussi
     *   par CETTE session d'édition (`0L` si aucune baseline connue, ex. note qui n'existait
     *   pas encore à l'ouverture).
     * @param ignoredMtime un mtime de conflit déjà vu et explicitement écarté par l'utilisateur
     *   (bouton "Annuler" d'un conflit déjà affiché) — évite de renotifier en boucle pour le
     *   même état disque tant qu'il ne change pas à nouveau. `null` si aucun conflit n'a encore
     *   été écarté pour cette session d'édition.
     * @param dirty la note a des modifications locales non enregistrées.
     */
    fun evaluate(diskMtime: Long, baselineMtime: Long, ignoredMtime: Long?, dirty: Boolean): Action {
        if (diskMtime == 0L || baselineMtime == 0L || diskMtime == baselineMtime) return Action.NONE
        if (ignoredMtime != null && diskMtime == ignoredMtime) return Action.NONE
        return if (dirty) Action.CONFLICT else Action.SILENT_RELOAD
    }
}
