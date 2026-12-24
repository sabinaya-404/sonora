package app.sonora.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Adapted from Metrolist (https://github.com/MetrolistGroup/Metrolist),
 * shared/src/commonMain/kotlin/com/metrolist/shared/ui/TokenLoginScreen.kt and
 * shared/src/commonMain/kotlin/com/metrolist/shared/auth/AuthManager.kt.
 * Licensed under GPL-3.0. Modified for Sonora: trimmed to token parsing and
 * auth-cookie validation without Compose or account settings code.
 */
object AccountTokenParser {
    private val COOKIE_REGEX =
        Regex(
            """\*\*\*INNERTUBE COOKIE\*\*\*[ \t]*=?[ \t]*(.*?)(?=\n\*\*\*|$)""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
    private val VISITOR_DATA_REGEX =
        Regex(
            """\*\*\*VISITOR DATA\*\*\*[ \t]*=?[ \t]*(.*?)(?=\n\*\*\*|$)""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
    private val DATASYNC_ID_REGEX =
        Regex(
            """\*\*\*DATASYNC ID\*\*\*[ \t]*=?[ \t]*(.*?)(?=\n\*\*\*|$)""",
            setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE),
        )
    private val AUTH_USER_REGEX =
        Regex(
            """(?:\*\*\*AUTH USER\*\*\*|x-goog-authuser|X-Goog-AuthUser|SESSION_INDEX)["']?\s*[:=]?\s*["']?([0-9]+)""",
            setOf(RegexOption.IGNORE_CASE),
        )
    private val cookieNamePattern = Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")
    private val supportedAuthCookieNames = listOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

    fun hasSupportedAuthCookie(cookie: String): Boolean {
        if (cookie.isBlank()) return false
        val parsed = parseCookiePairs(cookie) ?: return false
        return supportedAuthCookieNames.any { name -> !parsed[name].isNullOrEmpty() }
    }

    private fun parseCookiePairs(cookie: String): Map<String, String>? {
        val normalized = cookie.filterNot { it == '\r' || it == '\n' || it == '\t' }
        if (normalized.any { it.isISOControl() }) return null
        val body =
            normalized
                .trim()
                .let { if (it.startsWith("Cookie:", ignoreCase = true)) it.substringAfter(':').trim() else it }
        return body
            .split(';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .associate { part ->
                val separator = part.indexOf('=')
                if (separator < 0) {
                    part to ""
                } else {
                    part.substring(0, separator).trim() to part.substring(separator + 1).trim()
                }
            }
    }

    /** Accepts structured token blocks, raw cookie headers, JSON cookie exports, and Netscape cookie lines. */
    fun parse(input: String): ParsedAccountToken? {
        val token = input.trim()
        if (token.isEmpty()) return null
        val isStructured = token.contains("***")
        val cookie =
            COOKIE_REGEX
                .find(token)
                ?.groupValues
                ?.get(1)
                ?.let(::sanitizeCookie)
                ?: if (!isStructured) sanitizeCookie(token) else ""
        if (cookie.isBlank() || !hasSupportedAuthCookie(cookie)) return null
        return ParsedAccountToken(
            cookie = cookie,
            visitorData = VISITOR_DATA_REGEX.find(token)?.groupValues?.get(1)?.let(::sanitizeVisitorData),
            dataSyncId = DATASYNC_ID_REGEX.find(token)?.groupValues?.get(1)?.let(::sanitizeDataSyncId),
            authUser = AUTH_USER_REGEX.find(token)?.groupValues?.get(1)?.let(::sanitizeAuthUser),
        )
    }

    fun sanitizeCookie(cookie: String): String = normalizeCookieInput(cookie).removeSuffix(";").trim()

    private fun normalizeCookieInput(input: String): String {
        val value = input.trim()
        if (value.isEmpty()) return ""

        val jsonCookies =
            runCatching {
                val root = Json.parseToJsonElement(value)
                val cookies =
                    when (root) {
                        is JsonArray -> root
                        is JsonObject -> root["cookies"] as? JsonArray ?: return@runCatching null
                        else -> return@runCatching null
                    }
                cookies
                    .mapNotNull { element ->
                        val cookie = element.jsonObject
                        val domain = cookie["domain"]?.jsonPrimitive?.contentOrNull
                        if (!isYouTubeCookieDomain(domain)) return@mapNotNull null
                        val name = cookie["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                        val cookieValue = cookie["value"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        cookieEntry(name, cookieValue)
                    }
            }.getOrNull()
        if (jsonCookies != null) return jsonCookies.joinToString("; ")

        val headerCookies = mutableListOf<String>()
        val netscapeCookies = mutableListOf<String>()
        value.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.startsWith("Cookie:", ignoreCase = true) -> {
                    line
                        .substringAfter(':')
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?.let(headerCookies::add)
                }

                line.startsWith("Set-Cookie:", ignoreCase = true) -> {
                    line
                        .substringAfter(':')
                        .substringBefore(';')
                        .trim()
                        .takeIf(String::isNotBlank)
                        ?.let(headerCookies::add)
                }

                line.count { it == '\t' } >= 6 -> {
                    val fields = line.split('\t')
                    val domain = fields.firstOrNull()?.removePrefix("#HttpOnly_")
                    if (!isYouTubeCookieDomain(domain)) return@forEach
                    val name = fields.getOrNull(fields.lastIndex - 1)?.trim().orEmpty()
                    val cookieValue = fields.lastOrNull()?.trim().orEmpty()
                    cookieEntry(name, cookieValue)?.let(netscapeCookies::add)
                }
            }
        }
        if (headerCookies.isNotEmpty()) return headerCookies.joinToString("; ")
        if (netscapeCookies.isNotEmpty()) return netscapeCookies.joinToString("; ")

        return value
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
            .trim()
    }

    private fun cookieEntry(
        name: String?,
        value: String?,
    ): String? {
        if (name.isNullOrBlank() || !cookieNamePattern.matches(name) || value == null) return null
        if (value.any { it <= '\u001F' || it == '\u007F' || it == ';' }) return null
        return "$name=$value"
    }

    private fun isYouTubeCookieDomain(domain: String?): Boolean {
        val normalized = domain?.trim()?.removePrefix(".")?.lowercase() ?: return false
        return normalized == "youtube.com" || normalized.endsWith(".youtube.com")
    }

    fun sanitizeDataSyncId(dataSyncId: String): String =
        dataSyncId
            .trim()
            .substringBefore("||")
            .ifBlank { dataSyncId.trim().substringAfter("||", "").trim() }

    fun sanitizeVisitorData(visitorData: String): String =
        visitorData.filterNot(Char::isWhitespace).removePrefix("=")

    fun sanitizeAuthUser(authUser: String): String = authUser.filter { it.isDigit() }.ifBlank { "0" }
}
