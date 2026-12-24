package app.sonora.music.account

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountLoginPolicyTest {
    @Test
    fun allowsGoogleAndWorkspaceHttpsHosts() {
        assertTrue(isAllowedLoginUrl("https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"))
        assertTrue(isAllowedLoginUrl("https://music.youtube.com/"))
        assertTrue(isAllowedLoginUrl("https://login.microsoftonline.com/common/oauth2/authorize"))
        assertTrue(isAllowedLoginUrl("https://accounts.google.com:443/signin"))
    }

    @Test
    fun blocksPlayStoreHostAndSubdomains() {
        assertFalse(isAllowedLoginUrl("https://play.google.com/store/apps/details?id=com.google.android.youtube"))
        assertFalse(isAllowedLoginUrl("https://music.play.google.com/"))
    }

    @Test
    fun blocksNonHttpsAndMalformedUrls() {
        assertFalse(isAllowedLoginUrl("http://accounts.google.com/ServiceLogin"))
        assertFalse(isAllowedLoginUrl("intent://music.youtube.com/#Intent;scheme=https;end"))
        assertFalse(isAllowedLoginUrl("market://details?id=com.google.android.youtube"))
        assertFalse(isAllowedLoginUrl("file:///sdcard/secret.html"))
        assertFalse(isAllowedLoginUrl("javascript:alert(1)"))
        assertFalse(isAllowedLoginUrl("https://user:pass@accounts.google.com/"))
        assertFalse(isAllowedLoginUrl("https://accounts.google.com:8443/signin"))
        assertFalse(isAllowedLoginUrl("not a url"))
        assertFalse(isAllowedLoginUrl(""))
    }

    @Test
    fun identifiesOnlyMusicHomePage() {
        assertTrue(isYouTubeMusicPage("https://music.youtube.com/"))
        assertTrue(isYouTubeMusicPage("https://music.youtube.com/library"))
        assertFalse(isYouTubeMusicPage("https://music.youtube.com.evil.test/"))
        assertFalse(isYouTubeMusicPage("https://accounts.google.com/"))
        assertFalse(isYouTubeMusicPage("http://music.youtube.com/"))
    }
}
