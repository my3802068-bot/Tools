package com.example

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.CreatedAccountRecord
import com.example.data.DEV_TELEGRAM_HANDLE
import com.example.data.LocalEliteStore
import com.example.data.SmsLyticApi
import com.example.data.VirtualIdentity
import com.example.data.sanitizeAccountCount
import com.example.service.EliteReminderHelper
import com.example.service.FloatingCreateService
import com.example.service.MusicPlayerService
import com.example.service.OtpWatchService
import com.example.ui.EliteViewModel
import com.example.ui.components.ActivationLockScreen
import com.example.ui.components.AutoCreateSetupSheet
import com.example.ui.components.DeveloperSplashOverlay
import com.example.ui.components.EliteAiChatSheet
import com.example.ui.components.EliteBottomControls
import com.example.ui.components.EliteTopBar
import com.example.ui.components.FacebookAppHelper
import com.example.ui.components.FacebookPaneView
import com.example.ui.components.FacebookRangesSheet
import com.example.ui.components.IdAccountsOverlay
import com.example.ui.components.LiveConsoleSheet
import com.example.ui.components.LoginModeTopBar
import com.example.ui.components.MultiAccountManager
import com.example.ui.components.MusicPlayerSheet
import com.example.ui.components.NumberOtpHistorySheet
import com.example.ui.components.OwnerKeyApprovalSheet
import com.example.ui.components.SyncWebView
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.BrandAccentFontFamily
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
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PeachWarm
import com.example.ui.theme.PureWhite
import com.example.ui.theme.RoseAlert
import com.example.ui.theme.RoseSoft
import com.example.ui.theme.RoyalIndigo
import com.example.ui.theme.SkyIce
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SoftGray
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private var notificationOtpState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        extractNotificationOtp(intent)
        ensureWebViewCacheDirs()
        enableEdgeToEdge()
        disableSystemCaptureAndHandwriting(window.decorView)
        setContent {
            MyApplicationTheme(darkTheme = true) {
                EliteRootApp(
                    notificationOtp = notificationOtpState.value,
                    onNotificationOtpHandled = { notificationOtpState.value = null }
                )
            }
        }
    }

    private fun disableSystemCaptureAndHandwriting(root: View?) {
        root ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                root.importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                root.importantForContentCapture = View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                root.isAutoHandwritingEnabled = false
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractNotificationOtp(intent)
    }

    private fun extractNotificationOtp(intent: Intent?) {
        val otp = intent?.getStringExtra(OtpWatchService.EXTRA_COPY_OTP)?.trim().orEmpty()
        if (otp.isNotBlank()) {
            notificationOtpState.value = otp
            intent?.removeExtra(OtpWatchService.EXTRA_COPY_OTP)
        }
    }

    private fun ensureWebViewCacheDirs() {
        try {
            val baseCache = java.io.File(cacheDir, "WebView/Default/HTTP Cache/Code Cache")
            java.io.File(baseCache, "js").mkdirs()
            java.io.File(baseCache, "wasm").mkdirs()

            // Remove zero-byte or corrupt Chromium variations seed files that trigger variations_seed_loader signature warnings
            val appWebViewDir = java.io.File(applicationInfo.dataDir, "app_webview")
            val seedFile = java.io.File(appWebViewDir, "variations_seed")
            if (seedFile.exists() && seedFile.length() <= 0L) {
                seedFile.delete()
            }
            val seedNewFile = java.io.File(appWebViewDir, "variations_seed_new")
            if (seedNewFile.exists() && seedNewFile.length() <= 0L) {
                seedNewFile.delete()
            }
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun EliteRootApp(
    notificationOtp: String? = null,
    onNotificationOtpHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    var showIntroSplash by rememberSaveable { mutableStateOf(true) }
    var showWelcomeMsg by rememberSaveable { mutableStateOf(false) }
    var spokeWelcomeOnce by rememberSaveable { mutableStateOf(false) }
    var welcomePlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(context) {
        onDispose {
            runCatching {
                welcomePlayer?.stop()
                welcomePlayer?.release()
            }
            welcomePlayer = null
        }
    }

    LaunchedEffect(showIntroSplash) {
        if (!showIntroSplash && !spokeWelcomeOnce) {
            spokeWelcomeOnce = true
            runCatching {
                val mp = MediaPlayer.create(context.applicationContext, R.raw.welcome_voice)
                welcomePlayer = mp
                mp?.setOnCompletionListener { player ->
                    runCatching { player.release() }
                    if (welcomePlayer === player) {
                        welcomePlayer = null
                    }
                }
                mp?.start()
            }
        }
    }

    // Parent failsafe: guarantee splash always dismisses even if animation recomposes
    LaunchedEffect(showIntroSplash) {
        if (showIntroSplash) {
            delay(5400L)
            showIntroSplash = false
        } else {
            showWelcomeMsg = true
            delay(1800L)
            showWelcomeMsg = false
        }
    }

    val eliteViewModel: EliteViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                EliteViewModel(
                    localStore = LocalEliteStore.getInstance(app),
                    arzenApi = ArzenSmsApi(),
                    smsLyticApi = SmsLyticApi(),
                    cloud2009Api = Cloud2009Api(),
                    appContext = app
                )
            }
        }
    )

    val isAppActivated by eliteViewModel.isAppActivated.collectAsStateWithLifecycle()
    val deviceApiKey by eliteViewModel.deviceApiKey.collectAsStateWithLifecycle()

    LaunchedEffect(showIntroSplash, isAppActivated) {
        if (!showIntroSplash && isAppActivated) {
            EliteReminderHelper.recordUsageAndScheduleReminder(context)
            eliteViewModel.runStartupTopRangesBriefingIfNeeded()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        if (isAppActivated) {
            EliteWorkspace(
                eliteViewModel = eliteViewModel,
                notificationOtp = notificationOtp,
                onNotificationOtpHandled = onNotificationOtpHandled
            )
        } else if (!showIntroSplash) {
            ActivationLockScreen(
                deviceKey = deviceApiKey,
                onCopyDeviceKey = { key ->
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("E lite API Key", key))
                },
                onMessageOwnerTelegram = { key ->
                    val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("E lite API Key", key))
                    FacebookAppHelper.openTelegramProfile(
                        context = context,
                        username = DEV_TELEGRAM_HANDLE,
                        prefillText = "Assalamu Alaikum! Please approve my E lite API Key: $key"
                    )
                },
                onTryPasswordUnlock = { pass ->
                    eliteViewModel.tryUnlockWithPassword(pass)
                },
                onTryApprovalCodeUnlock = { code ->
                    eliteViewModel.tryUnlockWithApprovalCode(code)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(15f)
            )
        }

        // Animated capsule Welcome pill
        AnimatedVisibility(
            visible = showWelcomeMsg && !showIntroSplash && isAppActivated,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
            ) { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
                .zIndex(25f)
        ) {
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.75f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = GoldSpark,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Welcome to E lite",
                        color = MintNeon,
                        fontFamily = BrandAccentFontFamily,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 5-Second Welcome Overlay: @shakib_Ahmed_007 & clickable "Developed by Shakib"
        if (showIntroSplash) {
            DeveloperSplashOverlay(
                onOpenTelegramProfile = {
                    FacebookAppHelper.openTelegramProfile(context, DEV_TELEGRAM_HANDLE)
                },
                onFinished = {
                    showIntroSplash = false
                }
            )
        }
    }
}

