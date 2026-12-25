package app.sonora.account

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountRepositoryTest {
    private class FakePersistence(var stored: AccountSession? = null) : AccountSessionPersistence {
        var saves = 0
        var clears = 0

        override suspend fun load(): AccountSession? = stored

        override suspend fun save(session: AccountSession) {
            saves++
            stored = session
        }

        override suspend fun clear() {
            clears++
            stored = null
        }
    }

    private class FakeClient : AccountClient {
        var applied: AccountSession? = null
        var cleared = 0
        var closed = false
        var validateResult: (AccountSession) -> AccountSession = { it }
        var profileResult: () -> AccountProfile? = { null }
        var browseResult: () -> String = { "{}" }
        val browseIds = mutableListOf<String>()
        val browseContinuations = mutableListOf<String?>()
        val browseVisitorData = mutableListOf<String?>()
        val validated = mutableListOf<AccountSession>()
        var likeResult: suspend (String, Boolean) -> String = { _, _ -> """{"responseContext":{}}""" }
        val likeCalls = mutableListOf<Pair<String, Boolean>>()
        val likeTimesNanos = mutableListOf<Long>()

        override fun isAuthenticated(): Boolean = applied != null

        override fun applySession(session: AccountSession) {
            applied = session
        }

        override fun clearSession() {
            cleared++
            applied = null
        }

        override suspend fun validate(candidate: AccountSession): AccountSession {
            validated += candidate
            return validateResult(candidate)
        }

        override suspend fun fetchProfile(): AccountProfile? = profileResult()

        override suspend fun browseRaw(
            browseId: String,
            params: String?,
            continuation: String?,
            visitorData: String?,
        ): String {
            browseIds += browseId
            browseContinuations += continuation
            browseVisitorData += visitorData
            return browseResult()
        }

        override suspend fun setVideoLiked(
            videoId: String,
            liked: Boolean,
        ): String {
            likeCalls += videoId to liked
            likeTimesNanos += System.nanoTime()
            return likeResult(videoId, liked)
        }

        override fun close() {
            closed = true
        }
    }

    private val profile = AccountProfile("Test User", "test@example.com", "@test", "https://example.test/pfp")
    private val validSession =
        AccountSession(
            cookie = "SAPISID=fake-auth",
            visitorData = "visitor",
            dataSyncId = "123",
            authUser = "0",
            profile = profile,
        )

    @Test
    fun connectValidatesSavesAndApplies() =
        runBlocking {
            val persistence = FakePersistence()
            val client = FakeClient()
            client.validateResult = { it.copy(dataSyncId = "resolved", profile = profile) }
            val repository = AccountRepository(persistence, client)

            val saved = repository.connect(validSession)

            assertEquals("resolved", saved.dataSyncId)
            assertEquals(saved, persistence.stored)
            assertEquals(saved, client.applied)
            assertEquals(saved, repository.session.value)
            assertEquals(listOf(validSession), client.validated)
        }

    @Test
    fun connectFromTokenRejectsUnsupportedCookieBeforeNetwork() =
        runBlocking {
            val persistence = FakePersistence()
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)

            val failure =
                runCatching { repository.connectFromToken("VISITOR_INFO1_LIVE=visitor; PREF=hl=en") }.exceptionOrNull()

            assertEquals(AccountError.InvalidToken, failure)
            assertTrue(client.validated.isEmpty())
            assertNull(persistence.stored)
        }

    @Test
    fun connectFromTokenParsesStructuredToken() =
        runBlocking {
            val persistence = FakePersistence()
            val client = FakeClient()
            client.validateResult = { it.copy(dataSyncId = "12345", profile = profile) }
            val repository = AccountRepository(persistence, client)

            val saved =
                repository.connectFromToken(
                    """
                    ***INNERTUBE COOKIE*** =SAPISID=fake-auth; PREF=hl=en
                    ***VISITOR DATA*** =Cgtvisitor
                    ***DATASYNC ID*** =12345||67890
                    ***AUTH USER*** =1
                    """.trimIndent(),
                )

            assertEquals("SAPISID=fake-auth; PREF=hl=en", client.validated.single().cookie)
            assertEquals("Cgtvisitor", client.validated.single().visitorData)
            assertEquals("12345", client.validated.single().dataSyncId)
            assertEquals("1", client.validated.single().authUser)
            assertEquals("12345", saved.dataSyncId)
        }

    @Test
    fun restoreRefreshesValidatedSession() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val refreshed = validSession.copy(profile = profile.copy(name = "Fresh"))
            client.validateResult = { refreshed }
            val repository = AccountRepository(persistence, client)

            val restored = repository.restore()

            assertEquals(refreshed, restored)
            assertEquals(refreshed, persistence.stored)
            assertEquals(refreshed, client.applied)
            assertEquals(refreshed, repository.session.value)
        }

    @Test
    fun restoreClearsRejectedSession() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            client.validateResult = { throw AccountError.SignedOut }
            val repository = AccountRepository(persistence, client)

            val restored = repository.restore()

            assertNull(restored)
            assertNull(persistence.stored)
            assertEquals(1, persistence.clears)
            assertEquals(1, client.cleared)
            assertNull(repository.session.value)
        }

    @Test
    fun restoreKeepsStoredSessionOnTransientNetworkFailure() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            client.validateResult = { throw AccountError.Network }
            val repository = AccountRepository(persistence, client)

            val restored = repository.restore()

            assertEquals(validSession, restored)
            assertEquals(validSession, client.applied)
            assertEquals(validSession, repository.session.value)
            assertEquals(0, persistence.clears)
        }

    @Test
    fun restoreReturnsNullWhenNothingStored() =
        runBlocking {
            val persistence = FakePersistence()
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)

            assertNull(repository.restore())
            assertTrue(client.validated.isEmpty())
            assertEquals(0, client.cleared)
        }

    @Test
    fun signOutClearsSessionAndStorage() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)

            repository.signOut()

            assertNull(persistence.stored)
            assertNull(client.applied)
            assertNull(repository.session.value)
            assertEquals(1, persistence.clears)
            assertEquals(1, client.cleared)
        }

    @Test
    fun browseAccountPageRequiresConnectedSession() =
        runBlocking {
            val repository = AccountRepository(FakePersistence(), FakeClient())

            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()

            assertEquals(AccountError.SignedOut, failure)
        }

    @Test
    fun signedOutMarkerRechecksAndInvalidatesWhenAccountMenuRejects() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """{"responseContext":{"serviceTrackingParams":[{"service":"GFEEDBACK","params":[{"key":"logged_in","value":"0"}]}]}}"""
            }
            client.profileResult = { null }

            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()

            assertEquals(AccountError.SessionExpired, failure)
            assertNull(persistence.stored)
            assertNull(client.applied)
            assertNull(repository.session.value)
            assertEquals(1, client.cleared)
        }

    @Test
    fun signedOutMarkerWithValidAccountMenuKeepsSession() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """{"responseContext":{"mainAppWebResponseContext":{"loggedOut":true}}}"""
            }
            client.profileResult = { profile.copy(name = "Refreshed") }

            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()

            assertEquals(AccountError.SignedOut, failure)
            assertEquals(validSession.copy(profile = profile.copy(name = "Refreshed")), persistence.stored)
            assertEquals(validSession, client.applied)
            assertEquals("Refreshed", repository.session.value?.profile?.name)
        }

    @Test
    fun http403RechecksAndExpiresOnlyWhenAccountMenuRejects() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = { throw AccountError.Http("browse", 403) }
            client.profileResult = { null }

            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()

            assertEquals(AccountError.SessionExpired, failure)
            assertNull(repository.session.value)
        }

    @Test
    fun networkFailureDuringRecheckKeepsSession() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = { throw AccountError.Http("browse", 401) }
            client.profileResult = { throw AccountError.Network }

            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()

            assertEquals(AccountError.Network, failure)
            assertEquals(validSession, persistence.stored)
            assertEquals(validSession, client.applied)
            assertEquals(validSession, repository.session.value)
        }

    @Test
    fun browseAccountPageParsesJsonAndRejectsInvalidJson() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)

            client.browseResult = {
                """{"responseContext":{"serviceTrackingParams":[{"service":"GFEEDBACK","params":[{"key":"logged_in","value":"1"}]}]}}"""
            }
            val page = repository.browseAccountPage("FEmusic_liked_playlists")
            assertTrue(page.containsKey("responseContext"))

            client.browseResult = { "not json" }
            val failure = runCatching { repository.browseAccountPage("FEmusic_liked_playlists") }.exceptionOrNull()
            assertEquals(AccountError.InvalidResponse, failure)
        }

    @Test
    fun browseListPageSkipsFirstItemAndParsesPlaylist() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """
                {"contents":{"sectionListRenderer":{"contents":[{"gridRenderer":{"items":[
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"New playlist","navigationEndpoint":{"browseEndpoint":{"browseId":"VLPLcreate","pageType":"MUSIC_PAGE_TYPE_PLAYLIST"}}}]}}},
                  {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Road Trip","navigationEndpoint":{"browseEndpoint":{"browseId":"VLPLmine","pageType":"MUSIC_PAGE_TYPE_PLAYLIST"}}}]}}}
                ]}}]}}}
                """.trimIndent()
            }

            val page = repository.browseListPage(RemoteLibrary.LIKED_PLAYLISTS_BROWSE_ID, skipFirstItem = true)

            assertEquals(listOf("Road Trip"), page.items.map { it.title })
            assertEquals("PLmine", page.items.single().id)
        }

    @Test
    fun browseHomeReadsAuthenticatedHomeAndParsesShelves() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """
                {
                  "contents": {
                    "singleColumnBrowseResultsRenderer": {
                      "tabs": [
                        {
                          "tabRenderer": {
                            "content": {
                              "sectionListRenderer": {
                                "contents": [
                                  {
                                    "musicCarouselShelfRenderer": {
                                      "header": {
                                        "musicCarouselShelfBasicHeaderRenderer": {
                                          "title": {"runs": [{"text": "Quick picks"}]}
                                        }
                                      },
                                      "contents": [
                                        {
                                          "musicTwoRowItemRenderer": {
                                            "title": {"runs": [{"text": "Song One"}]},
                                            "navigationEndpoint": {
                                              "watchEndpoint": {"videoId": "vidHome"}
                                            }
                                          }
                                        }
                                      ]
                                    }
                                  }
                                ]
                              }
                            }
                          }
                        }
                      ]
                    }
                  }
                }
                """.trimIndent()
            }

            val page = repository.browseHome()

            assertEquals(listOf("FEmusic_home"), client.browseIds)
            assertEquals(listOf("Quick picks"), page.sections.map { it.title })
            assertEquals(listOf("vidHome"), page.sections.single().items.map { it.id })
        }

    @Test
    fun browseHomeContinuationSendsTokenAndPinnedVisitor() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """
                {
                  "responseContext": {"visitorData": "visitor-2"},
                  "contents": {
                    "sectionListContinuation": {
                      "contents": [
                        {
                          "musicCarouselShelfRenderer": {
                            "header": {
                              "musicCarouselShelfBasicHeaderRenderer": {
                                "title": {"runs": [{"text": "More mixes"}]}
                              }
                            },
                            "contents": [
                              {
                                "musicTwoRowItemRenderer": {
                                  "title": {"runs": [{"text": "Song C"}]},
                                  "navigationEndpoint": {"watchEndpoint": {"videoId": "vidC"}}
                                }
                              }
                            ]
                          }
                        },
                        {
                          "continuationItemRenderer": {
                            "continuationEndpoint": {
                              "continuationCommand": {"token": "outer-token-2"}
                            }
                          }
                        }
                      ]
                    }
                  }
                }
                """.trimIndent()
            }

            val page = repository.browseHome(HomeContinuation("outer-token-1", "visitor-1"))

            assertEquals(listOf("FEmusic_home"), client.browseIds)
            assertEquals(listOf("outer-token-1"), client.browseContinuations)
            assertEquals(listOf("visitor-1"), client.browseVisitorData)
            assertEquals(listOf("More mixes"), page.sections.map { it.title })
            assertEquals(listOf("vidC"), page.sections.single().items.map { it.id })
            assertEquals(HomeContinuation("outer-token-2", "visitor-2"), page.continuation)
        }

    @Test
    fun browseHomeRejectsSignedOutFeedBeforeParsing() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """{"responseContext":{"serviceTrackingParams":[{"service":"GFEEDBACK","params":[{"key":"logged_in","value":"0"}]}]},"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[]}}}}]}}}"""
            }
            client.profileResult = { null }

            val failure = runCatching { repository.browseHome() }.exceptionOrNull()

            assertEquals(AccountError.SessionExpired, failure)
            assertNull(repository.session.value)
            assertNull(persistence.stored)
        }

    @Test
    fun browsePlaylistPageMapsSongsToVideoIds() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client)
            repository.connect(validSession)
            client.browseResult = {
                """{"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"contents":[{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"vid123"},"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"simpleText":"Song One"}}}]}}]}}]}}}}]}}}"""
            }

            val page = repository.browsePlaylistPage("VLPLmine")

            assertEquals(listOf("vid123"), page.items.map { it.id })
            assertEquals(RemoteItemKind.SONG, page.items.single().kind)
        }

    @Test
    fun setVideoLikedRequiresConnectedSession() =
        runBlocking {
            val client = FakeClient()
            val repository = AccountRepository(FakePersistence(), client, mutationThrottleMillis = 0)

            val failure = runCatching { repository.setVideoLiked("vid123", true) }.exceptionOrNull()

            assertEquals(AccountError.SignedOut, failure)
            assertTrue(client.likeCalls.isEmpty())
        }

    @Test
    fun setVideoLikedSendsLikeAndUnlike() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)

            repository.setVideoLiked("vid123", true)
            repository.setVideoLiked("vid123", false)

            assertEquals(listOf("vid123" to true, "vid123" to false), client.likeCalls)
        }

    @Test
    fun syncKeyPrefersDataSyncIdThenEmail() {
        assertEquals("123", validSession.syncKey())
        assertEquals(
            "test@example.com",
            validSession.copy(dataSyncId = " ").syncKey(),
        )
        assertNull(validSession.copy(dataSyncId = null, profile = null).syncKey())
    }

    @Test
    fun setVideoLikedWithMatchingAccountKeySends() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)

            repository.setVideoLiked("vid123", true, expectedAccountKey = "123")

            assertEquals(listOf("vid123" to true), client.likeCalls)
        }

    @Test
    fun setVideoLikedWithMismatchedAccountKeyCancelsBeforeClientCall() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)

            val failure =
                runCatching {
                    repository.setVideoLiked("vid123", true, expectedAccountKey = "999")
                }.exceptionOrNull()

            assertTrue(failure is CancellationException)
            assertTrue(client.likeCalls.isEmpty())
            assertEquals(validSession, repository.session.value)
        }

    @Test
    fun mutationFailuresAreNotRetriedAndNonJsonBodiesAreRejected() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)

            client.likeResult = { _, _ -> throw AccountError.Network }
            val networkFailure = runCatching { repository.setVideoLiked("vid123", true) }.exceptionOrNull()
            assertEquals(AccountError.Network, networkFailure)

            client.likeResult = { _, _ -> "not json" }
            val invalidFailure = runCatching { repository.setVideoLiked("vid123", true) }.exceptionOrNull()
            assertEquals(AccountError.InvalidResponse, invalidFailure)

            assertEquals(2, client.likeCalls.size)
        }

    @Test
    fun mutationSignedOutMarkerRechecksAndInvalidatesWhenAccountMenuRejects() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)
            client.likeResult = { _, _ ->
                """{"responseContext":{"serviceTrackingParams":[{"service":"GFEEDBACK","params":[{"key":"logged_in","value":"0"}]}]}}"""
            }
            client.profileResult = { null }

            val failure = runCatching { repository.setVideoLiked("vid123", true) }.exceptionOrNull()

            assertEquals(AccountError.SessionExpired, failure)
            assertNull(repository.session.value)
            assertNull(persistence.stored)
            assertEquals(1, client.cleared)
        }

    @Test
    fun mutationHttp401RechecksAndExpiresOnlyWhenAccountMenuRejects() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)
            client.likeResult = { _, _ -> throw AccountError.Http("likeVideo", 401) }
            client.profileResult = { null }

            val failure = runCatching { repository.setVideoLiked("vid123", true) }.exceptionOrNull()

            assertEquals(AccountError.SessionExpired, failure)
            assertNull(repository.session.value)
        }

    @Test
    fun mutationsAreSerialized() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)
            val firstEntered = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            var active = 0
            var maxActive = 0
            client.likeResult = { _, _ ->
                active++
                maxActive = maxOf(maxActive, active)
                try {
                    if (client.likeCalls.size == 1) {
                        firstEntered.complete(Unit)
                        releaseFirst.await()
                    }
                    """{"responseContext":{}}"""
                } finally {
                    active--
                }
            }
            val first = async { repository.setVideoLiked("vid1", true) }
            val second = async { repository.setVideoLiked("vid2", true) }
            firstEntered.await()
            yield()
            assertEquals(1, client.likeCalls.size)
            releaseFirst.complete(Unit)
            first.await()
            second.await()

            assertEquals(1, maxActive)
            assertEquals(listOf("vid1" to true, "vid2" to true), client.likeCalls)
        }

    @Test
    fun mutationsAreThrottled() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 80)
            repository.connect(validSession)

            repository.setVideoLiked("vid1", true)
            repository.setVideoLiked("vid2", true)

            val elapsedMillis = (client.likeTimesNanos[1] - client.likeTimesNanos[0]) / 1_000_000
            assertTrue("elapsed=$elapsedMillis", elapsedMillis >= 75)
        }

    @Test
    fun sessionChangeDuringMutationCancelsIt() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)
            val entered = CompletableDeferred<Unit>()
            val release = CompletableDeferred<Unit>()
            client.likeResult = { _, _ ->
                entered.complete(Unit)
                release.await()
                """{"responseContext":{}}"""
            }
            val job = async { runCatching { repository.setVideoLiked("vid1", true) } }
            entered.await()
            repository.signOut()
            release.complete(Unit)

            val failure = job.await().exceptionOrNull()

            assertTrue(failure is CancellationException)
            assertNull(repository.session.value)
            assertEquals(1, client.cleared)
        }

    @Test
    fun queuedMutationCancelsWhenSessionChanges() =
        runBlocking {
            val persistence = FakePersistence(validSession)
            val client = FakeClient()
            val repository = AccountRepository(persistence, client, mutationThrottleMillis = 0)
            repository.connect(validSession)
            val firstEntered = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            client.likeResult = { _, _ ->
                if (client.likeCalls.size == 1) {
                    firstEntered.complete(Unit)
                    releaseFirst.await()
                }
                """{"responseContext":{}}"""
            }
            val first = async { runCatching { repository.setVideoLiked("vid1", true) } }
            firstEntered.await()
            val second = async { runCatching { repository.setVideoLiked("vid2", true) } }
            yield()
            repository.signOut()
            releaseFirst.complete(Unit)

            val firstFailure = first.await().exceptionOrNull()
            val secondFailure = second.await().exceptionOrNull()

            assertTrue(firstFailure is CancellationException)
            assertTrue(secondFailure is CancellationException)
            assertEquals(listOf("vid1" to true), client.likeCalls)
            assertNull(repository.session.value)
        }
}
