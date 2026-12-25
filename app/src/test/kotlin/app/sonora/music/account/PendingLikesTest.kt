package app.sonora.music.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PendingLikesTest {
    private val like = PendingLike("acct-a", "vid1", liked = true)
    private val unlike = PendingLike("acct-a", "vid1", liked = false)
    private val otherAccount = PendingLike("acct-b", "vid1", liked = true)

    @Test
    fun `codec round-trips and skips garbage`() {
        val entries = listOf(like, unlike.copy(videoId = "vid2"))
        assertEquals(entries, PendingLikesCodec.decode(PendingLikesCodec.encode(entries)))
        assertTrue(PendingLikesCodec.decode("").isEmpty())
        assertTrue(PendingLikesCodec.decode("garbage\nonly\ttwo").isEmpty())
        assertTrue(PendingLikesCodec.decode("acct-a\tvid1\tmaybe").isEmpty())
    }

    @Test
    fun `upsert latest wins per account and video`() {
        val afterLike = upsertPendingLike(emptyList(), like)
        val afterUnlike = upsertPendingLike(afterLike, unlike)

        assertEquals(listOf(unlike), afterUnlike)
        assertEquals(afterLike, upsertPendingLike(afterLike, PendingLike("", "vid9", true)))
        assertEquals(afterLike, upsertPendingLike(afterLike, PendingLike("acct-a", " ", true)))
    }

    @Test
    fun `remove and filter stay scoped to one account`() {
        val entries = listOf(like, otherAccount)

        assertEquals(listOf(otherAccount), removePendingLike(entries, "acct-a", "vid1"))
        assertEquals(entries, removePendingLike(entries, "acct-a", "vid-other"))
        assertEquals(listOf(like), pendingLikesForAccount(entries, "acct-a"))
        assertEquals(listOf(otherAccount), pendingLikesForAccount(entries, "acct-b"))
        assertTrue(pendingLikesForAccount(entries, "acct-c").isEmpty())
    }
}
