package app.sonora.music.account

import java.net.URI

/**
 * Navigation policy for the Google sign-in WebView: HTTPS only, no credentials in the
 * URL, and the Play Store host is blocked so an app-store intent never replaces login.
 */
internal fun isAllowedLoginUrl(url: String): Boolean {
    val uri = runCatching { URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    val host = uri.host?.lowercase().orEmpty()
    if (host.isEmpty()) return false
    if (uri.rawUserInfo != null) return false
    val port = uri.port
    if (port != -1 && port != 443) return false
    if (host == "play.google.com" || host.endsWith(".play.google.com")) return false
    return true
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
