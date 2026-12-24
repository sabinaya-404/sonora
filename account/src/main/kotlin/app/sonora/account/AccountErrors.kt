package app.sonora.account

sealed class AccountError(message: String) : Exception(message) {
    data object SignedOut : AccountError("Sign-in required")

    data object SessionExpired : AccountError("Session expired")

    data object InvalidToken : AccountError("Could not read the account token")

    data class Http(
        val operation: String,
        val status: Int,
    ) : AccountError("$operation failed with HTTP $status")

    data object Network : AccountError("Network unavailable")

    data object InvalidResponse : AccountError("Unexpected account response")
}
