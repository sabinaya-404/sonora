package app.sonora.sources

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeMusicSourceTest {

    @Test
    fun search_parsesSongItemsAndSkipsNonSongs() {
        val source = YouTubeMusicSource { _, _, _ -> SEARCH_RESPONSE }
        val page = kotlinx.coroutines.runBlocking { source.search("blinding lights", 10) }

        assertEquals(1, page.results.size)
        val result = page.results.single()
        assertEquals("youtube_music", result.sourceId)
        assertEquals("yt:dQw4w9WgXcQ", result.track.id)
        assertEquals("Never Gonna Give You Up", result.track.title)
        assertEquals("Rick Astley", result.track.artist)
        assertEquals("Whenever You Need Somebody", result.track.album)
        assertEquals(213_000L, result.track.durationMs)
        assertEquals("https://example.com/artwork.jpg", result.track.artworkUri)
        assertNull(result.track.audioUri)
    }

    @Test
    fun resolveAudioStream_prefersOpusFormatWithDirectUrl() {
        var requestedBody = ""
        val source = YouTubeMusicSource { _, body, _ ->
            requestedBody = body
            PLAYER_RESPONSE
        }
        val stream = kotlinx.coroutines.runBlocking { source.resolveAudioStream("yt:dQw4w9WgXcQ") }

        assertEquals("audio/webm", stream.mimeType)
        assertEquals("https://example.com/audio-251", stream.url)
        assertTrue(requestedBody.contains("dQw4w9WgXcQ"))
        assertTrue(requestedBody.contains("ANDROID_VR"))
    }

    @Test
    fun resolveAudioStream_retriesWithNextVrClientAfterLoginRequired() {
        var calls = 0
        val source = YouTubeMusicSource { _, _, _ ->
            calls++
            if (calls == 1) {
                """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in to confirm you are not a bot"}}"""
            } else {
                PLAYER_RESPONSE
            }
        }
        val stream = kotlinx.coroutines.runBlocking { source.resolveAudioStream("yt:dQw4w9WgXcQ") }

        assertEquals(2, calls)
        assertEquals("audio/webm", stream.mimeType)
    }

    @Test
    fun fetchBotGuardChallenge_parsesLooseJsonFromPageHtml() {
        val html = """
            <html><script>ytcfg.set({"VISITOR_DATA":"visitor123"});</script>
            <script>window.ytAtN({R:{bgChallenge:{program:'prog\x41',globalName:trayride,interpreterUrl:{privateDoNotAccessOrElseTrustedResourceUrlWrappedValue:'//www.google.com/js/th/x.js',},},},});</script></html>
        """.trimIndent()
        val source = YouTubeMusicSource(getter = { _, _ -> html })
        val challenge = kotlinx.coroutines.runBlocking { source.fetchBotGuardChallenge() }

        assertEquals("progA", challenge.program)
        assertEquals("trayride", challenge.globalName)
        assertEquals("//www.google.com/js/th/x.js", challenge.interpreterUrl)
        assertEquals("visitor123", challenge.visitorData)
    }

    @Test
    fun fetchIntegrityToken_postsBotguardResponseAndReturnsToken() {
        var capturedBody = ""
        var capturedUrl = ""
        val source = YouTubeMusicSource { url, body, _ ->
            capturedUrl = url
            capturedBody = body
            """["integrity-token",43200,300,null]"""
        }
        val token = kotlinx.coroutines.runBlocking { source.fetchIntegrityToken("bg-response") }

        assertEquals("integrity-token", token)
        assertEquals("https://www.youtube.com/api/jnn/v1/GenerateIT", capturedUrl)
        assertTrue(capturedBody.contains("O43z0dpjhgX20SCx4KAo"))
        assertTrue(capturedBody.contains("bg-response"))
    }

    @Test
    fun resolveAudioStream_throwsWhenPlayabilityIsNotOk() {
        val source = YouTubeMusicSource { _, _, _ ->
            """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Please sign in"}}"""
        }
        val error = assertThrows(SourceException::class.java) {
            kotlinx.coroutines.runBlocking { source.resolveAudioStream("dQw4w9WgXcQ") }
        }
        assertTrue(error.message.orEmpty().contains("LOGIN_REQUIRED"))
    }

    private companion object {
        val SEARCH_RESPONSE = """
            {
              "contents": {
                "tabbedSearchResultsRenderer": {
                  "tabs": [{ "tabRenderer": { "content": { "sectionListRenderer": { "contents": [
                    { "musicShelfRenderer": { "contents": [
                      { "musicResponsiveListItemRenderer": {
                          "flexColumns": [
                            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [
                              { "text": "Never Gonna Give You Up", "navigationEndpoint": { "watchEndpoint": { "videoId": "dQw4w9WgXcQ" } } }
                            ] } } },
                            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [
                              { "text": "Rick Astley" }, { "text": " • " }, { "text": "Whenever You Need Somebody" }, { "text": " • " }, { "text": "3:33" }
                            ] } } }
                          ],
                          "fixedColumns": [
                            { "musicResponsiveListItemFixedColumnRenderer": { "text": { "runs": [{ "text": "2B plays" }] } } }
                          ],
                          "thumbnail": { "musicThumbnailRenderer": { "thumbnail": { "thumbnails": [
                            { "url": "https://example.com/small.jpg" },
                            { "url": "https://example.com/artwork.jpg" }
                          ] } } }
                      } },
                      { "musicResponsiveListItemRenderer": {
                          "flexColumns": [
                            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [
                              { "text": "Some Video", "navigationEndpoint": { "watchEndpoint": { "videoId": "abc123" } } }
                            ] } } },
                            { "musicResponsiveListItemFlexColumnRenderer": { "text": { "runs": [
                              { "text": "Video" }, { "text": " • " }, { "text": "Someone" }, { "text": " • " }, { "text": "1M views" }
                            ] } } }
                          ]
                      } }
                    ] } }
                  ] } } } }
                ] } }
              }
        """.trimIndent()

        val PLAYER_RESPONSE = """
            {
              "playabilityStatus": { "status": "OK" },
              "streamingData": { "adaptiveFormats": [
                { "itag": 140, "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"", "bitrate": 130677, "url": "https://example.com/audio-140" },
                { "itag": 251, "mimeType": "audio/webm; codecs=\"opus\"", "bitrate": 136544, "url": "https://example.com/audio-251" },
                { "itag": 137, "mimeType": "video/mp4", "bitrate": 4000000, "url": "https://example.com/video-137" }
              ] }
            }
        """.trimIndent()
    }
}
