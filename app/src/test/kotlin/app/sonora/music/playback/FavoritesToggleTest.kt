package app.sonora.music.playback

import app.sonora.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesToggleTest {
    private fun track(id: String) = Track(id = id, title = "Title $id", artist = "Artist")

    @Test
    fun `toggle adds missing and removes present`() {
        val first = track("1")
        val second = track("2")

        val afterAdd = toggleFavoriteEntry(emptyList(), first, nowMs = 100L)
        assertEquals(listOf(first.id), afterAdd.map { it.track.id })

        val afterSecond = toggleFavoriteEntry(afterAdd, second, nowMs = 200L)
        assertEquals(listOf("2", "1"), afterSecond.map { it.track.id })

        val afterRemove = toggleFavoriteEntry(afterSecond, first, nowMs = 300L)
        assertEquals(listOf("2"), afterRemove.map { it.track.id })
    }

    @Test
    fun `setFavoriteEntry sets presence deterministically`() {
        val first = track("1")
        val second = track("2")

        val added = setFavoriteEntry(emptyList(), first, liked = true, nowMs = 100L)
        assertEquals(listOf("1"), added.map { it.track.id })
        assertEquals(added, setFavoriteEntry(added, first, liked = true, nowMs = 200L))

        val removed = setFavoriteEntry(added, first, liked = false, nowMs = 300L)
        assertTrue(removed.isEmpty())
        assertEquals(removed, setFavoriteEntry(removed, second, liked = false, nowMs = 400L))
    }
}
