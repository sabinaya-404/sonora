package app.sonora.music.playback

import androidx.media3.datasource.HttpDataSource
import app.sonora.sources.AudioStream
import app.sonora.sources.SourceException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class ResolvingDataSourceTest {
    // The constructor needs Android Uri/DataSpec values unavailable in JVM tests;
    // allocate the exception reflectively and set only the field under test.
    private fun httpError(code: Int): HttpDataSource.InvalidResponseCodeException {
        val unsafeField = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe")
        unsafeField.isAccessible = true
        val unsafe = unsafeField.get(null)
        val allocate = unsafe.javaClass.getMethod("allocateInstance", Class::class.java)
        val error = allocate.invoke(unsafe, HttpDataSource.InvalidResponseCodeException::class.java)
            as HttpDataSource.InvalidResponseCodeException
        val codeField = HttpDataSource.InvalidResponseCodeException::class.java.getField("responseCode")
        codeField.isAccessible = true
        codeField.setInt(error, code)
        return error
    }

    private fun forbidden() = httpError(403)

    @Test
    fun `source failure becomes IOException without retrying resolve`() {
        var resolveCalls = 0
        val failure = SourceException("youtube_music", "boom")
        val thrown = assertThrows(IOException::class.java) {
            runBlocking {
                openResolvedStream(
                    videoId = "abc123",
                    resolve = { resolveCalls++; throw failure },
                    openHttp = { 0L },
                )
            }
        }
        assertEquals(1, resolveCalls)
        assertSame(failure, thrown.cause)
    }

    @Test
    fun `forbidden response re-resolves once and succeeds`() {
        var resolveCalls = 0
        var openCalls = 0
        val result = runBlocking {
            openResolvedStream(
                videoId = "abc123",
                resolve = { resolveCalls++; AudioStream("https://example.com/$resolveCalls", "audio/webm") },
                openHttp = {
                    openCalls++
                    if (openCalls == 1) throw forbidden()
                    42L
                },
            )
        }
        assertEquals(42L, result)
        assertEquals(2, resolveCalls)
        assertEquals(2, openCalls)
    }

    @Test
    fun `repeated forbidden response throws after final attempt`() {
        var resolveCalls = 0
        assertThrows(HttpDataSource.InvalidResponseCodeException::class.java) {
            runBlocking {
                openResolvedStream(
                    videoId = "abc123",
                    resolve = { resolveCalls++; AudioStream("https://example.com/a", "audio/webm") },
                    openHttp = { throw forbidden() },
                )
            }
        }
        assertEquals(2, resolveCalls)
    }

    @Test
    fun `cache hit skips resolution`() {
        val cache = StreamUrlCache(ttlMs = 60_000L, maxEntries = 4) { 0L }
        cache.put("abc123", "https://example.com/cached")
        var resolveCalls = 0
        val opened = mutableListOf<String>()

        val result = runBlocking {
            openResolvedStream(
                videoId = "abc123",
                resolve = { resolveCalls++; AudioStream("https://example.com/fresh", "audio/webm") },
                openHttp = { stream -> opened += stream.url; 7L },
                cache = cache,
            )
        }

        assertEquals(7L, result)
        assertEquals(0, resolveCalls)
        assertEquals(listOf("https://example.com/cached"), opened)
    }

    @Test
    fun `forbidden cached url is invalidated and re-resolved`() {
        val cache = StreamUrlCache(ttlMs = 60_000L, maxEntries = 4) { 0L }
        cache.put("abc123", "https://example.com/stale")
        var openCalls = 0

        val result = runBlocking {
            openResolvedStream(
                videoId = "abc123",
                resolve = { AudioStream("https://example.com/fresh", "audio/webm") },
                openHttp = { stream ->
                    openCalls++
                    if (openCalls == 1) throw forbidden()
                    assertEquals("https://example.com/fresh", stream.url)
                    9L
                },
                cache = cache,
            )
        }

        assertEquals(9L, result)
        assertEquals("https://example.com/fresh", cache.get("abc123"))
    }

    @Test
    fun `non-forbidden http error is not retried`() {
        var resolveCalls = 0
        assertThrows(HttpDataSource.InvalidResponseCodeException::class.java) {
            runBlocking {
                openResolvedStream(
                    videoId = "abc123",
                    resolve = { resolveCalls++; AudioStream("https://example.com/a", "audio/webm") },
                    openHttp = { throw httpError(500) },
                )
            }
        }
        assertEquals(1, resolveCalls)
    }
}
