package app.sonora.account

data class AccountProfile(
    val name: String,
    val email: String? = null,
    val channelHandle: String? = null,
    val thumbnailUrl: String? = null,
)

/** Authenticated YouTube Music web session. The cookie is a bearer credential: never log it plainly. */
data class AccountSession(
    val cookie: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val authUser: String = "0",
    val delegatedSessionId: String? = null,
    val profile: AccountProfile? = null,
) {
    /** Stable account identity for account-scoped local records such as pending likes. */
    fun syncKey(): String? =
        dataSyncId?.trim()?.takeIf(String::isNotBlank)
            ?: profile?.email?.trim()?.takeIf(String::isNotBlank)

    override fun toString(): String =
        "AccountSession(profile=$profile, authenticated=${cookie.isNotBlank()})"
}

/** A YouTube Music channel identity reduced from an InnerTube accounts-list response. */
data class RemoteAccountIdentity(
    val name: String,
    val isSelected: Boolean,
    val pageId: String? = null,
    val dataSyncId: String? = null,
)

/** Manual token import input. Secrets stay out of [toString]. */
data class ParsedAccountToken(
    val cookie: String,
    val visitorData: String? = null,
    val dataSyncId: String? = null,
    val authUser: String? = null,
) {
    override fun toString(): String =
        "ParsedAccountToken(hasVisitorData=${!visitorData.isNullOrBlank()}, " +
            "hasDataSyncId=${!dataSyncId.isNullOrBlank()}, authenticated=${cookie.isNotBlank()})"
}
