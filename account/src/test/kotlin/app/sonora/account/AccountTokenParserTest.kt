package app.sonora.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTokenParserTest {
    @Test
    fun parsesStructuredTokenWithSupportedCookie() {
        val token =
            """
            ***INNERTUBE COOKIE*** =SAPISID=fake-sapisid; VISITOR_INFO1_LIVE=visitor-cookie
            ***VISITOR DATA*** =Cgtfake%3D%3D
            ***DATASYNC ID*** =12345||67890
            ***AUTH USER*** =2
            """.trimIndent()

        val parsed = requireNotNull(AccountTokenParser.parse(token))

        assertTrue(parsed.cookie.contains("SAPISID=fake-sapisid"))
        assertEquals("Cgtfake%3D%3D", parsed.visitorData)
        assertEquals("12345", parsed.dataSyncId)
        assertEquals("2", parsed.authUser)
        assertFalse(parsed.toString().contains("fake-sapisid"))
    }

    @Test
    fun parsesRawCookieString() {
        val parsed = requireNotNull(AccountTokenParser.parse("Cookie: __Secure-3PAPISID=fake-auth; PREF=hl=en"))

        assertEquals("__Secure-3PAPISID=fake-auth; PREF=hl=en", parsed.cookie)
        assertNull(parsed.visitorData)
        assertEquals("0", parsed.authUser ?: "0")
    }

    @Test
    fun parsesJsonCookieExportAndIgnoresOtherDomains() {
        val json =
            """
            {
              "cookies": [
                {"domain": ".example.com", "name": "SAPISID", "value": "wrong-domain"},
                {"domain": ".youtube.com", "name": "SAPISID", "value": "fake-auth"},
                {"domain": "music.youtube.com", "name": "PREF", "value": "hl=en"}
              ]
            }
            """.trimIndent()

        val parsed = requireNotNull(AccountTokenParser.parse(json))

        assertEquals("SAPISID=fake-auth; PREF=hl=en", parsed.cookie)
    }

    @Test
    fun parsesNetscapeCookieLine() {
        val line = ".youtube.com\tTRUE\t/\tTRUE\t2147483647\tSAPISID\tfake-auth"

        val parsed = requireNotNull(AccountTokenParser.parse(line))

        assertEquals("SAPISID=fake-auth", parsed.cookie)
    }

    @Test
    fun rejectsCookieWithoutSupportedAuthName() {
        assertNull(AccountTokenParser.parse("VISITOR_INFO1_LIVE=visitor; PREF=hl=en"))
        assertFalse(AccountTokenParser.hasSupportedAuthCookie("SAPISID=; __Secure-1PAPISID="))
        assertTrue(AccountTokenParser.hasSupportedAuthCookie("__Secure-1PAPISID=fake"))
    }

    @Test
    fun rejectsStructuredTokenWithoutCookie() {
        assertNull(AccountTokenParser.parse("***VISITOR DATA*** =visitor-data"))
    }
}
