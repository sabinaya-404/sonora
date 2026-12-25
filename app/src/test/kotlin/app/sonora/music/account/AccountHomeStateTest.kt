package app.sonora.music.account

import app.sonora.account.HomeContinuation
import app.sonora.account.RemoteHomePage
import app.sonora.account.RemoteHomeSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountHomeStateTest {
    private fun section(title: String) = RemoteHomeSection(title = title)

    @Test
    fun firstPageReplacesSectionsAndResetsCursor() {
        val stale =
            AccountHomeState(
                sections = listOf(section("Old")),
                continuation = HomeContinuation("old-token", "old-visitor"),
                isLoading = true,
                isLoadingMore = true,
                errorMessage = "failed",
                errorFromLoadMore = true,
            )

        val page =
            RemoteHomePage(
                sections = listOf(section("New")),
                continuation = HomeContinuation("next-token", "visitor-1"),
            )
        val updated = stale.withFirstPage(page)

        assertEquals(listOf("New"), updated.sections.map { it.title })
        assertEquals(HomeContinuation("next-token", "visitor-1"), updated.continuation)
        assertEquals(1, updated.pagesLoaded)
        assertEquals(false, updated.isLoading)
        assertEquals(false, updated.isLoadingMore)
        assertEquals(false, updated.errorFromLoadMore)
        assertNull(updated.errorMessage)
    }

    @Test
    fun firstPageTreatsBlankCursorAsEnd() {
        val updated =
            AccountHomeState().withFirstPage(
                RemoteHomePage(
                    sections = listOf(section("Only")),
                    continuation = HomeContinuation("   ", "visitor-1"),
                ),
            )

        assertNull(updated.continuation)
    }

    @Test
    fun appendPageKeepsServerOrderAndAdvancesCursor() {
        val cursor = HomeContinuation("token-1", "visitor-1")
        val state =
            AccountHomeState(
                sections = listOf(section("First")),
                continuation = cursor,
                isLoadingMore = true,
                hasLoaded = true,
                pagesLoaded = 1,
                errorMessage = "old error",
                errorFromLoadMore = true,
            )

        val updated =
            state.appendPage(
                cursor,
                RemoteHomePage(
                    sections = listOf(section("Second"), section("Third")),
                    continuation = HomeContinuation("token-2", "visitor-2"),
                ),
            )

        assertEquals(listOf("First", "Second", "Third"), updated.sections.map { it.title })
        assertEquals(HomeContinuation("token-2", "visitor-2"), updated.continuation)
        assertEquals(2, updated.pagesLoaded)
        assertEquals(false, updated.isLoadingMore)
        assertNull(updated.errorMessage)
        assertEquals(false, updated.errorFromLoadMore)
    }

    @Test
    fun appendPageStopsOnRepeatedOrBlankCursor() {
        val cursor = HomeContinuation("token-1", "visitor-1")
        val state =
            AccountHomeState(
                sections = listOf(section("First")),
                continuation = cursor,
                pagesLoaded = 1,
            )

        val repeated = state.appendPage(cursor, RemoteHomePage(continuation = cursor))
        assertNull(repeated.continuation)
        assertEquals(2, repeated.pagesLoaded)

        val blank =
            state.appendPage(
                cursor,
                RemoteHomePage(continuation = HomeContinuation(" ", "visitor-1")),
            )
        assertNull(blank.continuation)
    }

    @Test
    fun appendPageIgnoresResultForStaleCursor() {
        val oldCursor = HomeContinuation("token-1", "visitor-1")
        val current = HomeContinuation("token-2", "visitor-2")
        val state =
            AccountHomeState(
                sections = listOf(section("Current")),
                continuation = current,
                isLoadingMore = true,
                pagesLoaded = 2,
            )

        val updated =
            state.appendPage(
                oldCursor,
                RemoteHomePage(
                    sections = listOf(section("Stale")),
                    continuation = HomeContinuation("token-3", "visitor-3"),
                ),
            )

        assertEquals(listOf("Current"), updated.sections.map { it.title })
        assertEquals(current, updated.continuation)
        assertEquals(2, updated.pagesLoaded)
        assertEquals(false, updated.isLoadingMore)
    }
}
