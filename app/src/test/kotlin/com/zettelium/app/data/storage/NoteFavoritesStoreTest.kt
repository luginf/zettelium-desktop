package com.zettelium.app.data.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteFavoritesStoreTest {

    @Test
    fun `key combines repository id and path with a tab separator`() {
        assertEquals("repo1\tnotes/a.txt", NoteFavoritesStore.key("repo1", "notes/a.txt"))
    }

    @Test
    fun `isFavorite is false for an empty set`() {
        assertFalse(NoteFavoritesStore.isFavorite(emptySet(), "repo1", "a.txt"))
    }

    @Test
    fun `isFavorite is true once the key is present`() {
        val favorites = setOf(NoteFavoritesStore.key("repo1", "a.txt"))
        assertTrue(NoteFavoritesStore.isFavorite(favorites, "repo1", "a.txt"))
    }

    @Test
    fun `toggle adds the key when absent`() {
        val result = NoteFavoritesStore.toggle(emptySet(), "repo1", "a.txt")
        assertTrue(NoteFavoritesStore.isFavorite(result, "repo1", "a.txt"))
    }

    @Test
    fun `toggle removes the key when present`() {
        val favorites = setOf(NoteFavoritesStore.key("repo1", "a.txt"))
        val result = NoteFavoritesStore.toggle(favorites, "repo1", "a.txt")
        assertFalse(NoteFavoritesStore.isFavorite(result, "repo1", "a.txt"))
    }

    @Test
    fun `toggle does not mutate the input set`() {
        val original = emptySet<String>()
        NoteFavoritesStore.toggle(original, "repo1", "a.txt")
        assertEquals(emptySet<String>(), original)
    }

    @Test
    fun `same path in two different repositories are distinct favorites`() {
        var favorites = NoteFavoritesStore.toggle(emptySet(), "repo1", "a.txt")
        assertFalse(NoteFavoritesStore.isFavorite(favorites, "repo2", "a.txt"))
        favorites = NoteFavoritesStore.toggle(favorites, "repo2", "a.txt")
        assertTrue(NoteFavoritesStore.isFavorite(favorites, "repo1", "a.txt"))
        assertTrue(NoteFavoritesStore.isFavorite(favorites, "repo2", "a.txt"))
    }

    @Test
    fun `rekey transfers a favorite to its new path`() {
        val favorites = setOf(NoteFavoritesStore.key("repo1", "a.txt"))
        val result = NoteFavoritesStore.rekey(favorites, "repo1", "a.txt", "repo1", "b.txt")
        assertFalse(NoteFavoritesStore.isFavorite(result, "repo1", "a.txt"))
        assertTrue(NoteFavoritesStore.isFavorite(result, "repo1", "b.txt"))
    }

    @Test
    fun `rekey across repositories moves the favorite`() {
        val favorites = setOf(NoteFavoritesStore.key("repo1", "a.txt"))
        val result = NoteFavoritesStore.rekey(favorites, "repo1", "a.txt", "repo2", "a.txt")
        assertFalse(NoteFavoritesStore.isFavorite(result, "repo1", "a.txt"))
        assertTrue(NoteFavoritesStore.isFavorite(result, "repo2", "a.txt"))
    }

    @Test
    fun `rekey is a no-op when the old key was not a favorite`() {
        val favorites = emptySet<String>()
        val result = NoteFavoritesStore.rekey(favorites, "repo1", "a.txt", "repo1", "b.txt")
        assertEquals(emptySet<String>(), result)
    }
}
