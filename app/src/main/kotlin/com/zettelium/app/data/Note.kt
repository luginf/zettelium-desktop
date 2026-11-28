package com.zettelium.app.data

/**
 * Note indexée — une projection en mémoire, jamais la source de vérité (le fichier texte
 * l'est, voir CLAUDE.md/PLAN.md décision 3). Reconstructible intégralement par réindexation
 * d'un dépôt : [com.zettelium.app.data.storage.Indexer]. Équivalent du `NoteIndexEntry` de
 * `zettelium-web` (index.js) plutôt que de l'entité Room `Note.kt` d'Android — pas de table
 * SQL ici, une simple `Map` en mémoire tenue par `Indexer`.
 */
data class Note(
    val repositoryId: String,
    /** Chemin relatif à la racine du dépôt, séparateurs `/` normalisés, sous-dossiers inclus. */
    val path: String,
    val fileName: String,
    /** Chemin du sous-dossier relatif à la racine du dépôt (vide à la racine). */
    val folderPath: String = "",
    /** Premier titre trouvé dans le document, sinon premier paragraphe, sinon nom de fichier. */
    val title: String,
    /** ID Zettelkasten détecté (nom de fichier ou corps), voir `ZettelkastenLinks.extractId`. */
    val zkId: String?,
    val tags: Set<String> = emptySet(),
    val lastModified: Long,
)