@Composable
fun EliteWorkspace(
    eliteViewModel: EliteViewModel,
    notificationOtp: String? = null,
    onNotificationOtpHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var bannerMsg by remember { mutableStateOf<String?>(null) }
    var bannerSeq by remember { mutableLongStateOf(0L) }
    val showBanner: (String) -> Unit = remember {
        { msg ->
            bannerMsg = msg
            bannerSeq = System.currentTimeMillis()
        }
    }
    LaunchedEffect(bannerSeq, bannerMsg) {
        if (bannerMsg != null) {
            delay(2800L)
            bannerMsg = null
        }
    }

    var showRangesSheet by remember { mutableStateOf(false) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showAutoSetupSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showMusicSheet by remember { mutableStateOf(false) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showOwnerApprovalSheet by rememberSaveable { mutableStateOf(false) }
    var isIdVaultOpen by rememberSaveable { mutableStateOf(false) }
    var isLoginMode by rememberSaveable { mutableStateOf(false) }
    var loginPrefillAccount by remember { mutableStateOf<CreatedAccountRecord?>(null) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }

    val rangesState by eliteViewModel.rangesState.collectAsStateWithLifecycle()
    val smsLyticRangesState by eliteViewModel.smsLyticRangesState.collectAsStateWithLifecycle()
    val cloud2009RangesState by eliteViewModel.cloud2009RangesState.collectAsStateWithLifecycle()
    val consoleState by eliteViewModel.consoleState.collectAsStateWithLifecycle()
    val smsLyticConsoleState by eliteViewModel.smsLyticConsoleState.collectAsStateWithLifecycle()
    val cloud2009ConsoleState by eliteViewModel.cloud2009ConsoleState.collectAsStateWithLifecycle()
    val historyState by eliteViewModel.historyState.collectAsStateWithLifecycle()
    val selectedPanel by eliteViewModel.selectedPanel.collectAsStateWithLifecycle()
    val autoCreateOnRangeSelect by eliteViewModel.autoCreateOnRangeSelect.collectAsStateWithLifecycle()
    val freshCheckEnabled by eliteViewModel.freshNumberCheckEnabled.collectAsStateWithLifecycle()
    val batchAccountCount by eliteViewModel.batchAccountCount.collectAsStateWithLifecycle()
    val accountSlots by eliteViewModel.accountSlots.collectAsStateWithLifecycle()
    val createdAccounts by eliteViewModel.createdAccounts.collectAsStateWithLifecycle()
    val autoCreateSession by eliteViewModel.autoCreateState.collectAsStateWithLifecycle()
    val customPassword by eliteViewModel.customPassword.collectAsStateWithLifecycle()
    val autoVirtualNameEnabled by eliteViewModel.autoVirtualNameEnabled.collectAsStateWithLifecycle()
    val virtualIdentity by eliteViewModel.virtualIdentity.collectAsStateWithLifecycle()
    val aiMessages by eliteViewModel.aiMessages.collectAsStateWithLifecycle()
    val isAiThinking by eliteViewModel.isAiThinking.collectAsStateWithLifecycle()
    val hasUnreadAiMessage by eliteViewModel.hasUnreadAiMessage.collectAsStateWithLifecycle()
    val topThreeRanges by eliteViewModel.topThreeRanges.collectAsStateWithLifecycle()
    val approvedKeys by eliteViewModel.approvedKeys.collectAsStateWithLifecycle()
    val isFloatingBubbleEnabled by eliteViewModel.isOverlayBubbleEnabled.collectAsStateWithLifecycle()
    val musicState by MusicPlayerService.state.collectAsStateWithLifecycle()
    val watchedNumbers by OtpWatchService.watchedNumbers.collectAsStateWithLifecycle()

    var pendingEnableFloatingLogo by remember { mutableStateOf(false) }
    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (pendingEnableFloatingLogo) {
            pendingEnableFloatingLogo = false
            if (FloatingCreateService.canDrawOverlay(context)) {
                eliteViewModel.setOverlayBubbleEnabled(true)
                FloatingCreateService.startBubble(context)
                showBanner("Floating E Logo ON — Tap bubble anytime to Start")
            } else {
                eliteViewModel.setOverlayBubbleEnabled(false)
                showBanner("Overlay permission needed for Floating E Logo")
            }
        }
    }

    LaunchedEffect(showAiSheet) {
        eliteViewModel.setAiSheetOpen(showAiSheet)
    }

    // File chooser for photo/file uploads inside Facebook WebViews
    var fileUploadCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val intentData = result.data
            val uris: Array<Uri>? = when {
                intentData?.data != null -> arrayOf(intentData.data!!)
                intentData?.clipData != null -> {
                    val count = intentData.clipData!!.itemCount
                    Array(count) { i -> intentData.clipData!!.getItemAt(i).uri }
                }
                else -> null
            }
            fileUploadCallback?.onReceiveValue(uris)
        } else {
            fileUploadCallback?.onReceiveValue(null)
        }
        fileUploadCallback = null
    }

    val manager = remember {
        MultiAccountManager(context) { callback, params ->
            fileUploadCallback?.onReceiveValue(null)
            fileUploadCallback = callback
            try {
                val intent = params?.createIntent() ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "*/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                fileChooserLauncher.launch(intent)
                true
            } catch (_: Exception) {
                fileUploadCallback = null
                false
            }
        }
    }

    // Sync Home panes directly to selected batch count (ONLY 1, 2, 4, or 6)
    LaunchedEffect(batchAccountCount) {
        val targetCount = sanitizeAccountCount(batchAccountCount)
        if (manager.accountCount != targetCount) {
            manager.updateAccountCount(targetCount, enableAutoSync = manager.isAutoMode)
        }
    }

    // Home directly shows Facebook WebView(s) only when NO modal overlay, vault, or login screen is covering it
    val hasBlockingOverlay = isLoginMode || isIdVaultOpen || showOwnerApprovalSheet ||
        showAiSheet || showAutoSetupSheet || showRangesSheet ||
        showConsoleSheet || showHistorySheet || showMusicSheet
    val isCreationActiveNow by rememberUpdatedState(autoCreateSession.isActive || accountSlots.isNotEmpty())
    LaunchedEffect(hasBlockingOverlay, isCreationActiveNow) {
        manager.setBrowserVisibility(!hasBlockingOverlay)
        if (hasBlockingOverlay) {
            runCatching { focusManager.clearFocus(force = true) }
            if (!showOwnerApprovalSheet && !showAutoSetupSheet) {
                runCatching { keyboardController?.hide() }
            }
            if (!isCreationActiveNow) {
                manager.pauseBackgroundWebViewsIfIdle()
            }
        } else {
            manager.resumeAllBackgroundWebViews()
        }
    }

    LaunchedEffect(manager.accountCount, manager.lastActivePane) {
        manager.ensureActivePaneLoaded(manager.lastActivePane)
    }

    val onSlotSessionReadyCallback: (Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit =
        remember(manager, eliteViewModel) {
            { slotIdx, number, identity, password, runAutomation, checkFreshFirst ->
                val targetCount = sanitizeAccountCount(eliteViewModel.batchAccountCount.value)
                if (manager.accountCount != targetCount) {
                    manager.updateAccountCount(targetCount, enableAutoSync = manager.isAutoMode)
                }
                val targetPane = slotIdx.coerceIn(0, (targetCount - 1).coerceAtLeast(0))
                manager.startFacebookAutoCreateForPane(
                    paneIndex = targetPane,
                    fullNumber = number.fullNumber,
                    noPlusNumber = number.noPlusNumber,
                    firstName = identity.firstName,
                    lastName = identity.lastName,
                    password = password,
                    birthDay = identity.birthDay,
                    birthMonth = identity.birthMonth,
                    birthYear = identity.birthYear,
                    gender = identity.gender,
                    runAutomation = runAutomation,
                    checkFreshFirst = checkFreshFirst,
                    accountSlotIndex = slotIdx
                )
                val msg = when {
                    targetCount > 1 -> "Running ${targetCount}x simultaneously (#${slotIdx + 1}: ${identity.firstName})"
                    checkFreshFirst -> "Account #${slotIdx + 1} checking..."
                    runAutomation -> "Creating #${slotIdx + 1} (${identity.fullName})..."
                    else -> "Account #${slotIdx + 1} ready"
                }
                showBanner(msg)
            }
        }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val top = eliteViewModel.topThreeRanges.value
            if (top.isNotEmpty()) {
                EliteReminderHelper.showTopRangesNotification(context, top)
            }
        }
    }

    var askedNotificationOnce by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!askedNotificationOnce && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotificationOnce = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val onSlotOtpReceivedCallback: (Int, String, String, ArzenNumberData) -> Unit =
        remember(manager, eliteViewModel) {
            { slotIdx, otp, _, number ->
                val targetPane = slotIdx.coerceIn(0, (manager.accountCount - 1).coerceAtLeast(0))
                manager.injectOtpIntoPane(
                    paneIndex = targetPane,
                    otp = otp,
                    copyToClipboardAlso = true,
                    fillIntoPage = true,
                    expectedNoPlusNumber = number.noPlusNumber
                )
                eliteViewModel.markAutoCopyOtpDone(otp)
                showBanner("ID #${slotIdx + 1} (${number.fullNumber}) OTP $otp ready!")
            }
        }

    // Keep global ViewModel OTP callback registered even for background events
    LaunchedEffect(eliteViewModel, onSlotOtpReceivedCallback) {
        eliteViewModel.setSlotOtpCallback(onSlotOtpReceivedCallback)
    }

    // Auto-copy OTP received while app was backgrounded/exited, track 2h reminder & keep WebViews alive
    DisposableEffect(lifecycleOwner, manager, eliteViewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    EliteReminderHelper.recordUsageAndScheduleReminder(context)
                    manager.resumeAllBackgroundWebViews()
                    eliteViewModel.syncPersistedStateFromDisk()
                    if (eliteViewModel.isOverlayBubbleEnabled.value && FloatingCreateService.canDrawOverlay(context)) {
                        FloatingCreateService.startBubble(context)
                    }
                    val pending = eliteViewModel.consumePendingAutoCopyOtp()
                    if (pending != null) {
                        val (pendingOtp, pendingNum) = pending
                        manager.copyPlainText("Facebook OTP", pendingOtp)
                        showBanner("OTP $pendingOtp auto-copied for $pendingNum")
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (isCreationActiveNow) {
                        manager.resumeAllBackgroundWebViews()
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    EliteReminderHelper.recordUsageAndScheduleReminder(context)
                    if (isCreationActiveNow) {
                        manager.resumeAllBackgroundWebViews()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(notificationOtp) {
        val otpFromNotif = notificationOtp?.trim().orEmpty()
        if (otpFromNotif.isNotBlank()) {
            manager.copyPlainText("Facebook OTP", otpFromNotif)
            eliteViewModel.markAutoCopyOtpDone(otpFromNotif)
            onNotificationOtpHandled()
            showBanner("OTP $otpFromNotif copied!")
        }
    }

    // Per-slot timeout failsafe for Fresh Number Check so updating one slot never cancels another slot's timer
    val freshCheckStartedAt = remember { mutableStateMapOf<Int, Long>() }
    val activeCheckingKeys = accountSlots.filter { it.isCheckingFresh && it.number != null }
        .associate { it.slotIndex to it.number?.noPlusNumber.orEmpty() }
    LaunchedEffect(activeCheckingKeys) {
        val now = System.currentTimeMillis()
        freshCheckStartedAt.keys.toList().forEach { key ->
            if (!activeCheckingKeys.containsKey(key)) {
                freshCheckStartedAt.remove(key)
            }
        }
        activeCheckingKeys.keys.forEach { slotIdx ->
            freshCheckStartedAt.putIfAbsent(slotIdx, now)
        }
        while (freshCheckStartedAt.isNotEmpty()) {
            delay(500L)
            val tickNow = System.currentTimeMillis()
            val timedOutSlots = freshCheckStartedAt.entries
                .filter { tickNow - it.value >= 4500L }
                .map { it.key }
            timedOutSlots.forEach { slotIdx ->
                freshCheckStartedAt.remove(slotIdx)
                eliteViewModel.onFreshCheckTimedOut(slotIdx)
                manager.proceedToSignupAfterFreshCheck(slotIdx)
            }
        }
    }

    // Auto-swap number when Facebook reports existing account; handle fresh verify, OTP screen, and live phase updates
    DisposableEffect(manager, eliteViewModel) {
        manager.onFacebookNumberAlreadyUsed = { paneIdx, reason ->
            eliteViewModel.swapToFreshNumber(
                reason = reason,
                isAutoDetectedDuplicate = true,
                slotIndex = paneIdx,
                onSlotSessionReady = onSlotSessionReadyCallback,
                onSlotOtpReceived = onSlotOtpReceivedCallback
            )
        }
        manager.onNumberFreshVerified = { paneIdx ->
            eliteViewModel.onNumberFreshVerified(paneIdx)
            manager.proceedToSignupAfterFreshCheck(paneIdx)
            showBanner("Slot #${paneIdx + 1} fresh! Creating...")
        }
        manager.onRegistrationSubmitted = { slotIdx ->
            eliteViewModel.onRegistrationSubmitted(slotIdx)
        }
        manager.onOtpScreenReached = { paneIdx ->
            FloatingCreateService.markCreationSuccess()
            eliteViewModel.onOtpScreenReached(paneIdx)
            showBanner("Account #${paneIdx + 1} created • Saved to ID & waiting OTP")
        }
        manager.onRateLimitRecovered = { msg ->
            eliteViewModel.reportSlotError(manager.lastActivePane, "Facebook Limit / Issue", msg)
            showBanner(msg)
        }
        manager.onRateLimitExhausted = { paneIdx, reason ->
            FloatingCreateService.markCreationError()
            eliteViewModel.failSlotRateLimit(paneIdx, reason)
            showBanner(reason)
        }
        manager.onAutoCreatePhaseChanged = { paneIdx, phase ->
            eliteViewModel.updateSlotPhase(paneIdx, phase)
        }
        eliteViewModel.onCreatedNumberCopied = { copiedNum ->
            showBanner("Copied created number $copiedNum ✓")
        }
        eliteViewModel.onAutoStoppedAfterCreation = { _, reason ->
            FloatingCreateService.markCreationSuccess()
            manager.stopAutoCreateAutomationOnly()
            showBanner(reason)
        }
        FloatingCreateService.onBubbleTapHandler = {
            val targetCount = sanitizeAccountCount(eliteViewModel.batchAccountCount.value)
            if (manager.accountCount != targetCount) {
                manager.updateAccountCount(targetCount, enableAutoSync = manager.isAutoMode)
            }
            manager.prepareForMultiAccountBatch()
            FloatingCreateService.markCreationStarted()
            eliteViewModel.startSingleFromFloatingBubble(
                onSlotSessionReady = onSlotSessionReadyCallback,
                onSlotOtpReceived = onSlotOtpReceivedCallback,
                onFallbackError = { errMsg ->
                    FloatingCreateService.markCreationError()
                    eliteViewModel.reportSlotError(0, "Cannot Start", errMsg)
                    showBanner(errMsg)
                    showRangesSheet = true
                }
            )
        }
        onDispose {
            FloatingCreateService.onBubbleTapHandler = null
            manager.onFacebookNumberAlreadyUsed = null
            manager.onNumberFreshVerified = null
            manager.onRegistrationSubmitted = null
            manager.onOtpScreenReached = null
            manager.onRateLimitRecovered = null
            manager.onRateLimitExhausted = null
            manager.onAutoCreatePhaseChanged = null
            eliteViewModel.onCreatedNumberCopied = null
            eliteViewModel.onAutoStoppedAfterCreation = null
        }
    }

    // Preserve active WebViews across 1, 2, 4, 6 layout changes
    val paneContents = remember(manager) {
        List(6) { index ->
            movableContentOf<Int, Boolean> { totalPanes, compactWidth ->
                FacebookPaneView(
                    paneIndex = index,
                    totalPanes = totalPanes,
                    isCompactWidth = compactWidth,
                    isMultiSyncEnabled = manager.isAutoMode,
                    isLastActive = manager.lastActivePane == index,
                    manager = manager,
                    onPaneTouched = { touchedIdx ->
                        manager.lastActivePane = touchedIdx
                    }
                )
            }
        }
    }

    BackHandler(enabled = true) {
        when {
            showOwnerApprovalSheet -> showOwnerApprovalSheet = false
            showAiSheet -> showAiSheet = false
            showMusicSheet -> showMusicSheet = false
            showRangesSheet -> showRangesSheet = false
            showConsoleSheet -> showConsoleSheet = false
            showAutoSetupSheet -> showAutoSetupSheet = false
            showHistorySheet -> showHistorySheet = false
            isLoginMode -> {
                if (!manager.goBackLoginWebView()) {
                    isLoginMode = false
                }
            }
            isIdVaultOpen -> isIdVaultOpen = false
            manager.handleSystemBack() -> Unit
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressMs < 2000L) {
                    (context as? Activity)?.moveTaskToBack(true)
                } else {
                    lastBackPressMs = now
                    showBanner("Press back again to minimize E lite")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightBg)
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(MidnightBg)
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentWindowInsets = WindowInsets(0.dp),
            containerColor = MidnightBg
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                // ==========================================================
                // HOME WORKSPACE — Direct Facebook WebView(s) + Controls
                // ==========================================================
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding()
                        .zIndex(if (isLoginMode || isIdVaultOpen) 0f else 1f)
                ) {
                    EliteTopBar(
                        accountCount = manager.accountCount,
                        idCount = createdAccounts.size,
                        isAutoMode = manager.isAutoMode,
                        facebookMode = manager.facebookMode,
                        activeRangeLabel = eliteViewModel.activeSelectedRange()?.let {
                            val iso = CountryFlagHelper.isoCodeFor(it.country, it.dial.ifBlank { it.prefix })
                            "${it.flagEmoji} $iso ${it.range}"
                        },
                        isMusicActive = musicState.isActive,
                        isMusicPlaying = musicState.isPlaying,
                        hasUnreadAiMessage = hasUnreadAiMessage,
                        isFloatingLogoEnabled = isFloatingBubbleEnabled,
                        onToggleFloatingLogo = {
                            if (isFloatingBubbleEnabled) {
                                eliteViewModel.setOverlayBubbleEnabled(false)
                                FloatingCreateService.stopBubble(context)
                                showBanner("Floating E Logo OFF")
                            } else if (FloatingCreateService.canDrawOverlay(context)) {
                                eliteViewModel.setOverlayBubbleEnabled(true)
                                FloatingCreateService.startBubble(context)
                                showBanner("Floating E Logo ON")
                            } else {
                                pendingEnableFloatingLogo = true
                                val permIntent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                runCatching { overlayPermissionLauncher.launch(permIntent) }
                                    .onFailure {
                                        pendingEnableFloatingLogo = false
                                        showBanner("Enable Draw Over Other Apps in Settings")
                                    }
                            }
                        },
                        onLogoFiveTapped = {
                            runCatching { focusManager.clearFocus(force = true) }
                            runCatching { keyboardController?.hide() }
                            showOwnerApprovalSheet = true
                        },
                        onOpenAiSheet = {
                            eliteViewModel.markAiChatOpened()
                            showAiSheet = true
                        },
                        onClearAllData = {
                            manager.clearAllData {
                                showBanner("All Facebook data & cookies cleared!")
                            }
                        },
                        onOpenMusicSheet = {
                            showMusicSheet = true
                        },
                        onOpenIds = {
                            isIdVaultOpen = true
                        },
                        onSelectFacebookMode = { mode ->
                            manager.setFacebookMode(mode)
                            showBanner("Facebook mode set to $mode")
                        },
                        onOpenRangesSheet = {
                            when (selectedPanel) {
                                1 -> eliteViewModel.loadSmsLyticRanges()
                                2 -> eliteViewModel.loadCloud2009Ranges()
                                else -> eliteViewModel.loadFacebookRanges()
                            }
                            showRangesSheet = true
                        },
                        onOpenLiveConsole = {
                            showConsoleSheet = true
                        },
                        onOpenHistory = {
                            eliteViewModel.refreshNumberOtpHistory()
                            showHistorySheet = true
                        },
                        onReloadAll = {
                            manager.reloadAll()
                            showBanner("Reloading Facebook...")
                        }
                    )

                    EliteBottomControls(
                        isDarkMode = manager.isDarkMode,
                        isRunningSession = autoCreateSession.isActive,
                        selectedRange = eliteViewModel.activeSelectedRange(),
                        batchAccountCount = batchAccountCount,
                        onToggleDarkMode = { enabled ->
                            manager.updateDarkMode(enabled)
                            showBanner(if (enabled) "Dark Mode ON" else "Dark Mode OFF")
                        },
                        onOpenRangesSheet = {
                            when (selectedPanel) {
                                1 -> eliteViewModel.loadSmsLyticRanges()
                                2 -> eliteViewModel.loadCloud2009Ranges()
                                else -> eliteViewModel.loadFacebookRanges()
                            }
                            showRangesSheet = true
                        },
                        onStartAutoCreate = {
                            val targetCount = sanitizeAccountCount(batchAccountCount)
                            if (manager.accountCount != targetCount) {
                                manager.updateAccountCount(targetCount, enableAutoSync = manager.isAutoMode)
                            }
                            manager.prepareForMultiAccountBatch()
                            FloatingCreateService.markCreationStarted()
                            eliteViewModel.startAutoCreate(
                                onResumeExisting = {
                                    manager.resumeFacebookAutoCreate()
                                    showBanner("Started • Creating account...")
                                },
                                onSlotSessionReady = onSlotSessionReadyCallback,
                                onSlotOtpReceived = onSlotOtpReceivedCallback,
                                onFallbackError = { errMsg ->
                                    FloatingCreateService.markCreationError()
                                    eliteViewModel.reportSlotError(0, "Cannot Start", errMsg)
                                    showBanner(errMsg)
                                    showRangesSheet = true
                                }
                            )
                        },
                        onStopAutoCreate = {
                            FloatingCreateService.markCreationStopped()
                            eliteViewModel.cancelActiveNumber()
                            manager.clearAutoCreateTargets()
                            showBanner("Stopped creation • Created IDs still receive live OTPs")
                        },
                        onSelectAccountCount = { count ->
                            val sanitized = sanitizeAccountCount(count)
                            eliteViewModel.setBatchAccountCount(sanitized)
                            manager.updateAccountCount(sanitized, enableAutoSync = manager.isAutoMode)
                            showBanner("Simultaneous Accounts & Screens: ${sanitized}x")
                        },
                        onOpenAutoSetup = {
                            showAutoSetupSheet = true
                        }
                    )

                    // Direct Simultaneous 1, 2, 4, or 6 Facebook WebView Grid on Home
                    val count = sanitizeAccountCount(manager.accountCount)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MidnightBg)
                    ) {
                        if (count > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSurface)
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    (0 until count).forEach { idx ->
                                        val selected = manager.lastActivePane == idx
                                        val slotState = accountSlots.firstOrNull { it.slotIndex == idx }
                                        val slotOtp = slotState?.otpCode.orEmpty()
                                        Surface(
                                            onClick = {
                                                manager.lastActivePane = idx
                                                manager.ensureActivePaneLoaded(idx)
                                            },
                                            shape = RoundedCornerShape(9.dp),
                                            color = if (selected) ElectricBlue.copy(alpha = 0.25f) else SlateCard,
                                            border = BorderStroke(
                                                1.dp,
                                                when {
                                                    slotOtp.isNotBlank() -> EmeraldSuccess
                                                    selected -> ElectricBlueBright
                                                    else -> HairlineBorder
                                                }
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .height(30.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = if (slotOtp.isNotBlank()) "FB #${idx + 1} • $slotOtp" else "FB #${idx + 1}",
                                                    color = when {
                                                        slotOtp.isNotBlank() -> MintNeon
                                                        selected -> GoldSpark
                                                        else -> SkyIce
                                                    },
                                                    fontFamily = MonoFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { manager.reloadAll() },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("fb_browser_reload_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Reload Facebook",
                                        tint = ElectricBlueSoft,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .then(if (count > 1) Modifier.padding(4.dp) else Modifier)
                        ) {
                            val isLandscape = maxWidth > maxHeight
                            val gap = 4.dp
                            when (count) {
                                1 -> {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        paneContents[0](1, false)
                                    }
                                }
                                2 -> {
                                    if (isLandscape) {
                                        Row(
                                            modifier = Modifier.fillMaxSize(),
                                            horizontalArrangement = Arrangement.spacedBy(gap)
                                        ) {
                                            (0 until 2).forEach { idx ->
                                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                    paneContents[idx](2, true)
                                                }
                                            }
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier.fillMaxSize(),
                                            verticalArrangement = Arrangement.spacedBy(gap)
                                        ) {
                                            (0 until 2).forEach { idx ->
                                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                                    paneContents[idx](2, false)
                                                }
                                            }
                                        }
                                    }
                                }
                                4 -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(gap)
                                    ) {
                                        for (row in 0 until 2) {
                                            Row(
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(gap)
                                            ) {
                                                for (col in 0 until 2) {
                                                    val idx = row * 2 + col
                                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                        paneContents[idx](4, true)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                else -> {
                                    val cols = if (isLandscape) 3 else 2
                                    val rows = if (isLandscape) 2 else 3
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(gap)
                                    ) {
                                        for (row in 0 until rows) {
                                            Row(
                                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(gap)
                                            ) {
                                                for (col in 0 until cols) {
                                                    val idx = row * cols + col
                                                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                                        paneContents[idx](6, true)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ==========================================================
                // ID VAULT OVERLAY (Opened from "ID" beside Music)
                // Shows ONLY accounts fully created on THIS device
                // ==========================================================
                if (isIdVaultOpen) {
                    IdAccountsOverlay(
                        createdAccounts = createdAccounts,
                        watchedNumbers = watchedNumbers,
                        onBackToHome = { isIdVaultOpen = false },
                        onClearAllIds = {
                            eliteViewModel.clearCreatedAccountsConsole()
                            manager.clearAllData {
                                showBanner("All Created IDs & cookies cleared!")
                            }
                        },
                        onOpenBlankLogin = {
                            loginPrefillAccount = null
                            isLoginMode = true
                        },
                        onLoginAccount = { rec ->
                            manager.clearLoginSessionData {
                                loginPrefillAccount = rec
                                isLoginMode = true
                            }
                        },
                        onCopyText = { label, value ->
                            manager.copyPlainText(label, value)
                            showBanner("$label copied!")
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(8f)
                    )
                }

                // ==========================================================
                // LOGIN MODE OVERLAY (Opened from ID Vault or Account Login)
                // Top bar has UID Copy & Cookies Copy + Facebook Login WebView
                // ==========================================================
                if (isLoginMode) {
                    LoginModeOverlay(
                        manager = manager,
                        prefillNumber = loginPrefillAccount?.number.orEmpty(),
                        prefillPassword = loginPrefillAccount?.password.orEmpty(),
                        onBackToHome = { isLoginMode = false },
                        onShowMessage = showBanner,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(10f)
                    )
                }
            }
        }

        // Animated capsule Notification Overlay (replaces rectangular Snackbar box)
        AnimatedVisibility(
            visible = bannerMsg != null,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow)
            ) { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 62.dp, start = 14.dp, end = 14.dp)
                .zIndex(30f)
        ) {
            val text = bannerMsg.orEmpty()
            val isErr = text.contains("error", ignoreCase = true) ||
                text.contains("limit", ignoreCase = true) ||
                text.contains("fail", ignoreCase = true) ||
                text.contains("expired", ignoreCase = true) ||
                text.contains("cannot", ignoreCase = true)
            val isOk = !isErr && (
                text.contains("otp", ignoreCase = true) ||
                    text.contains("fresh", ignoreCase = true) ||
                    text.contains("copied", ignoreCase = true) ||
                    text.contains("created", ignoreCase = true) ||
                    text.contains("saved", ignoreCase = true)
                )
            val accent = when {
                isErr -> RoseSoft
                isOk -> EmeraldBright
                else -> ElectricBlueSoft
            }
            val border = when {
                isErr -> RoseAlert.copy(alpha = 0.75f)
                isOk -> EmeraldSuccess.copy(alpha = 0.75f)
                else -> ElectricBlueBright.copy(alpha = 0.7f)
            }
            Surface(
                shape = RoundedCornerShape(50.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.2.dp, border),
                shadowElevation = 12.dp,
                modifier = Modifier.clickable { bannerMsg = null }
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(SlateCard, ObsidianSurface)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = when {
                            isErr -> Icons.Default.ErrorOutline
                            isOk -> Icons.Default.CheckCircle
                            else -> Icons.Default.NotificationsActive
                        },
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = text,
                        color = when {
                            isErr -> PeachWarm
                            isOk -> MintNeon
                            else -> SkyIce
                        },
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Auto Create Setup Sheet (Custom Password + Auto Virtual Name + Fresh Number Check + Range Picker)
        if (showAutoSetupSheet) {
            AutoCreateSetupSheet(
                customPassword = customPassword,
                autoVirtualNameEnabled = autoVirtualNameEnabled,
                freshCheckEnabled = freshCheckEnabled,
                virtualIdentity = virtualIdentity,
                selectedRange = eliteViewModel.activeSelectedRange(),
                onSavePassword = { pwd ->
                    eliteViewModel.updateCustomPassword(pwd)
                    showBanner("Custom password saved!")
                },
                onToggleAutoVirtualName = { enabled ->
                    eliteViewModel.setAutoVirtualNameEnabled(enabled)
                },
                onToggleFreshCheck = { enabled ->
                    eliteViewModel.setFreshNumberCheckEnabled(enabled)
                },
                onRegenerateVirtualName = {
                    eliteViewModel.regenerateVirtualIdentity()
                },
                onUpdateManualName = { first, last ->
                    eliteViewModel.setManualVirtualName(first, last)
                },
                onOpenRangePicker = {
                    showAutoSetupSheet = false
                    when (selectedPanel) {
                        1 -> eliteViewModel.loadSmsLyticRanges()
                        2 -> eliteViewModel.loadCloud2009Ranges()
                        else -> eliteViewModel.loadFacebookRanges()
                    }
                    showRangesSheet = true
                },
                onStartAutoCreate = {
                    showAutoSetupSheet = false
                    showBanner("Setup saved! Tap Start to create accounts")
                },
                onDismiss = { showAutoSetupSheet = false }
            )
        }

        // 3-Dot -> Facebook Ranges Sheet (Select range only; waits for explicit Start button tap)
        if (showRangesSheet) {
            FacebookRangesSheet(
                state = rangesState,
                smsLyticState = smsLyticRangesState,
                cloud2009State = cloud2009RangesState,
                activePanel = selectedPanel,
                autoCreateEnabled = autoCreateOnRangeSelect,
                freshCheckEnabled = freshCheckEnabled,
                onToggleAutoCreateEnabled = { enabled ->
                    eliteViewModel.setAutoCreateOnRangeSelect(enabled)
                },
                onToggleFreshCheck = { enabled ->
                    eliteViewModel.setFreshNumberCheckEnabled(enabled)
                },
                onSelectPanel = { panelIdx ->
                    eliteViewModel.selectPanel(panelIdx)
                },
                onRefreshArzen = { eliteViewModel.loadFacebookRanges() },
                onRefreshSmsLytic = { eliteViewModel.loadSmsLyticRanges() },
                onRefreshCloud2009 = { eliteViewModel.loadCloud2009Ranges() },
                onSelectArzenRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(0, rangeItem)
                    val iso = CountryFlagHelper.isoCodeFor(rangeItem.country, rangeItem.dial.ifBlank { rangeItem.prefix })
                    showBanner("Range selected: ${rangeItem.flagEmoji} $iso ${rangeItem.range} • Tap Start")
                },
                onSelectSmsLyticRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(1, rangeItem)
                    val iso = CountryFlagHelper.isoCodeFor(rangeItem.country, rangeItem.dial.ifBlank { rangeItem.prefix })
                    showBanner("Range selected: ${rangeItem.flagEmoji} $iso ${rangeItem.range} • Tap Start")
                },
                onSelectCloud2009Range = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.selectFacebookRange(2, rangeItem)
                    val iso = CountryFlagHelper.isoCodeFor(rangeItem.country, rangeItem.dial.ifBlank { rangeItem.prefix })
                    showBanner("Range selected: ${rangeItem.flagEmoji} $iso ${rangeItem.range} • Tap Start")
                },
                onDismiss = { showRangesSheet = false }
            )
        }

        // 3-Dot -> Live Console (Facebook SMS Feed)
        if (showConsoleSheet) {
            LiveConsoleSheet(
                state = consoleState,
                smsLyticState = smsLyticConsoleState,
                cloud2009State = cloud2009ConsoleState,
                activePanel = selectedPanel,
                onSelectPanel = { panelIdx ->
                    eliteViewModel.selectPanel(panelIdx)
                },
                onStartArzenPolling = { eliteViewModel.startConsolePolling() },
                onStopArzenPolling = { eliteViewModel.stopConsolePolling() },
                onRefreshArzenNow = { eliteViewModel.refreshConsoleOnce() },
                onStartSmsLyticPolling = { eliteViewModel.startSmsLyticConsolePolling() },
                onStopSmsLyticPolling = { eliteViewModel.stopSmsLyticConsolePolling() },
                onRefreshSmsLyticNow = { eliteViewModel.refreshSmsLyticConsoleOnce() },
                onStartCloud2009Polling = { eliteViewModel.startCloud2009ConsolePolling() },
                onStopCloud2009Polling = { eliteViewModel.stopCloud2009ConsolePolling() },
                onRefreshCloud2009Now = { eliteViewModel.refreshCloud2009ConsoleOnce() },
                onUseRangeFromHit = { hit ->
                    showConsoleSheet = false
                    val rangeObj = com.example.data.FacebookRangeItem(
                        range = hit.range,
                        prefix = hit.range.replace("X", "", ignoreCase = true),
                        country = hit.country,
                        dial = hit.dialCode,
                        count = maxOf(hit.hitCount, 1),
                        lastAt = hit.ts,
                        bulk = false,
                        isHot = true,
                        flagEmoji = hit.flagEmoji
                    )
                    eliteViewModel.selectFacebookRange(hit.sourcePanel, rangeObj)
                    val iso = CountryFlagHelper.isoCodeFor(rangeObj.country, rangeObj.dial.ifBlank { rangeObj.prefix })
                    showBanner("Range selected: ${rangeObj.flagEmoji} $iso ${rangeObj.range} • Tap Start")
                },
                onDismiss = { showConsoleSheet = false }
            )
        }

        // Music Player Sheet (Beside Clear Data — keeps playing in background until turned OFF)
        if (showMusicSheet) {
            MusicPlayerSheet(
                musicState = musicState,
                onPlayTrack = { trackIdx ->
                    MusicPlayerService.playTrack(context, trackIdx)
                },
                onTogglePlayPause = {
                    MusicPlayerService.togglePlayPause(context)
                },
                onNextTrack = {
                    MusicPlayerService.nextTrack(context)
                },
                onToggleLoopSingle = {
                    MusicPlayerService.toggleLoopSingle(context)
                },
                onStopMusic = {
                    MusicPlayerService.stopMusic(context)
                    showBanner("Music turned OFF")
                },
                onDismiss = { showMusicSheet = false }
            )
        }

        // 3-Dot -> Number & OTP History (Passwords hidden)
        if (showHistorySheet) {
            NumberOtpHistorySheet(
                history = historyState.entries,
                isLoading = historyState.isLoading,
                onRefreshHistory = { eliteViewModel.refreshNumberOtpHistory() },
                onClearHistory = { eliteViewModel.clearLocalNumberHistory() },
                onCopyNumber = { num ->
                    manager.copyPlainText("Phone Number", num)
                    showBanner("Copied number: $num")
                },
                onCopyOtp = { otp ->
                    manager.injectOtpIntoFacebook(otp, copyToClipboardAlso = true, fillIntoPage = true)
                    showBanner("OTP $otp copied & pasted!")
                },
                onDismiss = { showHistorySheet = false }
            )
        }

        // E lite AI Assistant Bottom Sheet (with Top 3 startup briefing & Tools explanations)
        if (showAiSheet) {
            EliteAiChatSheet(
                messages = aiMessages,
                topThreeRanges = topThreeRanges,
                isThinking = isAiThinking,
                onSendMessage = { prompt -> eliteViewModel.sendAiMessage(prompt) },
                onUseTopRange = { insight ->
                    eliteViewModel.useTopRangeInsight(insight)
                    showAiSheet = false
                    showBanner("Range selected: ${insight.flagEmoji} ${insight.country} ${insight.range} (${insight.codeDigitLabel})")
                },
                onRefreshTopRanges = { eliteViewModel.runStartupTopRangesBriefingIfNeeded(forceRefresh = true) },
                onClearChat = { eliteViewModel.clearAiChat() },
                onDismiss = { showAiSheet = false }
            )
        }

        // Secret 5-Tap E Logo Owner Key Approval Sheet (snshakib72327 gate, No Firebase)
        if (showOwnerApprovalSheet) {
            OwnerKeyApprovalSheet(
                approvedKeys = approvedKeys,
                onApproveUserKey = { key6, note ->
                    eliteViewModel.approveUserKey(key6, note)
                },
                onCopyApprovalCode = { label, value ->
                    manager.copyPlainText(label, value)
                    showBanner("$label copied: $value")
                },
                onDismiss = { showOwnerApprovalSheet = false }
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun LoginModeOverlay(
    manager: MultiAccountManager,
    prefillNumber: String,
    prefillPassword: String,
    onBackToHome: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestPrefillNum by rememberUpdatedState(prefillNumber)
    val latestPrefillPass by rememberUpdatedState(prefillPassword)
    val loginGen = manager.loginWebViewGeneration

    DisposableEffect(Unit) {
        onDispose {
            manager.unregisterLoginWebView()
        }
    }

    val progress = manager.loginLoadingProgress
    val errorText = manager.loginError
    val isLoading = progress in 1..99

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBg)
            .imePadding()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        LoginModeTopBar(
            onBackToHome = onBackToHome,
            onCopyUid = {
                manager.copyLoginUid { _, msg -> onShowMessage(msg) }
            },
            onCopyCookies = {
                manager.copyLoginCookies { _, msg -> onShowMessage(msg) }
            },
            onClearLogin = {
                manager.clearLoginSessionData {
                    onShowMessage("Login session & cookies cleared!")
                }
            },
            onReloadLogin = {
                manager.reloadLoginWebView()
            }
        )

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            key(loginGen) {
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
                            manager.configureLoginWebView(this)
                            setDownloadListener { _, _, _, _, _ -> }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    super.onProgressChanged(view, newProgress)
                                    if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                    manager.loginLoadingProgress = newProgress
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

                                override fun onJsBeforeUnload(
                                    view: WebView?,
                                    url: String?,
                                    message: String?,
                                    result: JsResult?
                                ): Boolean {
                                    result?.confirm()
                                    return true
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    runCatching { request?.deny() }
                                }

                                override fun onPermissionRequestCanceled(request: PermissionRequest?) {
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
                                    callback: GeolocationPermissions.Callback?
                                ) {
                                    runCatching { callback?.invoke(origin, false, false) }
                                }

                                override fun onCloseWindow(window: WebView?) {
                                    // Keep login WebView safely attached
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: android.os.Message?
                                ): Boolean = false

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    return manager.onFileChooserRequested(filePathCallback, fileChooserParams)
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                private fun handleLoginOverrideUrl(view: WebView?, rawUrl: String?): Boolean {
                                    if ((view as? SyncWebView)?.isDestroyedSafely == true) return true
                                    val urlStr = rawUrl ?: return false
                                    if (urlStr == "about:blank" ||
                                        urlStr.startsWith("http://") ||
                                        urlStr.startsWith("https://")
                                    ) {
                                        return false
                                    }
                                    if (urlStr.startsWith("fb://") || urlStr.startsWith("fb-messenger://")) {
                                        val resolved = manager.resolveLoginFacebookUrl(urlStr)
                                        if (!resolved.isNullOrBlank()) {
                                            runCatching { view?.loadUrl(resolved) }
                                        }
                                        return true
                                    }
                                    if (urlStr.startsWith("intent://")) {
                                        try {
                                            val intent = Intent.parseUri(urlStr, Intent.URI_INTENT_SCHEME)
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
                                    // Block external sms:/whatsapp:/tel:/market: schemes cleanly inside E lite
                                    return true
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean = handleLoginOverrideUrl(view, request?.url?.toString())

                                @Suppress("OverridingDeprecatedMember")
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    url: String?
                                ): Boolean = handleLoginOverrideUrl(view, url)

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
                                    manager.loginError = null
                                    manager.loginLoadingProgress = 10
                                    manager.refreshLoginBackState()
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    super.onPageFinished(view, url)
                                    if ((view as? SyncWebView)?.isDestroyedSafely == true) return
                                    manager.loginLoadingProgress = 100
                                    manager.refreshLoginBackState()
                                    val lower = url.orEmpty().lowercase()
                                    val isLoginFormUrl = lower.isNotBlank() &&
                                        !lower.contains("checkpoint") &&
                                        !lower.contains("confirm") &&
                                        !lower.contains("two_step") &&
                                        !lower.contains("recover") &&
                                        !lower.contains("sms") &&
                                        (lower.contains("/login") || lower.endsWith("facebook.com/") || lower.contains("next="))
                                    if (isLoginFormUrl && latestPrefillNum.isNotBlank()) {
                                        manager.injectLoginCredentialsJs(view, latestPrefillNum, latestPrefillPass)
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
                                    if (code == ERROR_UNKNOWN ||
                                        desc.contains("ERR_ABORTED", ignoreCase = true) ||
                                        desc.contains("ERR_CACHE_MISS", ignoreCase = true) ||
                                        desc.contains("ERR_CONNECTION_ABORTED", ignoreCase = true)
                                    ) {
                                        return
                                    }
                                    if (request?.isForMainFrame == true) {
                                        manager.loginError = desc.ifBlank { "Unable to connect to Facebook Login" }
                                    }
                                }

                                override fun onRenderProcessGone(
                                    view: WebView?,
                                    detail: RenderProcessGoneDetail?
                                ): Boolean {
                                    val lastUrl = runCatching { view?.url }.getOrNull()
                                    manager.handleLoginRenderProcessCrash(lastUrl)
                                    return true
                                }
                            }

                            runCatching { loadUrl(manager.loginRecoveryUrl) }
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
                            manager.destroyLoginWebViewIfMatch(child)
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("facebook_login_webview")
                )
            }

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
                        tint = CoralPink,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Connection failed",
                        color = GoldSpark,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = errorText,
                        color = SkyIce,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = { manager.reloadLoginWebView() },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "Retry",
                            color = PureWhite,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
