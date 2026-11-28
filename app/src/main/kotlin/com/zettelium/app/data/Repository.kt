package com.zettelium.app.data

/**
 * Un dépôt Zettelkasten : un dossier réel du disque, référencé par son chemin absolu
 * (`rootPath`). Contrairement à `zettelium-android` (SAF/`treeUri`, id `Long` autogénéré
 * par Room) ou `zettelium-web` (`FileSystemDirectoryHandle`, id `uuid` généré côté client)
 * — voir PLAN.md décision 4 — un JVM desktop a un accès disque direct via `java.io.File`,
 * donc `rootPath` EST la référence stable, aucun handle/permission à revalider entre deux
 * lancements. `id` reste un `String` (uuid généré à l'ajout, comme côté web) plutôt que
 * `rootPath` lui-même, pour ne jamais avoir à réécrire les clés d'un index/favori si le
 * dossier est renommé/déplacé — même choix que `zettelium-web`.
 *
 * Simple `data class`, sans annotation Room : ce projet n'a pas de base de données (PLAN.md
 * décision 3, "Recherche/index" — index en mémoire, jamais SQL).
 */
data class Repository(
    val id: String,
    val rootPath: String,
    val displayName: String,
    val order: Int = 0,
    /** Couleur d'identification du dépôt (hex `#RRGGBB`), nulle si non définie. */
    val colorTag: String? = null,
    /**
     * Si `true`, les liens `[[cible|zkId]]` réparés/insérés pour ce dépôt gardent
     * l'extension de fichier dans `cible` — voir `Repository.kt` d'Android pour le
     * raisonnement complet (compatibilité QOwnNotes/Zettelnotes, qui résolvent leurs
     * liens wiki sans extension par défaut).
     */
    val includeExtensionInLinks: Boolean = false,
)
