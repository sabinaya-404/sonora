package app.sonora.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignedOutMarkerTest {
    private fun parse(text: String) = Json.parseToJsonElement(text).jsonObject

    @Test
    fun detectsLoggedInZeroFeedback() {
        val fixture =
            """
            {"responseContext":{"serviceTrackingParams":[
              {"service":"GFEEDBACK","params":[
                {"key":"browse_id","value":"FEmusic_liked_playlists"},
                {"key":"logged_in","value":"0"}
              ]}
            ]},"contents":{}}
            """.trimIndent()

        assertTrue(SignedOutMarker.isSignedOut(parse(fixture)))
    }

    @Test
    fun detectsSignInMessageRenderer() {
        val fixture =
            """
            {"contents":[{"messageRenderer":{
              "text":{"runs":[{"text":"Sign in"}]},
              "button":{"buttonRenderer":{"navigationEndpoint":{"signInEndpoint":{"hack":true}}}}
            }}]}
            """.trimIndent()

        assertTrue(SignedOutMarker.isSignedOut(parse(fixture)))
    }

    @Test
    fun detectsLoggedOutResponseContext() {
        val fixture = """{"responseContext":{"mainAppWebResponseContext":{"loggedOut":true}}}"""

        assertTrue(SignedOutMarker.isSignedOut(parse(fixture)))
    }

    @Test
    fun acceptsSignedInLibraryResponse() {
        val fixture =
            """
            {"responseContext":{"serviceTrackingParams":[
              {"service":"GFEEDBACK","params":[{"key":"logged_in","value":"1"}]}
            ]},"contents":[
              {"gridRenderer":{"items":[{"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"My playlist"}]}}}]}}
            ]}
            """.trimIndent()

        assertFalse(SignedOutMarker.isSignedOut(parse(fixture)))
    }

    @Test
    fun ignoresMessageWithoutSignInEndpoint() {
        val fixture =
            """
            {"contents":[{"messageRenderer":{"text":{"runs":[{"text":"No playlists yet"}]}}}]}
            """.trimIndent()

        assertFalse(SignedOutMarker.isSignedOut(parse(fixture)))
    }
}
