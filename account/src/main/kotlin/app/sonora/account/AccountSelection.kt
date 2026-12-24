package app.sonora.account

/**
 * Adapted from Metrolist (https://github.com/MetrolistGroup/Metrolist),
 * shared/src/commonMain/kotlin/com/metrolist/shared/auth/AccountSelection.kt.
 * Licensed under GPL-3.0. Modified for Sonora: operates on Sonora's
 * [RemoteAccountIdentity] instead of InnerTubeX response models.
 */
internal fun RemoteAccountIdentity.selectionDataSyncId(currentDataSyncId: String): String? =
    currentDataSyncId
        .takeIf { isSelected }
        ?.let(AccountTokenParser::sanitizeDataSyncId)
        ?.takeIf(String::isNotBlank)
        ?: dataSyncId?.let(AccountTokenParser::sanitizeDataSyncId)?.takeIf(String::isNotBlank)
        ?: pageId?.takeIf(String::isNotBlank)

internal fun activeAccountDataSyncId(
    currentDataSyncId: String,
    accounts: List<RemoteAccountIdentity>,
): String =
    AccountTokenParser.sanitizeDataSyncId(currentDataSyncId).takeIf(String::isNotBlank)
        ?: accounts.firstOrNull { it.isSelected }?.selectionDataSyncId(currentDataSyncId)
        ?: accounts.singleOrNull()?.selectionDataSyncId(currentDataSyncId)
        ?: currentDataSyncId

internal fun delegatedSessionIdFromDataSyncId(rawDataSyncId: String): String? {
    val raw = rawDataSyncId.trim()
    if ("||" !in raw) return null
    val page = raw.substringBefore("||").trim()
    return page.takeIf { it.isNotEmpty() && raw.substringAfter("||").isNotBlank() }
}

internal fun delegatedSessionIdFor(
    dataSyncId: String,
    accounts: List<RemoteAccountIdentity>,
): String? {
    val identity =
        AccountTokenParser.sanitizeDataSyncId(dataSyncId).takeIf(String::isNotBlank) ?: return null
    val account = accounts.firstOrNull { it.selectionDataSyncId("") == identity } ?: return null
    val token = account.dataSyncId?.trim().orEmpty()
    return if ("||" in token) {
        delegatedSessionIdFromDataSyncId(token).orEmpty()
    } else {
        account.pageId?.trim().orEmpty()
    }
}
