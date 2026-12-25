package app.sonora.music.account

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.os.Message
import android.util.Log
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.sonora.account.AccountTokenParser
import app.sonora.music.ChevronRightGlyph
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.json.JSONObject
import org.json.JSONTokener

private const val LOGIN_START_URL =
    "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"
private const val MUSIC_ORIGIN = "https://music.youtube.com"
private const val CONFIG_SCRIPT =
    """(function(){try{if(window.location.origin!=='https://music.youtube.com')return null;""" +
        """var c=(window.yt&&window.yt.config_)?window.yt.config_:{};return JSON.stringify({""" +
        """visitorData:c.VISITOR_DATA||null,dataSyncId:c.DATASYNC_ID||null,""" +
        """authUser:(c.SESSION_INDEX!==undefined&&c.SESSION_INDEX!==null)?String(c.SESSION_INDEX):null});}""" +
        """catch(e){return null;}})()"""

private enum class LoginMode {
    GOOGLE,
    TOKEN,
}

/**
 * Full-screen account sign-in: Google sign-in in a locked-down WebView with a manual
 * token import fallback. No JavaScript bridge is exposed and screenshots are blocked.
 * The caller owns the underlying account state; this screen only collects credentials.
 */
@Composable
internal fun AccountLoginScreen(
    state: AccountUiState,
    onClose: () -> Unit,
    onClearError: () -> Unit,
    onTokenLogin: (String) -> Unit,
    onCookieLogin: (cookie: String, visitorData: String?, dataSyncId: String?, authUser: String?) -> Unit,
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(LoginMode.GOOGLE) }
    var closedForSession by remember { mutableStateOf(false) }

    BackHandler { onClose() }

    DisposableEffect(Unit) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }

    val initialSuccessCount = remember { state.connectSuccessCount }
    LaunchedEffect(state.connectSuccessCount) {
        if (state.connectSuccessCount != initialSuccessCount && !closedForSession) {
            closedForSession = true
            onClose()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.semantics { contentDescription = "Back" },
                ) {
                    ChevronRightGlyph(
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.graphicsLayer { rotationZ = 180f },
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp),
                ) {
                    Text(
                        text = "Add an account",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Google · YouTube Music",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = {
                        mode = if (mode == LoginMode.GOOGLE) LoginMode.TOKEN else LoginMode.GOOGLE
                        onClearError()
                    },
                    enabled = !state.isConnecting,
                ) {
                    Text(if (mode == LoginMode.GOOGLE) "Use a token" else "Use Google sign-in")
                }
            }
            if (state.isConnecting) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Checking your account…",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
            state.connectErrorMessage?.let { message ->
                Text(
                    text = message,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                )
            }
            when (mode) {
                LoginMode.GOOGLE ->
                    WebSignInView(
                        isConnecting = state.isConnecting,
                        connectError = state.connectErrorMessage,
                        onCookieLogin = onCookieLogin,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
                LoginMode.TOKEN ->
                    TokenImportView(
                        state = state,
                        onClearError = onClearError,
                        onTokenLogin = onTokenLogin,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebSignInView(
    isConnecting: Boolean,
    connectError: String?,
    onCookieLogin: (cookie: String, visitorData: String?, dataSyncId: String?, authUser: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    val popups = remember { mutableSetOf<WebView>() }
    val captured = remember { AtomicBoolean(false) }
    val currentOnCookieLogin by rememberUpdatedState(onCookieLogin)
    val blockerInteraction = remember { MutableInteractionSource() }
    var progress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(connectError) {
        if (connectError != null) captured.set(false)
    }

    fun showBlockedNavigation(url: String) {
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase()?.takeIf(String::isNotBlank)
        Log.w("AccountLogin", "Blocked sign-in navigation to ${host ?: "unknown host"}")
        pageError =
            if (host != null) {
                "Sign-in tried to open an unsupported page (${host.take(64)}). Try again or use another account."
            } else {
                "Sign-in tried to open an unsupported page. Try again or use another account."
            }
    }

    // Google sometimes sets the YouTube cookies but leaves the sign-in page spinning after
    // the password step. Once the auth cookie exists, finish the redirect ourselves.
    LaunchedEffect(Unit) {
        var recoveryAttempted = false
        while (isActive) {
            delay(1000)
            val view = webView ?: continue
            val cookie = CookieManager.getInstance().getCookie(MUSIC_ORIGIN)
            val hasAuthCookie =
                !cookie.isNullOrBlank() && AccountTokenParser.hasSupportedAuthCookie(cookie)
            if (!hasAuthCookie) {
                recoveryAttempted = false
                continue
            }
            if (captured.get() || recoveryAttempted) continue
            val currentUrl = view.url.orEmpty()
            if (isYouTubeMusicPage(currentUrl) || !isAllowedLoginUrl(currentUrl)) continue
            recoveryAttempted = true
            view.loadUrl(LOGIN_START_URL)
        }
    }

    fun disposePopup(popup: WebView) {
        popups.remove(popup)
        runCatching { popup.disposeForLogin() }
    }

    fun captureLogin(view: WebView) {
        if (!isYouTubeMusicPage(view.url.orEmpty())) return
        if (!captured.compareAndSet(false, true)) return
        val cookie = CookieManager.getInstance().getCookie(MUSIC_ORIGIN)
        if (cookie.isNullOrBlank() || !AccountTokenParser.hasSupportedAuthCookie(cookie)) {
            // The session cookie may not be written yet; let a later page load retry.
            captured.set(false)
            return
        }
        view.evaluateJavascript(CONFIG_SCRIPT) { raw ->
            val config =
                runCatching {
                    val decoded = JSONTokener(raw).nextValue() as? String ?: return@runCatching null
                    JSONObject(decoded)
                }.getOrNull()
            fun clean(key: String): String? =
                config?.optString(key)?.trim()?.takeIf {
                    it.isNotEmpty() && it != "null" && it != "undefined"
                }
            currentOnCookieLogin(cookie, clean("visitorData"), clean("dataSyncId"), clean("authUser"))
        }
    }

    Box(modifier = modifier) {
        DisposableEffect(Unit) {
            onDispose {
                popups.toList().forEach { popup -> runCatching { popup.disposeForLogin() } }
                popups.clear()
                webView?.let { view -> runCatching { view.disposeForLogin() } }
                clearWebSignInCookies()
            }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            if (progress in 1..99) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            pageError?.let { message ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 8.dp, top = 4.dp),
                ) {
                    Text(
                        text = message,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            pageError = null
                            webView?.reload()
                        },
                    ) { Text("Retry") }
                }
            }
            if (connectError != null) {
                TextButton(
                    onClick = {
                        clearWebSignInCookies()
                        captured.set(false)
                        pageError = null
                        webView?.loadUrl(LOGIN_START_URL)
                    },
                    enabled = !isConnecting,
                    modifier = Modifier.padding(horizontal = 16.dp),
                ) { Text("Try another account") }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            webView = this
                            val loginWebView = this
                            settings.configureForLogin()
                            CookieManager.getInstance().apply {
                                setAcceptCookie(true)
                                setAcceptThirdPartyCookies(loginWebView, true)
                            }
                            webViewClient =
                                object : WebViewClient() {
                                    override fun onPageStarted(
                                        view: WebView,
                                        url: String?,
                                        favicon: Bitmap?,
                                    ) {
                                        super.onPageStarted(view, url, favicon)
                                        progress = 5
                                        pageError = null
                                    }

                                    override fun onPageFinished(view: WebView, url: String?) {
                                        super.onPageFinished(view, url)
                                        progress = 100
                                        if (isYouTubeMusicPage(url.orEmpty())) captureLogin(view)
                                    }

                                    override fun onReceivedError(
                                        view: WebView,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?,
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        if (request?.isForMainFrame != true) return
                                        progress = 100
                                        pageError =
                                            "Couldn't load the sign-in page. Check your connection and try again."
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView,
                                        request: WebResourceRequest,
                                    ): Boolean {
                                        if (!request.isForMainFrame) return false
                                        val url = request.url.toString()
                                        if (isAllowedLoginUrl(url)) return false
                                        showBlockedNavigation(url)
                                        return true
                                    }

                                    @Deprecated("Deprecated in Java")
                                    override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
                                        if (isAllowedLoginUrl(url)) return false
                                        showBlockedNavigation(url)
                                        return true
                                    }
                                }
                            webChromeClient =
                                object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
                                    }

                                    override fun onCreateWindow(
                                        view: WebView,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: Message,
                                    ): Boolean {
                                        val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                                        val popup = WebView(view.context)
                                        val handled = AtomicBoolean(false)
                                        fun forwardPopup(url: String) {
                                            if (!handled.compareAndSet(false, true)) return
                                            if (isAllowedLoginUrl(url)) {
                                                view.loadUrl(url)
                                            } else if (!url.equals("about:blank", ignoreCase = true)) {
                                                showBlockedNavigation(url)
                                            }
                                            view.post { disposePopup(popup) }
                                        }
                                        popup.settings.configureForLogin()
                                        popup.webViewClient =
                                            object : WebViewClient() {
                                                override fun onPageStarted(
                                                    popupView: WebView,
                                                    url: String?,
                                                    favicon: Bitmap?,
                                                ) {
                                                    super.onPageStarted(popupView, url, favicon)
                                                    if (url != null && !url.equals("about:blank", ignoreCase = true)) {
                                                        forwardPopup(url)
                                                    }
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    popupView: WebView,
                                                    request: WebResourceRequest,
                                                ): Boolean {
                                                    if (!request.isForMainFrame) return false
                                                    forwardPopup(request.url.toString())
                                                    return true
                                                }
                                            }
                                        popups += popup
                                        transport.webView = popup
                                        resultMsg.sendToTarget()
                                        return true
                                    }
                                }
                            loadUrl(LOGIN_START_URL)
                        }
                    },
                )
                if (isConnecting) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                            .clickable(
                                interactionSource = blockerInteraction,
                                indication = null,
                                onClick = {},
                            ),
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun WebSettings.configureForLogin() {
    javaScriptEnabled = true
    domStorageEnabled = true
    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    allowFileAccess = false
    allowContentAccess = false
    setSupportMultipleWindows(true)
    javaScriptCanOpenWindowsAutomatically = true
    cacheMode = WebSettings.LOAD_DEFAULT
    setSupportZoom(true)
    builtInZoomControls = true
    displayZoomControls = false
}

