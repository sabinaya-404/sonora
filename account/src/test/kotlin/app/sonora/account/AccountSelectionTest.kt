package app.sonora.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountSelectionTest {
    private val personal =
        RemoteAccountIdentity(
            name = "Personal",
            isSelected = false,
            pageId = null,
            dataSyncId = "222",
        )
    private val brand =
        RemoteAccountIdentity(
            name = "Brand",
            isSelected = true,
            pageId = "333",
            dataSyncId = "333||222",
        )

    @Test
    fun picksSelectedAccountIdentityAndBrandPageId() {
        assertEquals("333", activeAccountDataSyncId("", listOf(personal, brand)))
        assertEquals("333", delegatedSessionIdFor("333", listOf(personal, brand)))
        assertEquals("333", delegatedSessionIdFromDataSyncId("333||222"))
    }

    @Test
    fun personalAccountHasNoDelegatedPageId() {
        assertNull(delegatedSessionIdFromDataSyncId("222"))
        assertNull(delegatedSessionIdFromDataSyncId("222||"))
        assertEquals("", delegatedSessionIdFor("222", listOf(personal, brand)))
        assertNull(delegatedSessionIdFor("999", listOf(personal, brand)))
    }
}
