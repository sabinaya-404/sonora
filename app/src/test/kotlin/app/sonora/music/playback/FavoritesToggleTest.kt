package app.sonora.music.playback

import app.sonora.model.Track
import org.junit.Assert.assertEquals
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
}
