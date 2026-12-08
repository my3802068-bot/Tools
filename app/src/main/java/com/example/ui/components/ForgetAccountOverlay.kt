package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.ForgetSessionState
import com.example.ui.theme.AmberGold
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricBlueBright
import com.example.ui.theme.ElectricBlueSoft
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MidnightBg
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ForgetAccountOverlay(
    forgetState: ForgetSessionState,
    controller: ForgetAccountController,
    isDarkMode: Boolean,
    onFileChooserRequested: (ValueCallback<Array<Uri>>?, WebChromeClient.FileChooserParams?) -> Boolean,
    onStopForget: () -> Unit,
    onRetryCurrent: () -> Unit,
    onSkipCurrent: () -> Unit,
    onCopyOtp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    DisposableEffect(controller) {
        onDispose {
            controller.unregisterWebView()
        }
    }

    val currentAccount = forgetState.currentAccount
    val progress = controller.loadingProgress
    val errorText = controller.pageError
    val isLoading = progress in 1..99

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = ObsidianSurface,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(SlateCard, ObsidianSurface)
                        )
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onStopForget,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("forget_stop_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Stop Forget Account",
                            tint = RoseSoft,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Forget #${forgetState.currentIndex + 1}/${forgetState.queue.size.coerceAtLeast(1)}",
                                color = PureWhite,
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldSuccess.copy(alpha = 0.16f),
                                border = BorderStroke(0.8.dp, EmeraldSuccess.copy(alpha = 0.65f))
                            ) {
                                Text(
                                    text = "SMS ONLY",
                                    color = EmeraldBright,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = if (currentAccount != null) {
                                "${currentAccount.flagEmoji} ${currentAccount.number}"
                            } else {
                                "Preparing queue..."
                            },
                            color = AmberSoft,
                            fontFamily = MonoFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = { controller.reloadCurrent() },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("forget_reload_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reload Page",
                            tint = ElectricBlueSoft,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Surface(
                        onClick = onRetryCurrent,
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(36.dp)
                            .testTag("forget_retry_button")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Retry",
                                color = ElectricBlueSoft,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Surface(
                        onClick = onSkipCurrent,
                        shape = RoundedCornerShape(10.dp),
                        color = SlateElevated,
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(36.dp)
                            .padding(end = 4.dp)
                            .testTag("forget_skip_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Skip",
                                color = AmberSoft,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Default.SkipNext,
                                contentDescription = "Skip Account",
                                tint = AmberSoft,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // Live Phase + Progress Bar Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightBg.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    forgetState.isPausedForCaptcha -> AmberGold
                                    forgetState.isWaitingOtp -> EmeraldBright
                                    !forgetState.error.isNullOrBlank() -> RoseAlert
                                    else -> ElectricBlueBright
                                }
                            )
                    )

                    Text(
                        text = forgetState.phaseStatus.ifBlank { "Running SMS Forget..." },
                        color = when {
                            forgetState.isPausedForCaptcha -> AmberSoft
                            forgetState.isWaitingOtp -> EmeraldBright
                            !forgetState.error.isNullOrBlank() -> RoseSoft
                            else -> PureWhite
                        },
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    if (forgetState.lastOtp.isNotBlank()) {
                        Surface(
                            onClick = { onCopyOtp(forgetState.lastOtp) },
                            shape = RoundedCornerShape(8.dp),
                            color = EmeraldSuccess.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("forget_last_otp_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sms,
                                    contentDescription = "Copy Last OTP",
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = forgetState.lastOtp,
                                    color = EmeraldBright,
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = SlateElevated,
                        border = BorderStroke(0.8.dp, HairlineBorder)
                    ) {
                        Text(
                            text = "${forgetState.completedCount} OTP",
                            color = ElectricBlueSoft,
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                        )
                    }
                }

                // Interactive CAPTCHA Pause Alert Banner
                AnimatedVisibility(visible = forgetState.isPausedForCaptcha) {
                    Surface(
                        color = Color(0xFF2B1D0B),
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Security,
                                contentDescription = "CAPTCHA Challenge",
                                tint = AmberSoft,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CAPTCHA Detected — Auto Paused",
                                    color = AmberSoft,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = forgetState.captchaHint.ifBlank {
                                        "Solve CAPTCHA below — auto-continues via SMS only (never Call/WhatsApp)"
                                    },
                                    color = PureWhite.copy(alpha = 0.9f),
                                    fontFamily = BodyFontFamily,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = { controller.resumeAfterManualCaptcha() },
                                shape = RoundedCornerShape(9.dp),
                                color = AmberGold,
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("forget_captcha_resume_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Continue Forget",
                                        tint = MidnightBg,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Continue",
                                        color = MidnightBg,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }

                // Rate-limit / Blocking Warning Strip
                AnimatedVisibility(visible = !forgetState.error.isNullOrBlank()) {
                    Surface(
                        color = RoseAlert.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, RoseAlert.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Forget Alert",
                                tint = RoseSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = forgetState.error.orEmpty(),
                                color = PureWhite,
                                fontFamily = BodyFontFamily,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(ElectricBlue, EmeraldSuccess, AmberGold)
                            )
                        )
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AndroidView(
                factory = { ctx ->
                    SyncWebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                        controller.configureWebView(this, isDarkMode)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                controller.loadingProgress = newProgress
                                if (newProgress >= 85) {
                                    controller.injectScripts(view)
                                }
                            }

                            override fun onJsAlert(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                result: JsResult?
                            ): Boolean {
                                result?.confirm()
                                return true
                            }

                            override fun onJsConfirm(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                result: JsResult?
                            ): Boolean {
                                result?.confirm()
                                return true
                            }

                            override fun onJsPrompt(
                                view: WebView?,
                                url: String?,
                                message: String?,
                                defaultValue: String?,
                                result: JsPromptResult?
                            ): Boolean {
                                result?.cancel()
                                return true
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?
                            ): Boolean = false

                            override fun onShowFileChooser(
                                webView: WebView?,
                                filePathCallback: ValueCallback<Array<Uri>>?,
                                fileChooserParams: FileChooserParams?
                            ): Boolean {
                                return onFileChooserRequested(filePathCallback, fileChooserParams)
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val urlStr = request?.url?.toString() ?: return false
                                if (urlStr.startsWith("http://") || urlStr.startsWith("https://")) {
                                    return false
                                }
                                if (urlStr.startsWith("fb://") || urlStr.startsWith("fb-messenger://")) {
                                    val resolved = controller.resolveFacebookUrl(urlStr)
                                    if (!resolved.isNullOrBlank()) {
                                        view?.loadUrl(resolved)
                                    }
                                    return true
                                }
                                return true
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                controller.pageError = null
                                controller.loadingProgress = 10
                                controller.refreshBackState()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                controller.loadingProgress = 100
                                controller.refreshBackState()
                                controller.injectScripts(view)
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView?,
                                url: String?,
                                isReload: Boolean
                            ) {
                                super.doUpdateVisitedHistory(view, url, isReload)
                                controller.refreshBackState()
                                controller.injectScripts(view)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                val code = error?.errorCode ?: 0
                                val desc = error?.description?.toString().orEmpty()
                                if (code == ERROR_UNKNOWN || desc.contains("ERR_ABORTED", ignoreCase = true)) {
                                    return
                                }
                                if (request?.isForMainFrame == true) {
                                    controller.pageError = desc.ifBlank { "Unable to reach Facebook Recover" }
                                }
                            }

                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                controller.pageError = null
                                runCatching {
                                    view?.loadUrl(ForgetAccountController.FORGET_RECOVER_URL)
                                }
                                return true
                            }
                        }

                        if (currentAccount == null) {
                            loadUrl(ForgetAccountController.FORGET_RECOVER_URL)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("forget_account_webview")
            )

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
                        color = PureWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorText,
                        color = SoftGray,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRetryCurrent,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Retry",
                            color = PureWhite,
                            fontFamily = BodyFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