private fun WebView.disposeForLogin() {
    stopLoading()
    clearHistory()
    clearFormData()
    removeAllViews()
    destroy()
}

@Composable
private fun TokenImportView(
    state: AccountUiState,
    onClearError: () -> Unit,
    onTokenLogin: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Kept in memory only so the secret is never written to saved instance state.
    var tokenInput by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Text(
            text = "Paste an account token",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = "Use a YouTube Music cookie exported from a browser where you're signed in, or the " +
                "token block other music clients export. A raw cookie string, a Netscape cookie line, " +
                "and a JSON cookie export also work.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        OutlinedTextField(
            value = tokenInput,
            onValueChange = {
                tokenInput = it
                onClearError()
            },
            label = { Text("Account token") },
            placeholder = { Text("***INNERTUBE COOKIE*** …") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = false,
            minLines = 4,
            maxLines = 8,
            enabled = !state.isConnecting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
        )
        Text(
            text = "Only paste a token you exported yourself. It grants full access to the account, " +
                "including its playlists and library. Sonora stores it encrypted on this device and " +
                "never logs it.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp),
        )
        Button(
            onClick = {
                val input = tokenInput
                tokenInput = ""
                onTokenLogin(input)
            },
            enabled = tokenInput.isNotBlank() && !state.isConnecting,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp),
        ) {
            Text(if (state.isConnecting) "Checking…" else "Connect account")
        }
        if (state.isConnecting) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
