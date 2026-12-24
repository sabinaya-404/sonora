package app.sonora.account

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Serializes [AccountSession] for encrypted at-rest storage. Never write this output unencrypted. */
object AccountSessionCodec {
    private const val VERSION = 1

    fun encode(session: AccountSession): String =
        buildJsonObject {
            put("version", VERSION)
            put("cookie", session.cookie)
            session.visitorData?.let { put("visitorData", it) }
            session.dataSyncId?.let { put("dataSyncId", it) }
            put("authUser", session.authUser)
            session.delegatedSessionId?.let { put("delegatedSessionId", it) }
            session.profile?.let { profile ->
                put(
                    "profile",
                    buildJsonObject {
                        put("name", profile.name)
                        profile.email?.let { put("email", it) }
                        profile.channelHandle?.let { put("channelHandle", it) }
                        profile.thumbnailUrl?.let { put("thumbnailUrl", it) }
                    },
                )
            }
        }.toString()

    fun decode(text: String): AccountSession? =
        runCatching {
            val root = Json.parseToJsonElement(text).jsonObject
            if (root.int("version") != VERSION) return null
            val cookie = root.string("cookie")?.takeIf(String::isNotBlank) ?: return null
            val profile =
                (root["profile"] as? JsonObject)?.let { obj ->
                    val name = obj.string("name")?.takeIf(String::isNotBlank) ?: return null
                    AccountProfile(
                        name = name,
                        email = obj.string("email"),
                        channelHandle = obj.string("channelHandle"),
                        thumbnailUrl = obj.string("thumbnailUrl"),
                    )
                }
            AccountSession(
                cookie = cookie,
                visitorData = root.string("visitorData"),
                dataSyncId = root.string("dataSyncId"),
                authUser = root.string("authUser") ?: "0",
                delegatedSessionId = root.string("delegatedSessionId"),
                profile = profile,
            )
        }.getOrNull()

    private fun JsonObject.string(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull
}
