package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.CoralPink
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldSpark
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LavenderMist
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MintNeon
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PeachWarm
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SkyIce
import com.example.ui.theme.SoftGray

@SuppressLint("ClickableViewAccessibility")
@Composable
fun FacebookPaneView(
    paneIndex: Int,
    totalPanes: Int,
    isCompactWidth: Boolean,
    isMultiSyncEnabled: Boolean,
    isLastActive: Boolean,
    manager: MultiAccountManager,
    onPaneTouched: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress = manager.paneLoadingProgress[paneIndex] ?: 100
    val errorText = manager.paneErrors[paneIndex]
    val isLoading = progress in 1..99
    val paneGen = manager.paneWebViewGenerations[paneIndex] ?: 0

    val borderColor = when {
        totalPanes == 1 -> Color.Transparent
        isMultiSyncEnabled && isLastActive -> EmeraldSuccess
        isMultiSyncEnabled -> ElectricBlue.copy(alpha = 0.55f)
        isLastActive -> ElectricBlueBright
        else -> HairlineBorder
    }

    LaunchedEffect(isCompactWidth) {
        manager.updatePaneDensity(paneIndex, isCompactWidth)
    }

    DisposableEffect(paneIndex) {
        onDispose {
            manager.unregisterWebView(paneIndex)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (totalPanes > 1) {
                    Modifier.border(
                        BorderStroke(1.5.dp, borderColor),
                        shape = RoundedCornerShape(6.dp)
                    )
                } else {
                    Modifier
                }
            ),
        shape = if (totalPanes > 1) RoundedCornerShape(6.dp) else RoundedCornerShape(0.dp),
        color = MidnightBg
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact header bar when multiple panes are visible
            if (totalPanes > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (totalPanes >= 4) 26.dp else 30.dp)
                        .background(ObsidianSurface)
                        .clickable { onPaneTouched(paneIndex) }
                        .padding(horizontal = if (totalPanes >= 4) 7.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isMultiSyncEnabled) EmeraldSuccess else ElectricBlueBright
                                )
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "FB #${paneIndex + 1}",
                            color = if (isLastActive) GoldSpark else SkyIce,
                            fontFamily = DisplayFontFamily,
                            fontSize = if (totalPanes >= 4) 10.sp else 11.sp,
                            fontWeight = if (isLastActive) FontWeight.Bold else FontWeight.Medium
                        )
                        if (isLastActive && totalPanes < 6) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isMultiSyncEnabled) "SYNC" else "ACTIVE",
                                color = if (isMultiSyncEnabled) MintNeon else CyanGlow,
                                fontFamily = BodyFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { manager.goBackPane(paneIndex) }
                                .testTag("pane_${paneIndex}_back"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back pane ${paneIndex + 1}",
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable { manager.reloadPane(paneIndex) }
                                .testTag("pane_${paneIndex}_reload"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reload pane ${paneIndex + 1}",
                                tint = Color(0xFFCBD5E1),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                key(paneGen) {
                    AndroidView(
                        factory = { ctx ->
                            val container = FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            val webView = SyncWebView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS

                                manager.configureWebView(this, paneIndex, isCompactWidth)
                                setDownloadListener { _, _, _, _, _ -> }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        super.onProgressChanged(view, newProgress)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        val prev = manager.paneLoadingProgress[paneIndex] ?: 100
                                        manager.paneLoadingProgress[paneIndex] = newProgress
                                        if (view != null && ((prev < 45 && newProgress >= 45) || (prev < 85 && newProgress >= 85))) {
                                            manager.injectAppAndSyncScripts(view)
                                        }
                                    }

                                    override fun onJsAlert(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult?
                                    ): Boolean {
                                        result?.confirm()
                                        return true
                                    }

                                    override fun onJsConfirm(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult?
                                    ): Boolean {
                                        result?.confirm()
                                        return true
                                    }

                                    override fun onJsPrompt(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        defaultValue: String?,
                                        result: android.webkit.JsPromptResult?
                                    ): Boolean {
                                        result?.cancel()
                                        return true
                                    }

                                    override fun onJsBeforeUnload(
                                        view: WebView?,
                                        url: String?,
                                        message: String?,
                                        result: android.webkit.JsResult?
                                    ): Boolean {
                                        result?.confirm()
                                        return true
                                    }

                                    override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                                        runCatching { request?.deny() }
                                    }

                                    override fun onPermissionRequestCanceled(request: android.webkit.PermissionRequest?) {
                                        // Ignored safely
                                    }

                                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                        runCatching { callback?.onCustomViewHidden() }
                                    }

                                    override fun onHideCustomView() {
                                        // Ignored safely
                                    }

                                    override fun onGeolocationPermissionsShowPrompt(
                                        origin: String?,
                                        callback: android.webkit.GeolocationPermissions.Callback?
                                    ) {
                                        runCatching { callback?.invoke(origin, false, false) }
                                    }

                                    override fun onCloseWindow(window: WebView?) {
                                        // Keep embedded pane WebView attached safely
                                    }

                                    override fun onCreateWindow(
                                        view: WebView?,
                                        isDialog: Boolean,
                                        isUserGesture: Boolean,
                                        resultMsg: android.os.Message?
                                    ): Boolean {
                                        return false
                                    }

                                    override fun onShowFileChooser(
                                        webView: WebView?,
                                        filePathCallback: ValueCallback<Array<android.net.Uri>>?,
                                        fileChooserParams: FileChooserParams?
                                    ): Boolean {
                                        return manager.onFileChooserRequested(filePathCallback, fileChooserParams)
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    private fun handleOverrideUrl(view: WebView?, rawUrl: String?): Boolean {
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return true
                                        val urlStr = rawUrl ?: return false
                                        if (urlStr == "about:blank" ||
                                            urlStr.startsWith("http://") ||
                                            urlStr.startsWith("https://")
                                        ) {
                                            return false
                                        }
                                        if (urlStr.startsWith("fb://") || urlStr.startsWith("fb-messenger://")) {
                                            val resolved = manager.resolveInsideFacebookUrl(urlStr)
                                            if (!resolved.isNullOrBlank()) {
                                                runCatching { view?.loadUrl(resolved) }
                                            }
                                            return true
                                        }
                                        if (urlStr.startsWith("intent://")) {
                                            try {
                                                val intent = android.content.Intent.parseUri(
                                                    urlStr,
                                                    android.content.Intent.URI_INTENT_SCHEME
                                                )
                                                val fallback = intent.getStringExtra("browser_fallback_url")
                                                if (!fallback.isNullOrBlank() &&
                                                    (fallback.startsWith("http://") || fallback.startsWith("https://"))
                                                ) {
                                                    runCatching { view?.loadUrl(fallback) }
                                                }
                                            } catch (_: Throwable) {
                                            }
                                            return true
                                        }
                                        // Keep everything inside E lite without leaving the app (blocks sms:, whatsapp:, tel:, etc.)
                                        return true
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean = handleOverrideUrl(view, request?.url?.toString())

                                    @Suppress("OverridingDeprecatedMember")
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        url: String?
                                    ): Boolean = handleOverrideUrl(view, url)

                                    override fun onFormResubmission(
                                        view: WebView?,
                                        dontResend: android.os.Message?,
                                        resend: android.os.Message?
                                    ) {
                                        runCatching { dontResend?.sendToTarget() }
                                    }

                                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                        super.onPageStarted(view, url, favicon)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        manager.paneErrors[paneIndex] = null
                                        manager.paneLoadingProgress[paneIndex] = 10
                                        manager.refreshBackState()
                                    }

                                    override fun onPageCommitVisible(view: WebView?, url: String?) {
                                        super.onPageCommitVisible(view, url)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        if (view != null) {
                                            manager.injectAppAndSyncScripts(view)
                                        }
                                        manager.onPaneNavigated(paneIndex, url)
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        super.onPageFinished(view, url)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        manager.paneLoadingProgress[paneIndex] = 100
                                        if (view != null) {
                                            manager.injectAppAndSyncScripts(view)
                                        }
                                        manager.refreshBackState()
                                        manager.onPaneNavigated(paneIndex, url)
                                    }

                                    override fun doUpdateVisitedHistory(
                                        view: WebView?,
                                        url: String?,
                                        isReload: Boolean
                                    ) {
                                        super.doUpdateVisitedHistory(view, url, isReload)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        manager.refreshBackState()
                                        if (!isReload) {
                                            val lowerUrl = url.orEmpty().lowercase()
                                            val isOtpOrResend = lowerUrl.contains("confirm") ||
                                                lowerUrl.contains("resend") ||
                                                lowerUrl.contains("send_code") ||
                                                lowerUrl.contains("checkpoint") ||
                                                lowerUrl.contains("two_step") ||
                                                lowerUrl.contains("otp")
                                            if (view != null && !isOtpOrResend) {
                                                manager.injectAppAndSyncScripts(view)
                                            }
                                            manager.onPaneNavigated(paneIndex, url)
                                        }
                                    }

                                    override fun onReceivedError(
                                        view: WebView?,
                                        request: WebResourceRequest?,
                                        error: WebResourceError?
                                    ) {
                                        super.onReceivedError(view, request, error)
                                        if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                        val code = error?.errorCode ?: 0
                                        val desc = error?.description?.toString().orEmpty()
                                        if (code == WebViewClient.ERROR_UNKNOWN ||
                                            desc.contains("ERR_ABORTED", ignoreCase = true) ||
                                            desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
                                            desc.contains("ERR_CONNECTION_ABORTED", ignoreCase = true) ||
                                            desc.contains("ERR_CONNECTION_RESET", ignoreCase = true)
                                        ) {
                                            return
                                        }
                                        if (request?.isForMainFrame == true) {
                                            val isBgNetwork = desc.contains("ERR_INTERNET_DISCONNECTED", ignoreCase = true) ||
                                                desc.contains("ERR_NETWORK_CHANGED", ignoreCase = true)
                                            if (isBgNetwork && manager.hasPendingOrActiveSession(paneIndex)) {
                                                return
                                            }
                                            val msg = desc.ifBlank { "Unable to connect to Facebook" }
                                            manager.paneErrors[paneIndex] = msg
                                            manager.reportConnectionErrorPhase(paneIndex, msg)
                                        }
                                    }

                                    override fun onRenderProcessGone(
                                        view: WebView?,
                                        detail: android.webkit.RenderProcessGoneDetail?
                                    ): Boolean {
                                        manager.handleRenderProcessCrash(paneIndex)
                                        return true
                                    }
                                }

                                if (!manager.hasPendingOrActiveSession(paneIndex)) {
                                    runCatching { loadUrl(manager.getInitialUrl()) }
                                }
                            }
                            container.addView(webView)
                            container
                        },
                        onRelease = { container ->
                            val child = (0 until container.childCount)
                                .mapNotNull { container.getChildAt(it) as? SyncWebView }
                                .firstOrNull()
                            container.removeAllViews()
                            if (child != null) {
                                manager.destroyPaneWebViewIfMatch(paneIndex, child)
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("facebook_webview_$paneIndex")
                    )
                }

                // Loading progress indicator
                androidx.compose.animation.AnimatedVisibility(
                    visible = isLoading,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp),
                        color = ElectricBlueBright,
                        trackColor = ElectricBlue.copy(alpha = 0.2f)
                    )
                }

                // Real network error overlay with Retry
                if (errorText != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianSurface)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = "Connection Error",
                            tint = SoftGray,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Connection failed",
                            color = CoralPink,
                            fontFamily = DisplayFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errorText,
                            color = PeachWarm,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Surface(
                            onClick = { manager.reloadPane(paneIndex) },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, ElectricBlueSoft.copy(alpha = 0.7f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pane_${paneIndex}_retry")
                        ) {
                            Row(
                                modifier = Modifier
                                    .background(
                                        androidx.compose.ui.graphics.Brush.horizontalGradient(
                                            listOf(ElectricBlue, com.example.ui.theme.RoyalIndigo)
                                        )
                                    )
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    "Retry",
                                    color = PureWhite,
                                    fontFamily = BodyFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
