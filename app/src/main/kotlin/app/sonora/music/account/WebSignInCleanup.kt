package app.sonora.music.account

import android.webkit.CookieManager
import android.webkit.WebStorage

/** Removes cookies and web storage left behind by the Google sign-in WebView. */
internal fun clearWebSignInCookies() {
    runCatching {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
    }
}
