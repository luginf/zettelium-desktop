package com.zettelium.app.data

/**
 * Backlink Zettelkasten — une occurrence de `[[cible|zkId]]` trouvée dans une note.
 * Projection en mémoire reconstructible (voir CLAUDE.md), alimentée par
 * [com.zettelium.app.data.storage.Indexer] en même temps que l'index des notes — pas de
 * table indépendante à maintenir à la main, pas de FK sur un id régénéré (clé par
 * `fromPath`, comme `fromDocumentUri` côté Android/`fromPath` côté web).
 */
data class Link(
    val repositoryId: String,
    val fromPath: String,
    val toZkId: String,
    val rawTarget: String,
)
