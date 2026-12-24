package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Message
import android.webkit.CookieManager
import android.webkit.HttpAuthHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.Profile
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.data.ProxyConfigState

data class BrowserTabCallbacks(
    val onUrlChanged: (tabId: String, url: String, canGoBack: Boolean) -> Unit,
    val onProgressChanged: (tabId: String, progress: Int) -> Unit,
    val onErrorChanged: (tabId: String, errorMessage: String?) -> Unit,
    val onFileChooser: (ValueCallback<Array<Uri>>) -> Boolean,
    val getProxyConfig: () -> ProxyConfigState,
    val getDarkMode: () -> Boolean,
    val getDesktopMode: () -> Boolean
)

class MultiAccountBrowserManager(
    private val context: Context,
    private val callbacks: BrowserTabCallbacks
) {
    private val webViews = linkedMapOf<String, WebView>()
    private val profileNames = linkedMapOf<String, String>()
    private val multiProfileSupported: Boolean = runCatching {
        WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
    }.getOrDefault(false)

    private fun profileNameFor(tabId: String): String {
        val safe = tabId.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "acc_1" }
        return "elite_profile_$safe"
    }

    private fun cookieManagerFor(tabId: String): CookieManager {
        if (multiProfileSupported) {
            val profileName = profileNames[tabId] ?: profileNameFor(tabId)
            val cm = runCatching {
                ProfileStore.getInstance().getProfile(profileName)?.cookieManager
            }.getOrNull()
            if (cm != null) return cm
        }
        return CookieManager.getInstance()
    }

    fun urlForFacebookMode(mode: String): String {
        return when (mode) {
            "Facebook Reg" -> "https://limited.facebook.com/reg/"
            "Facebook Basic" -> "https://mbasic.facebook.com/"
            "Facebook Desktop" -> "https://www.facebook.com/"
            else -> "https://m.facebook.com/"
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun getOrCreateWebView(tabId: String, initialUrl: String): WebView {
        webViews[tabId]?.let { existing ->
            return existing
        }

        val webView = WebView(context)
        if (multiProfileSupported) {
            val pName = profileNameFor(tabId)
            runCatching {
                WebViewCompat.setProfile(webView, pName)
                profileNames[tabId] = pName
            }
        }

        webView.setBackgroundColor(AndroidColor.parseColor("#060913"))
        webView.isVerticalScrollBarEnabled = true
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = WebView.OVER_SCROLL_NEVER

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.setSupportMultipleWindows(false)
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.cacheMode = WebSettings.LOAD_DEFAULT
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        applyUserAgent(webView, callbacks.getDesktopMode())

        runCatching {
            val cm = cookieManagerFor(tabId)
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(webView, true)
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(tabId, newProgress.coerceIn(0, 100))
                if (newProgress >= 75 && callbacks.getDarkMode()) {
                    injectDarkModeCss(view)
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                return callbacks.onFileChooser(filePathCallback)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView = view
                resultMsg.sendToTarget()
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val scheme = request?.url?.scheme?.lowercase().orEmpty()
                return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url.orEmpty()
                callbacks.onUrlChanged(tabId, safeUrl, view?.canGoBack() == true)
                callbacks.onProgressChanged(tabId, 100)
                if (callbacks.getDarkMode()) {
                    injectDarkModeCss(view)
                } else {
                    removeDarkModeCss(view)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    val desc = error?.description?.toString()?.ifBlank { "Unable to load page" }
                        ?: "Unable to load page"
                    callbacks.onErrorChanged(tabId, desc)
                }
            }

            override fun onReceivedHttpAuthRequest(
                view: WebView?,
                handler: HttpAuthHandler?,
                host: String?,
                realm: String?
            ) {
                if (handler == null) return
                val proxy = callbacks.getProxyConfig()
                if (proxy.enabled && proxy.username.isNotBlank()) {
                    handler.proceed(proxy.username, proxy.password)
                } else {
                    handler.cancel()
                }
            }
        }

        val target = initialUrl.ifBlank { "https://m.facebook.com/" }
        webView.loadUrl(target)
        webViews[tabId] = webView
        return webView
    }

    private fun applyUserAgent(webView: WebView, desktop: Boolean) {
        webView.settings.userAgentString = if (desktop) DESKTOP_UA else MOBILE_UA
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
    }

    fun updateDarkMode(enabled: Boolean) {
        webViews.values.forEach { view ->
            if (enabled) injectDarkModeCss(view) else removeDarkModeCss(view)
        }
    }

    fun updateDesktopMode(enabled: Boolean) {
        webViews.values.forEach { view ->
            applyUserAgent(view, enabled)
            val current = view.url.orEmpty()
            if (current.contains("facebook.com")) {
                val next = if (enabled) {
                    current.replace("://m.facebook.com", "://www.facebook.com")
                        .replace("://mbasic.facebook.com", "://www.facebook.com")
                } else {
                    current.replace("://www.facebook.com", "://m.facebook.com")
                }
                view.loadUrl(next)
            } else {
                view.reload()
            }
        }
    }

    fun loadModeOnTab(tabId: String, mode: String) {
        val url = urlForFacebookMode(mode)
        callbacks.onErrorChanged(tabId, null)
        webViews[tabId]?.loadUrl(url)
    }

    fun loadUrlOnTab(tabId: String, url: String) {
        callbacks.onErrorChanged(tabId, null)
        webViews[tabId]?.loadUrl(url)
    }

    fun evaluateJs(tabId: String, script: String, onResult: (String) -> Unit) {
        val view = webViews[tabId]
        if (view == null) {
            onResult("NO_VIEW")
            return
        }
        view.post {
            runCatching {
                view.evaluateJavascript(script) { raw ->
                    val cleaned = raw
                        ?.trim()
                        ?.removeSurrounding("\"")
                        ?.replace("\\\"", "\"")
                        ?.replace("\\\\", "\\")
                        .orEmpty()
                    onResult(cleaned)
                }
            }.onFailure {
                onResult("JS_ERROR")
            }
        }
    }

    fun reloadTab(tabId: String) {
        callbacks.onErrorChanged(tabId, null)
        webViews[tabId]?.reload()
    }

    fun goBackTab(tabId: String): Boolean {
        val view = webViews[tabId] ?: return false
        return if (view.canGoBack()) {
            view.goBack()
            true
        } else {
            false
        }
    }

    fun copyPlainText(text: String, label: String = "SN Tools"): Boolean {
        if (text.isBlank()) return false
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        return true
    }

    fun getCookiesForTab(tabId: String): String {
        val url = webViews[tabId]?.url?.takeIf { it.startsWith("http") } ?: "https://m.facebook.com/"
        val cm = cookieManagerFor(tabId)
        val primary = runCatching { cm.getCookie(url) }.getOrNull().orEmpty()
        val fb = runCatching { cm.getCookie("https://www.facebook.com/") }.getOrNull().orEmpty()
        return primary.ifBlank { fb }
    }

    fun getUidForTab(tabId: String): String {
        val cookies = getCookiesForTab(tabId)
        val match = Regex("""(?:^|;\s*)c_user=(\d+)""").find(cookies)
        return match?.groupValues?.getOrNull(1).orEmpty()
    }

    fun clearTabData(tabId: String, reloadUrl: String) {
        val view = webViews[tabId]
        runCatching {
            val cm = cookieManagerFor(tabId)
            cm.removeAllCookies(null)
            cm.flush()
        }
        view?.apply {
            clearCache(true)
            clearHistory()
            clearFormData()
            evaluateJavascript(
                "try{localStorage.clear();sessionStorage.clear();}catch(e){}",
                null
            )
            callbacks.onErrorChanged(tabId, null)
            loadUrl(reloadUrl)
        }
    }

    fun clearAllTabsData(tabIds: List<String>, reloadUrl: String) {
        tabIds.forEach { id -> clearTabData(id, reloadUrl) }
    }

    fun destroyTab(tabId: String) {
        val view = webViews.remove(tabId)
        view?.apply {
            stopLoading()
            webChromeClient = null
            webViewClient = WebViewClient()
            removeAllViews()
            destroy()
        }
        val pName = profileNames.remove(tabId)
        if (multiProfileSupported && !pName.isNullOrBlank()) {
            runCatching {
                ProfileStore.getInstance().deleteProfile(pName)
            }
        }
    }

    fun releaseAll() {
        val keys = webViews.keys.toList()
        keys.forEach { id ->
            val view = webViews.remove(id)
            view?.apply {
                stopLoading()
                removeAllViews()
                destroy()
            }
        }
        profileNames.clear()
    }

    private fun injectDarkModeCss(view: WebView?) {
        view ?: return
        val js = """
            (function(){
              var id = 'elite-dark-style';
              if (document.getElementById(id)) return;
              var st = document.createElement('style');
              st.id = id;
              st.innerHTML = 'html{filter:invert(0.92) hue-rotate(180deg)!important;background:#0a0f1c!important;}img,video,picture,svg,canvas{filter:invert(1) hue-rotate(180deg)!important;}';
              (document.head || document.documentElement).appendChild(st);
            })();
        """.trimIndent()
        view.evaluateJavascript(js, null)
    }

    private fun removeDarkModeCss(view: WebView?) {
        view ?: return
        view.evaluateJavascript(
            "(function(){var e=document.getElementById('elite-dark-style');if(e)e.remove();})();",
            null
        )
    }

    companion object {
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    }
}
