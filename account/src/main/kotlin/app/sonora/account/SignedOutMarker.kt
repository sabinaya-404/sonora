package app.sonora.account

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

/**
 * Detects signed-out account browse responses. InnerTubeX returns an unauthenticated
 * shell with `GFEEDBACK logged_in=0` and a sign-in message instead of an empty library.
 */
object SignedOutMarker {
    fun isSignedOut(root: JsonObject): Boolean {
        if (hasLoggedOutContext(root)) return true
        if (hasSignedOutFeedback(root)) return true
        if (hasSignInMessage(root)) return true
        return false
    }

    private fun hasLoggedOutContext(root: JsonObject): Boolean {
        var found = false
        visitObjects(root) { obj ->
            val context = obj["mainAppWebResponseContext"] as? JsonObject
            val loggedOut = context?.let { (it["loggedOut"] as? JsonPrimitive)?.booleanOrNull } == true
            if (loggedOut) found = true
            !found
        }
        return found
    }

    private fun hasSignedOutFeedback(root: JsonObject): Boolean {
        var found = false
        visitObjects(root) { obj ->
            val service = (obj["service"] as? JsonPrimitive)?.contentOrNull
            if (service == "GFEEDBACK") {
                val params = obj["params"] as? JsonArray
                val loggedOut =
                    params?.any { entry ->
                        val param = entry as? JsonObject ?: return@any false
                        val key = (param["key"] as? JsonPrimitive)?.contentOrNull
                        val value = (param["value"] as? JsonPrimitive)?.contentOrNull
                        key == "logged_in" && value == "0"
                    } == true
                if (loggedOut) {
                    found = true
                    return@visitObjects false
                }
            }
            true
        }
        return found
    }

    private fun hasSignInMessage(root: JsonObject): Boolean {
        var found = false
        visitObjects(root) { obj ->
            val message = obj["messageRenderer"] ?: return@visitObjects true
            if (containsKey(message, "signInEndpoint", depth = 0)) {
                found = true
                false
            } else {
                true
            }
        }
        return found
    }

    private fun containsKey(
        element: JsonElement,
        key: String,
        depth: Int,
    ): Boolean {
        if (depth > 12) return false
        return when (element) {
            is JsonObject -> {
                if (key in element) return true
                element.values.any { containsKey(it, key, depth + 1) }
            }

            is JsonArray -> element.any { containsKey(it, key, depth + 1) }
            else -> false
        }
    }

    private fun visitObjects(
        root: JsonObject,
        onObject: (JsonObject) -> Boolean,
    ) {
        val queue = ArrayDeque<JsonElement>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_VISITED) {
            visited++
            when (val current = queue.removeFirst()) {
                is JsonObject -> {
                    if (!onObject(current)) return
                    queue.addAll(current.values)
                }

                is JsonArray -> queue.addAll(current)
                else -> Unit
            }
        }
    }

    private const val MAX_VISITED = 200_000
}
