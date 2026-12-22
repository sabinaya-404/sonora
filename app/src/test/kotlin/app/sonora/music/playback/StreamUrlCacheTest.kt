package app.sonora.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StreamUrlCacheTest {
    @Test
    fun `hit before ttl and miss after`() {
        var now = 1_000L
        val cache = StreamUrlCache(ttlMs = 100L, maxEntries = 4) { now }

        cache.put("video1", "https://example.com/a")
        assertEquals("https://example.com/a", cache.get("video1"))

        now += 101L
        assertNull(cache.get("video1"))
    }

    @Test
    fun `invalidate removes entry`() {
        val cache = StreamUrlCache(ttlMs = 60_000L, maxEntries = 4) { 0L }
        cache.put("video1", "https://example.com/a")

        cache.invalidate("video1")

        assertNull(cache.get("video1"))
    }

    @Test
    fun `overflow evicts oldest entries`() {
        var now = 0L
        val cache = StreamUrlCache(ttlMs = 60_000L, maxEntries = 2) { now }
        cache.put("first", "https://example.com/1")
        now++
        cache.put("second", "https://example.com/2")
        now++
        cache.put("third", "https://example.com/3")

        assertNull(cache.get("first"))
        assertEquals("https://example.com/3", cache.get("third"))
    }
}
