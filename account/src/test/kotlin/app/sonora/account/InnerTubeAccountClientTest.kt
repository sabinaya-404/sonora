package app.sonora.account

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InnerTubeAccountClientTest {
    @org.junit.Before
    fun requireJava21() {
        // InnerTubeX v0.14.0 ships Java 21 bytecode; this only guards the local test JVM.
        val feature =
            System.getProperty("java.specification.version")?.substringBefore('.')?.toIntOrNull() ?: 0
        org.junit.Assume.assumeTrue(
            "InnerTubeX v0.14.0 requires a Java 21+ test runtime",
            feature >= 21,
        )
    }

    private val accountMenuJson =
        """
        {"actions":[{"openPopupAction":{"popup":{"multiPageMenuRenderer":{"header":{
          "activeAccountHeaderRenderer":{
            "accountName":{"runs":[{"text":"Test User"}]},
            "email":{"runs":[{"text":"test@example.com"}]},
            "channelHandle":{"runs":[{"text":"@test"}]},
            "accountPhoto":{"thumbnails":[
              {"url":"https://example.test/pfp-small","width":48,"height":48},
              {"url":"https://example.test/pfp","width":88,"height":88}
            ]}
          }
        }}}}}]}
        """.trimIndent()

    private val accountsListJson =
        """
        {"actions":[{"getMultiPageMenuAction":{"menu":{"multiPageMenuRenderer":{"sections":[
          {"accountSectionListRenderer":{"contents":[{"accountItemSectionRenderer":{"contents":[
            {"accountItem":{
              "accountName":{"runs":[{"text":"Personal"}]},
              "isSelected":false,
              "serviceEndpoint":{"selectActiveIdentityEndpoint":{"supportedTokens":[{"datasyncIdToken":{"datasyncIdToken":"111||222"}}]}}
            }},
            {"accountItem":{
              "accountName":{"runs":[{"text":"Brand"}]},
              "isSelected":true,
              "serviceEndpoint":{"selectActiveIdentityEndpoint":{"supportedTokens":[
                {"pageIdToken":{"pageId":"333"}},
                {"datasyncIdToken":{"datasyncIdToken":"333||222"}}
              ]}}
            }}
          ]}}]}}
        ]}}}}]}
        """.trimIndent()

    private fun mockClient(
        jsonContentType: Boolean = true,
        handler: (path: String) -> Pair<HttpStatusCode, String>,
    ): InnerTubeAccountClient {
        val engine =
            MockEngine { request ->
                val (status, body) = handler(request.url.encodedPath)
                respond(
                    content = body,
                    status = status,
                    headers = if (jsonContentType) headersOf(HttpHeaders.ContentType, "application/json") else headersOf(),
                )
            }
        val httpClient =
            HttpClient(engine) {
                expectSuccess = false
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
        return InnerTubeAccountClient(httpClient)
    }

    @Test
    fun validatesSessionAndResolvesSelectedAccountIdentity() =
        runBlocking {
            val client =
                mockClient { path ->
                    when {
                        path.endsWith("/account/account_menu") -> HttpStatusCode.OK to accountMenuJson
                        path.endsWith("/account/accounts_list") -> HttpStatusCode.OK to accountsListJson
                        else -> HttpStatusCode.NotFound to "{}"
                    }
                }
            try {
                val candidate =
                    AccountSession(
                        cookie = "SAPISID=fake-auth; PREF=hl=en",
                        visitorData = "visitor",
                    )

                val resolved = client.validate(candidate)

                assertEquals("Test User", resolved.profile?.name)
                assertEquals("test@example.com", resolved.profile?.email)
                assertEquals("@test", resolved.profile?.channelHandle)
                assertEquals("https://example.test/pfp", resolved.profile?.thumbnailUrl)
                assertEquals("333", resolved.dataSyncId)
                assertEquals("333", resolved.delegatedSessionId)
                assertTrue(resolved.cookie.contains("SAPISID=fake-auth"))
            } finally {
                client.close()
            }
        }

    @Test
    fun rejectsUnauthorizedAccountMenuDuringValidation() =
        runBlocking {
            val client = mockClient { _ -> HttpStatusCode.Unauthorized to "{}" }
            try {
                val failure =
                    runCatching {
                        client.validate(
                            AccountSession(cookie = "SAPISID=fake-auth", visitorData = "visitor"),
                        )
                    }.exceptionOrNull()

                assertEquals(AccountError.SignedOut, failure)
            } finally {
                client.close()
            }
        }

    @Test
    fun rejectsAccountMenuWithoutAccountHeader() =
        runBlocking {
            val client = mockClient { _ -> HttpStatusCode.OK to "{}" }
            try {
                val failure =
                    runCatching {
                        client.validate(
                            AccountSession(cookie = "SAPISID=fake-auth", visitorData = "visitor"),
                        )
                    }.exceptionOrNull()

                assertEquals(AccountError.SignedOut, failure)
            } finally {
                client.close()
            }
        }

    @Test
    fun rejectsCookieWithoutSupportedAuthNameBeforeNetwork() =
        runBlocking {
            var requested = false
            val client =
                mockClient { _ ->
                    requested = true
                    HttpStatusCode.OK to accountMenuJson
                }
            try {
                val failure =
                    runCatching {
                        client.validate(AccountSession(cookie = "VISITOR_INFO1_LIVE=visitor"))
                    }.exceptionOrNull()

                assertEquals(AccountError.SignedOut, failure)
                assertTrue(!requested)
            } finally {
                client.close()
            }
        }

    @Test
    fun browseRawReturnsSignedOutPayloadForCallerCheck() =
        runBlocking {
            val signedOutPayload =
                """{"responseContext":{"serviceTrackingParams":[{"service":"GFEEDBACK","params":[{"key":"logged_in","value":"0"}]}]}}"""
            val client =
                mockClient { path ->
                    when {
                        path.endsWith("/browse") -> HttpStatusCode.OK to signedOutPayload
                        else -> HttpStatusCode.NotFound to "{}"
                    }
                }
            try {
                client.applySession(
                    AccountSession(
                        cookie = "SAPISID=fake-auth",
                        visitorData = "visitor",
                        dataSyncId = "333",
                    ),
                )

                val payload = client.browseRaw("FEmusic_liked_playlists")

                assertTrue(SignedOutMarker.isSignedOut(Json.parseToJsonElement(payload).let { it as kotlinx.serialization.json.JsonObject }))
            } finally {
                client.close()
            }
        }

    @Test
    fun browseRawContinuationPinsVisitorAndSkipsFreshLookup() =
        runBlocking {
            data class SeenRequest(
                val path: String,
                val body: String,
            )
            val seen = mutableListOf<SeenRequest>()
            val engine =
                MockEngine { request ->
                    seen +=
                        SeenRequest(
                            path = request.url.encodedPath,
                            body = request.body.toByteArray().decodeToString(),
                        )
                    respond(
                        content = """{"responseContext":{"visitorData":"pinned"}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    expectSuccess = false
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val client = InnerTubeAccountClient(httpClient)
            try {
                client.applySession(
                    AccountSession(
                        cookie = "SAPISID=fake-auth",
                        visitorData = "session-visitor",
                        dataSyncId = "333",
                    ),
                )

                client.browseRaw(
                    browseId = "FEmusic_home",
                    continuation = "outer-token-1",
                    visitorData = "pinned-visitor",
                )

                assertEquals(1, seen.size)
                assertTrue(seen.single().path.endsWith("/browse"))
                assertTrue(seen.single().body, "\"visitorData\":\"pinned-visitor\"" in seen.single().body)
                assertTrue(seen.single().body, "\"continuation\":\"outer-token-1\"" in seen.single().body)
                assertTrue(seen.single().body, "\"visitorData\":\"session-visitor\"" !in seen.single().body)
            } finally {
                client.close()
            }
        }

    @Test
    fun mapsHttpFailureToAccountError() =
        runBlocking {
            val client =
                mockClient { path ->
                    when {
                        path.endsWith("/browse") -> HttpStatusCode.Forbidden to "{}"
                        else -> HttpStatusCode.NotFound to "{}"
                    }
                }
            try {
                client.applySession(
                    AccountSession(
                        cookie = "SAPISID=fake-auth",
                        visitorData = "visitor",
                        dataSyncId = "333",
                    ),
                )

                val failure = runCatching { client.browseRaw("FEmusic_liked_playlists") }.exceptionOrNull()

                assertEquals(AccountError.Http("browse", 403), failure)
            } finally {
                client.close()
            }
        }

    @Test
    fun setVideoLikedPostsLikeAndUnlikeForVideo() =
        runBlocking {
            data class SeenRequest(
                val path: String,
                val method: String,
                val body: String,
            )
            val seen = mutableListOf<SeenRequest>()
            val engine =
                MockEngine { request ->
                    seen +=
                        SeenRequest(
                            path = request.url.encodedPath,
                            method = request.method.value,
                            body = request.body.toByteArray().decodeToString(),
                        )
                    respond(
                        content = """{"responseContext":{}}""",
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            val httpClient =
                HttpClient(engine) {
                    expectSuccess = false
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val client = InnerTubeAccountClient(httpClient)
            try {
                client.applySession(
                    AccountSession(
                        cookie = "SAPISID=fake-auth",
                        visitorData = "visitor",
                        dataSyncId = "333",
                    ),
                )

                client.setVideoLiked("dQw4w9WgXcQ", liked = true)
                client.setVideoLiked("dQw4w9WgXcQ", liked = false)

                assertEquals(2, seen.size)
                assertTrue(seen[0].path.endsWith("/like/like"))
                assertTrue(seen[1].path.endsWith("/like/removelike"))
                assertTrue(seen.all { it.method == "POST" })
                assertTrue(seen.all { "\"videoId\":\"dQw4w9WgXcQ\"" in it.body })
                assertTrue(seen.all { "\"onBehalfOfUser\":\"333\"" in it.body })
            } finally {
                client.close()
            }
        }

    @Test
    fun setVideoLikedMapsHttpFailureToAccountError() =
        runBlocking {
            val client =
                mockClient { path ->
                    when {
                        path.endsWith("/like/like") -> HttpStatusCode.InternalServerError to "{}"
                        else -> HttpStatusCode.NotFound to "{}"
                    }
                }
            try {
                client.applySession(
                    AccountSession(
                        cookie = "SAPISID=fake-auth",
                        visitorData = "visitor",
                        dataSyncId = "333",
                    ),
                )

                val failure = runCatching { client.setVideoLiked("dQw4w9WgXcQ", liked = true) }.exceptionOrNull()

                assertEquals(AccountError.Http("likeVideo", 500), failure)
            } finally {
                client.close()
            }
        }

    @Test
    fun fetchProfileReturnsNullWhenNoAccountHeader() =
        runBlocking {
            val client = mockClient { _ -> HttpStatusCode.OK to "{}" }
            try {
                client.applySession(AccountSession(cookie = "SAPISID=fake-auth", visitorData = "visitor"))
                assertNull(client.fetchProfile())
            } finally {
                client.close()
            }
        }
}
