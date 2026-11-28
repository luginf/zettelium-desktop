package com.zettelium.app.data.storage

/**
 * Notes marquées comme favorites — porte l'esprit de `NoteFavoritesStore.kt` (Android, round
 * 28 de son CLAUDE.md : "clic long dans BrowserScreen, comme renommer/déplacer/supprimer"),
 * adapté à ce port : pas de `SharedPreferences`/export durable JSON séparé ici — ce port n'a
 * qu'UN SEUL mécanisme de config locale (`AppConfigState`/`AppConfig.kt`, le même fichier
 * `.ini` que le registre de dépôts et les autres réglages globaux), donc les favoris vivent
 * directement dans `AppConfigState.favorites` (persistés/rechargés automatiquement par
 * `AppConfig.load`/`save`, comme tout le reste) plutôt qu'un magasin séparé — pas de
 * duplication de mécanisme de persistance pour ce seul besoin.
 *
 * Clé = [key] (`"repositoryId\tpath"`, tabulation comme séparateur — jamais présente dans un
 * `path` relatif de note ni dans un `repositoryId` uuid, même convention que
 * `AppConfig.encodeRepositories`). PAS l'URI/chemin absolu seul : deux dépôts distincts
 * pourraient en théorie contenir un fichier de même chemin relatif, `repositoryId` désambiguë.
 *
 * **`rekey`** (transfert de clé au renommage/déplacement, gap noté PLAN.md section 5 comblé
 * round 4) : appelé par `ZetteliumAppState.renameNote`/`moveNote` — même piège qu'Android
 * (`Link`/backlinks) : sans transfert explicite, un favori "disparaîtrait" silencieusement
 * à un renommage/déplacement (la clé porte le `path`, qui change).
 */
object NoteFavoritesStore {
    fun key(repositoryId: String, path: String): String = "$repositoryId\t$path"

    fun isFavorite(favorites: Set<String>, repositoryId: String, path: String): Boolean =
        key(repositoryId, path) in favorites

    /** Bascule le statut favori et renvoie le nouvel ensemble ([favorites] n'est pas muté —
     *  cohérent avec `AppConfigState`, une `data class` immuable). */
    fun toggle(favorites: Set<String>, repositoryId: String, path: String): Set<String> {
        val k = key(repositoryId, path)
        return if (k in favorites) favorites - k else favorites + k
    }

    /** Transfère un favori de [oldRepositoryId]/[oldPath] vers [newRepositoryId]/[newPath]
     *  (renommage/déplacement d'une note, éventuellement inter-dépôt) — sans effet si
     *  l'ancienne clé n'était pas favorite. */
    fun rekey(
        favorites: Set<String>,
        oldRepositoryId: String,
        oldPath: String,
        newRepositoryId: String,
        newPath: String,
    ): Set<String> {
        val oldKey = key(oldRepositoryId, oldPath)
        if (oldKey !in favorites) return favorites
        return favorites - oldKey + key(newRepositoryId, newPath)
    }
}
