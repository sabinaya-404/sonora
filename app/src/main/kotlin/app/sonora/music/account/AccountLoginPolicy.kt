package app.sonora.music.account

import java.net.URI

private val allowedLoginHosts = setOf(
    "accounts.google.com",
    "accounts.youtube.com",
    "consent.youtube.com",
    "music.youtube.com",
    "myaccount.google.com",
)

/**
 * Navigation policy for the Google sign-in WebView: HTTPS on the default port, no
 * credentials in the URL, and only Google or YouTube Music sign-in hosts.
 */
internal fun isAllowedLoginUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase().orEmpty()
    if (uri.rawUserInfo != null) return false
    val port = uri.port
    if (port != -1 && port != 443) return false
    return host in allowedLoginHosts
}

internal fun isYouTubeMusicPage(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    val port = uri.port
    return scheme == "https" &&
        host == "music.youtube.com" &&
        (port == -1 || port == 443) &&
        uri.rawUserInfo == null
}
