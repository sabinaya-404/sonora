package app.sonora.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AccountSessionCodecTest {
    @Test
    fun roundTripKeepsSessionAndRedactsSecretsInToString() {
        val session =
            AccountSession(
                cookie = "SAPISID=fake-auth; PREF=hl=en",
                visitorData = "visitor",
                dataSyncId = "sync",
                authUser = "1",
                delegatedSessionId = "page",
                profile = AccountProfile("Test User", "test@example.com", "@test", "https://example.test/pfp"),
            )

        val encoded = AccountSessionCodec.encode(session)
        val decoded = requireNotNull(AccountSessionCodec.decode(encoded))

        assertEquals(session, decoded)
        assertFalse(session.toString().contains("fake-auth"))
        assertFalse(session.toString().contains("SAPISID"))
        assertNull(AccountSessionCodec.decode("""{"version":1,"cookie":""}"""))
        assertNull(AccountSessionCodec.decode("not json"))
    }
}
