package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.DEV_TELEGRAM_HANDLE
import com.example.data.LocalEliteStore
import com.example.data.SmsLyticApi
import com.example.data.VirtualIdentity
import com.example.ui.EliteViewModel
import com.example.ui.components.ActiveNumberOtpBanner
import com.example.ui.components.AutoCreateSetupSheet
import com.example.ui.components.DeveloperSplashOverlay
import com.example.ui.components.EliteBottomControls
import com.example.ui.components.EliteTopBar
import com.example.ui.components.FacebookAppHelper
import com.example.ui.components.FacebookPaneView
import com.example.ui.components.FacebookRangesSheet
import com.example.ui.components.ForceFacebookAppSheet
import com.example.ui.components.InstalledFacebookApp
import com.example.ui.components.LiveConsoleSheet
import com.example.ui.components.MultiAccountManager
import com.example.ui.components.NumberOtpHistorySheet
import android.widget.Toast
import androidx.compose.runtime.key
import androidx.credentials.CredentialManager
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOutFromGoogle
import com.example.data.AccessControlRepository
import com.example.data.AppRunMode
import com.example.data.DeviceKeyStatus
import com.example.data.UiState
import com.example.data.buildDeviceDisplayName
import com.example.ui.AccessControlViewModel
import com.example.ui.components.AdminControlSheet
import com.example.ui.components.AppStatusLockScreen
import com.example.ui.components.AuthGateScreen
import com.example.ui.components.KeyApprovalScreen
import com.example.ui.components.SecurityErrorGateScreen
import com.example.ui.components.SecurityVerificationLoadingScreen
import com.example.ui.theme.MyApplicationTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ensureWebViewCacheDirs()
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true) {
                EliteRootApp()
            }
        }
    }

    private fun ensureWebViewCacheDirs() {
        try {
            val baseCache = java.io.File(cacheDir, "WebView/Default/HTTP Cache/Code Cache")
            java.io.File(baseCache, "js").mkdirs()
            java.io.File(baseCache, "wasm").mkdirs()
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun EliteRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showIntroSplash by remember { mutableStateOf(true) }
    var showWelcomeMsg by remember { mutableStateOf(true) }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = {},
            onUnauthenticated = {}
        )
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1000L)
        showWelcomeMsg = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
    ) {
        val user = currentUser
        if (user == null) {
            AuthGateScreen(
                onAuthSuccess = {},
                onOpenTelegramLeader = {
                    FacebookAppHelper.openTelegramProfile(context, DEV_TELEGRAM_HANDLE)
                }
            )
        } else {
            key(user.uid) {
                AuthenticatedEliteSession(
                    currentUserId = user.uid,
                    currentUserEmail = user.email.orEmpty(),
                    isEmailVerified = user.isEmailVerified,
                    onSignOut = {
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    }
                )
            }
        }

        // Dynamic 1-second Welcome message banner
        androidx.compose.animation.AnimatedVisibility(
            visible = showWelcomeMsg,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 16.dp)
        ) {
            androidx.compose.material3.Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF10B981),
                shadowElevation = 8.dp
            ) {
                Text(
                    text = "Welcome to E lite",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // 5-Second Welcome Overlay: @shakib_Ahmed_007 & clickable "Developed by Shakib"
        androidx.compose.animation.AnimatedVisibility(
            visible = showIntroSplash,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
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
private fun AuthenticatedEliteSession(
    currentUserId: String,
    currentUserEmail: String,
    isEmailVerified: Boolean,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val localStore = remember(context.applicationContext) { LocalEliteStore(context.applicationContext) }
    val localDeviceKey = remember(localStore) { localStore.getOrCreateDeviceKey() }
    val deviceName = remember { buildDeviceDisplayName() }

    val accessViewModel: AccessControlViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AccessControlViewModel(
                    repository = AccessControlRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    isEmailVerified = isEmailVerified,
                    localDeviceKey = localDeviceKey,
                    deviceName = deviceName
                )
            }
        }
    )

    val appConfigState by accessViewModel.appConfigState.collectAsStateWithLifecycle()
    val deviceKeyState by accessViewModel.deviceKeyState.collectAsStateWithLifecycle()
    val allDeviceKeysState by accessViewModel.allDeviceKeysState.collectAsStateWithLifecycle()
    val syncError by accessViewModel.syncMessage.collectAsStateWithLifecycle()

    var showAdminSheet by remember { mutableStateOf(false) }

    val resolvedAppConfig = (appConfigState as? UiState.Success)?.data
    val appRunMode = resolvedAppConfig?.runMode() ?: AppRunMode.ACTIVE

    val canEnterWorkspace = if (accessViewModel.isAdmin) {
        true
    } else {
        when {
            appConfigState is UiState.Success &&
                appRunMode == AppRunMode.ACTIVE &&
                deviceKeyState is UiState.Success -> {
                val license = (deviceKeyState as UiState.Success).data
                license != null && license.keyStatus() == DeviceKeyStatus.APPROVED
            }
            else -> false
        }
    }

    if (canEnterWorkspace) {
        val eliteViewModel: EliteViewModel = viewModel(
            key = currentUserId,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    EliteViewModel(
                        localStore = LocalEliteStore(app),
                        arzenApi = ArzenSmsApi(),
                        smsLyticApi = SmsLyticApi(),
                        cloud2009Api = Cloud2009Api()
                    )
                }
            }
        )

        EliteWorkspace(
            eliteViewModel = eliteViewModel,
            isAdmin = accessViewModel.isAdmin,
            appRunMode = appRunMode,
            userEmail = currentUserEmail,
            onOpenAdminPanel = {
                if (accessViewModel.isAdmin) {
                    showAdminSheet = true
                }
            },
            onSignOut = onSignOut
        )

        if (showAdminSheet && accessViewModel.isAdmin) {
            AdminControlSheet(
                appConfigState = appConfigState,
                allKeysState = allDeviceKeysState,
                adminEmail = currentUserEmail,
                onUpdateAppConfig = { mode, msg, ver ->
                    accessViewModel.updateAppConfig(mode, msg, ver) { res ->
                        val toastMsg = res.fold(
                            onSuccess = { "App status updated to ${mode.name}" },
                            onFailure = { err -> err.localizedMessage ?: "Failed to update app status" }
                        )
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                    }
                },
                onUpdateKeyStatus = { keyId, newStatus ->
                    accessViewModel.setDeviceKeyStatus(keyId, newStatus) { res ->
                        val toastMsg = res.fold(
                            onSuccess = { "Key $keyId → ${newStatus.name}" },
                            onFailure = { err -> err.localizedMessage ?: "Failed to update key" }
                        )
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteKey = { keyId ->
                    accessViewModel.deleteDeviceKey(keyId) { res ->
                        val toastMsg = res.fold(
                            onSuccess = { "Deleted key $keyId" },
                            onFailure = { err -> err.localizedMessage ?: "Failed to delete key" }
                        )
                        Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
                    }
                },
                onDismiss = { showAdminSheet = false }
            )
        }
    } else {
        when {
            appConfigState is UiState.Loading -> {
                SecurityVerificationLoadingScreen()
            }
            appConfigState is UiState.Error -> {
                SecurityErrorGateScreen(
                    errorMessage = (appConfigState as UiState.Error).message,
                    userEmail = currentUserEmail,
                    onRetry = { accessViewModel.refreshAll() },
                    onSignOut = onSignOut
                )
            }
            resolvedAppConfig != null && resolvedAppConfig.runMode() != AppRunMode.ACTIVE -> {
                AppStatusLockScreen(
                    mode = resolvedAppConfig.runMode(),
                    statusMessage = resolvedAppConfig.statusMessage,
                    latestVersion = resolvedAppConfig.latestVersion,
                    userEmail = currentUserEmail,
                    onRefresh = { accessViewModel.refreshAll() },
                    onOpenTelegramLeader = {
                        FacebookAppHelper.openTelegramProfile(context, DEV_TELEGRAM_HANDLE)
                    },
                    onSignOut = onSignOut
                )
            }
            deviceKeyState is UiState.Loading -> {
                SecurityVerificationLoadingScreen()
            }
            deviceKeyState is UiState.Error -> {
                SecurityErrorGateScreen(
                    errorMessage = (deviceKeyState as UiState.Error).message,
                    userEmail = currentUserEmail,
                    onRetry = { accessViewModel.refreshAll() },
                    onSignOut = onSignOut
                )
            }
            else -> {
                val license = (deviceKeyState as? UiState.Success)?.data
                KeyApprovalScreen(
                    deviceKey = localDeviceKey,
                    deviceName = deviceName,
                    userEmail = currentUserEmail,
                    keyStatus = license?.keyStatus() ?: DeviceKeyStatus.PENDING,
                    syncErrorMessage = syncError,
                    onRefreshStatus = { accessViewModel.refreshAll() },
                    onSignOut = onSignOut
                )
            }
        }
    }
}

@Composable
fun EliteWorkspace(
    eliteViewModel: EliteViewModel,
    isAdmin: Boolean = false,
    appRunMode: AppRunMode = AppRunMode.ACTIVE,
    userEmail: String = "",
    onOpenAdminPanel: () -> Unit = {},
    onSignOut: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showForceSheet by remember { mutableStateOf(false) }
    var showRangesSheet by remember { mutableStateOf(false) }
    var showConsoleSheet by remember { mutableStateOf(false) }
    var showAutoSetupSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }

    var installedFacebookApps by remember {
        mutableStateOf<List<InstalledFacebookApp>>(emptyList())
    }

    LaunchedEffect(Unit) {
        installedFacebookApps = FacebookAppHelper.discoverInstalledFacebookApps(context)
    }

    val rangesState by eliteViewModel.rangesState.collectAsStateWithLifecycle()
    val smsLyticRangesState by eliteViewModel.smsLyticRangesState.collectAsStateWithLifecycle()
    val cloud2009RangesState by eliteViewModel.cloud2009RangesState.collectAsStateWithLifecycle()
    val consoleState by eliteViewModel.consoleState.collectAsStateWithLifecycle()
    val smsLyticConsoleState by eliteViewModel.smsLyticConsoleState.collectAsStateWithLifecycle()
    val cloud2009ConsoleState by eliteViewModel.cloud2009ConsoleState.collectAsStateWithLifecycle()
    val historyState by eliteViewModel.historyState.collectAsStateWithLifecycle()
    val selectedPanel by eliteViewModel.selectedPanel.collectAsStateWithLifecycle()
    val autoCreateOnRangeSelect by eliteViewModel.autoCreateOnRangeSelect.collectAsStateWithLifecycle()
    val autoCreateSession by eliteViewModel.autoCreateState.collectAsStateWithLifecycle()
    val customPassword by eliteViewModel.customPassword.collectAsStateWithLifecycle()
    val autoVirtualNameEnabled by eliteViewModel.autoVirtualNameEnabled.collectAsStateWithLifecycle()
    val virtualIdentity by eliteViewModel.virtualIdentity.collectAsStateWithLifecycle()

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

    val onSessionReadyCallback: (ArzenNumberData, VirtualIdentity, String, Boolean) -> Unit =
        remember(manager) {
            { number, identity, password, runAutomation ->
                manager.startFacebookAutoCreateWithNumber(
                    fullNumber = number.fullNumber,
                    noPlusNumber = number.noPlusNumber,
                    firstName = identity.firstName,
                    lastName = identity.lastName,
                    password = password,
                    birthDay = identity.birthDay,
                    birthMonth = identity.birthMonth,
                    birthYear = identity.birthYear,
                    gender = identity.gender,
                    runAutomation = runAutomation
                )
                coroutineScope.launch {
                    val msg = if (runAutomation) {
                        "Auto Create ON: ${identity.fullName} • ${number.fullNumber}"
                    } else {
                        "Auto Create OFF (Manual): ${number.fullNumber} ready"
                    }
                    snackbarHostState.showSnackbar(msg)
                }
            }
        }

    val onOtpReceivedCallback: (String, String, ArzenNumberData) -> Unit =
        remember(manager) {
            { otp, _, _ ->
                manager.injectOtpIntoFacebook(otp, copyToClipboardAlso = true, fillIntoPage = false)
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("OTP $otp ready (copied) • Auto Create OFF")
                }
            }
        }

    // Auto-swap number when Facebook reports existing account; auto-turn OFF Auto Create on OTP step
    DisposableEffect(manager, eliteViewModel) {
        manager.onFacebookNumberAlreadyUsed = { _, reason ->
            eliteViewModel.swapToFreshNumber(
                reason = reason,
                isAutoDetectedDuplicate = true,
                onSessionReady = onSessionReadyCallback,
                onOtpReceived = onOtpReceivedCallback
            )
        }
        manager.onOtpScreenReached = {
            eliteViewModel.onOtpScreenReached()
            coroutineScope.launch {
                snackbarHostState.showSnackbar("OTP screen reached — Auto Create OFF (Manual mode)")
            }
        }
        onDispose {
            manager.onFacebookNumberAlreadyUsed = null
            manager.onOtpScreenReached = null
        }
    }

    // Preserve active WebViews across 1 / 2 / 3 layout changes
    val paneContents = remember(manager) {
        List(3) { index ->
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

    val anyOverlayOpen = showForceSheet || showRangesSheet || showConsoleSheet || showAutoSetupSheet || showHistorySheet
    BackHandler(enabled = anyOverlayOpen || manager.canAnyGoBack()) {
        when {
            showForceSheet -> showForceSheet = false
            showRangesSheet -> showRangesSheet = false
            showConsoleSheet -> showConsoleSheet = false
            showAutoSetupSheet -> showAutoSetupSheet = false
            showHistorySheet -> showHistorySheet = false
            else -> manager.handleSystemBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070B14))
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0F1A))
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            contentWindowInsets = WindowInsets(0.dp),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = Color(0xFF070B14)
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                EliteTopBar(
                    accountCount = manager.accountCount,
                    isAutoMode = manager.isAutoMode,
                    isTwoXSpeed = manager.isTwoXSpeed,
                    forcedAppLabel = manager.forcedAppLabel,
                    activeRangeLabel = autoCreateSession.selectedRange?.let { "${it.flagEmoji} ${it.range}" },
                    onClearAllData = {
                        manager.clearAllData {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("All Facebook data & cookies cleared!")
                            }
                        }
                    },
                    onOpenForceSheet = {
                        installedFacebookApps = FacebookAppHelper.discoverInstalledFacebookApps(context)
                        showForceSheet = true
                    },
                    onOpenAutoSetup = {
                        showAutoSetupSheet = true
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
                    onSelectAccountCount = { count ->
                        manager.updateAccountCount(count)
                        coroutineScope.launch {
                            val msg = if (count == 1) {
                                "1 Facebook account active"
                            } else {
                                "$count Cloud active • Sync ON"
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    },
                    onSetAutoMode = { enabled ->
                        manager.updateAutoMode(enabled)
                        coroutineScope.launch {
                            val msg = if (enabled) {
                                "Sync ON: Actions mirror across all panes"
                            } else {
                                "Sync OFF: Manual mode active"
                            }
                            snackbarHostState.showSnackbar(msg)
                        }
                    },
                    onReloadAll = {
                        manager.reloadAll()
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Reloading Facebook...")
                        }
                    },
                    isAdmin = isAdmin,
                    appRunMode = appRunMode,
                    userEmail = userEmail,
                    onOpenAdminPanel = onOpenAdminPanel,
                    onSignOut = onSignOut
                )

                if (isAdmin && appRunMode != AppRunMode.ACTIVE) {
                    val bannerColor = if (appRunMode == AppRunMode.OFF) Color(0xFF9F1239) else Color(0xFFB45309)
                    val bannerText = if (appRunMode == AppRunMode.OFF) {
                        "ADMIN NOTICE: App is currently OFF for users • Tap to turn ON"
                    } else {
                        "ADMIN NOTICE: App Update screen is active for users • Tap to manage"
                    }
                    androidx.compose.material3.Surface(
                        onClick = onOpenAdminPanel,
                        color = bannerColor,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = bannerText,
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Control Deck: Dark Mode & Desktop Site + UID, Cookies, 2x Speed + Pass Setup & 1-Tap Auto Create
                EliteBottomControls(
                    isDarkMode = manager.isDarkMode,
                    isDesktopMode = manager.isDesktopMode,
                    isTwoXSpeed = manager.isTwoXSpeed,
                    isAutoCreateActive = autoCreateSession.isAutoLoopActive,
                    customPasswordPreview = customPassword,
                    autoVirtualNameEnabled = autoVirtualNameEnabled,
                    activePaneNumber = manager.lastActivePane + 1,
                    totalPanes = manager.accountCount,
                    onToggleDarkMode = { enabled ->
                        manager.updateDarkMode(enabled)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (enabled) "Dark Mode ON" else "Dark Mode OFF"
                            )
                        }
                    },
                    onToggleDesktopMode = { enabled ->
                        manager.updateDesktopMode(enabled)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (enabled) "Desktop Site ON" else "Desktop Site OFF"
                            )
                        }
                    },
                    onCopyUid = {
                        manager.copyActiveAccountUid { _, msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    onCopyCookies = {
                        manager.copyActiveAccountCookies { _, msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    onToggleTwoXSpeed = { enabled ->
                        manager.updateTwoXSpeed(enabled)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                if (enabled) "2× Speed Mode ON" else "2× Speed Mode OFF"
                            )
                        }
                    },
                    onOpenAutoSetup = {
                        showAutoSetupSheet = true
                    },
                    onOneTapAutoCreate = {
                        eliteViewModel.toggleAutoCreate(
                            onTurnedOffManual = {
                                manager.stopAutoCreateAutomationOnly()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Auto Create OFF • Work manually with your number")
                                }
                            },
                            onResumeExisting = {
                                manager.resumeFacebookAutoCreate()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Auto Create ON • Filling Name, DOB, Number & Pass...")
                                }
                            },
                            onSessionReady = onSessionReadyCallback,
                            onOtpReceived = onOtpReceivedCallback,
                            onFallbackError = { errMsg ->
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar(errMsg)
                                }
                                showRangesSheet = true
                            }
                        )
                    }
                )

                // Active Auto-Create Virtual Name, Custom Pass, Number & OTP Box HUD
                ActiveNumberOtpBanner(
                    session = autoCreateSession,
                    onCopyNumber = { num ->
                        manager.copyPlainText("Phone Number", num)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Copied number: $num")
                        }
                    },
                    onCopyText = { label, value ->
                        manager.copyPlainText(label, value)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("$label copied: $value")
                        }
                    },
                    onCopyAndPasteOtp = { otp ->
                        manager.injectOtpIntoFacebook(otp, copyToClipboardAlso = true)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("OTP $otp copied & pasted!")
                        }
                    },
                    onSwapNumber = {
                        eliteViewModel.swapToFreshNumber(
                            reason = "Manual number swap",
                            isAutoDetectedDuplicate = false,
                            onSessionReady = onSessionReadyCallback,
                            onOtpReceived = onOtpReceivedCallback
                        )
                    },
                    onCancelSession = {
                        eliteViewModel.cancelActiveNumber()
                        manager.clearAutoCreateTargets()
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Auto Create session stopped")
                        }
                    }
                )

                // Multi-Account Home Page Grid (1 to 3 Facebook panes)
                val count = manager.accountCount
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF070B14))
                        .then(if (count > 1) Modifier.padding(4.dp) else Modifier)
                ) {
                    when (count) {
                        1 -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                paneContents[0](1, false)
                            }
                        }
                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    paneContents[0](2, false)
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    paneContents[1](2, false)
                                }
                            }
                        }
                        else -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    paneContents[0](3, false)
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    paneContents[1](3, false)
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    paneContents[2](3, false)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Auto Create Setup Sheet (Custom Password + Auto Virtual Name + Range Picker)
        if (showAutoSetupSheet) {
            AutoCreateSetupSheet(
                customPassword = customPassword,
                autoVirtualNameEnabled = autoVirtualNameEnabled,
                virtualIdentity = virtualIdentity,
                selectedRange = eliteViewModel.activeSelectedRange(),
                onSavePassword = { pwd ->
                    eliteViewModel.updateCustomPassword(pwd)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Custom password saved!")
                    }
                },
                onToggleAutoVirtualName = { enabled ->
                    eliteViewModel.setAutoVirtualNameEnabled(enabled)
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
                    eliteViewModel.startOneTapAutoCreate(
                        runAutomation = true,
                        onSessionReady = onSessionReadyCallback,
                        onOtpReceived = onOtpReceivedCallback,
                        onFallbackError = { errMsg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(errMsg)
                            }
                        }
                    )
                },
                onDismiss = { showAutoSetupSheet = false }
            )
        }

        // Force Facebook App Selection & Face Join Sheet
        if (showForceSheet) {
            ForceFacebookAppSheet(
                installedApps = installedFacebookApps,
                selectedPackage = manager.forcedAppPackage,
                currentPageUrl = manager.getActivePaneUrl(),
                accountCount = manager.accountCount,
                onSelectAccountCount = { count ->
                    manager.updateAccountCount(count)
                    coroutineScope.launch {
                        val msg = if (count == 1) {
                            "1 Cloud active"
                        } else {
                            "$count Cloud active • Sync ON"
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onRefreshApps = {
                    installedFacebookApps = FacebookAppHelper.discoverInstalledFacebookApps(context)
                },
                onSelectApp = { app ->
                    manager.selectForcedApp(app)
                },
                onRunInsideElite = { app, url ->
                    manager.runForceInsideElite(app, url)
                    showForceSheet = false
                    coroutineScope.launch {
                        val msg = if (app == null) {
                            "Running Facebook Official inside E lite (${manager.accountCount}C)"
                        } else {
                            "Running ${app.label} inside E lite (${manager.accountCount}C)"
                        }
                        snackbarHostState.showSnackbar(msg)
                    }
                },
                onOpenExternalApp = { app, url ->
                    val opened = FacebookAppHelper.openInFacebookApp(
                        context = context,
                        packageName = app.packageName,
                        targetUrl = url?.takeIf { it.isNotBlank() } ?: manager.getActivePaneUrl()
                    )
                    if (!opened) {
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Unable to launch ${app.label}")
                        }
                    }
                },
                onDismiss = { showForceSheet = false }
            )
        }

        // 3-Dot -> Facebook Ranges Sheet (Auto Facebook Create or Manual Number)
        if (showRangesSheet) {
            FacebookRangesSheet(
                state = rangesState,
                smsLyticState = smsLyticRangesState,
                cloud2009State = cloud2009RangesState,
                activePanel = selectedPanel,
                autoCreateEnabled = autoCreateOnRangeSelect,
                onToggleAutoCreateEnabled = { enabled ->
                    eliteViewModel.setAutoCreateOnRangeSelect(enabled)
                },
                onSelectPanel = { panelIdx ->
                    eliteViewModel.selectPanel(panelIdx)
                },
                onRefreshArzen = { eliteViewModel.loadFacebookRanges() },
                onRefreshSmsLytic = { eliteViewModel.loadSmsLyticRanges() },
                onRefreshCloud2009 = { eliteViewModel.loadCloud2009Ranges() },
                onSelectArzenRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.startAutoCreateWithRange(
                        rangeItem = rangeItem,
                        runAutomation = autoCreateOnRangeSelect,
                        onSessionReady = onSessionReadyCallback,
                        onOtpReceived = onOtpReceivedCallback
                    )
                },
                onSelectSmsLyticRange = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.startSmsLyticAutoCreateWithRange(
                        rangeItem = rangeItem,
                        runAutomation = autoCreateOnRangeSelect,
                        onSessionReady = onSessionReadyCallback,
                        onOtpReceived = onOtpReceivedCallback
                    )
                },
                onSelectCloud2009Range = { rangeItem ->
                    showRangesSheet = false
                    eliteViewModel.startCloud2009AutoCreateWithRange(
                        rangeItem = rangeItem,
                        runAutomation = autoCreateOnRangeSelect,
                        onSessionReady = onSessionReadyCallback,
                        onOtpReceived = onOtpReceivedCallback
                    )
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
                    when (hit.sourcePanel) {
                        1 -> eliteViewModel.startSmsLyticAutoCreateWithRange(
                            rangeItem = rangeObj,
                            runAutomation = autoCreateOnRangeSelect,
                            onSessionReady = onSessionReadyCallback,
                            onOtpReceived = onOtpReceivedCallback
                        )
                        2 -> eliteViewModel.startCloud2009AutoCreateWithRange(
                            rangeItem = rangeObj,
                            runAutomation = autoCreateOnRangeSelect,
                            onSessionReady = onSessionReadyCallback,
                            onOtpReceived = onOtpReceivedCallback
                        )
                        else -> eliteViewModel.startAutoCreateFromRangeString(
                            rangeCode = hit.range,
                            country = hit.country,
                            runAutomation = autoCreateOnRangeSelect,
                            onSessionReady = onSessionReadyCallback,
                            onOtpReceived = onOtpReceivedCallback
                        )
                    }
                },
                onDismiss = { showConsoleSheet = false }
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
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Copied number: $num")
                    }
                },
                onCopyOtp = { otp ->
                    manager.injectOtpIntoFacebook(otp, copyToClipboardAlso = true, fillIntoPage = true)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("OTP $otp copied & pasted!")
                    }
                },
                onDismiss = { showHistorySheet = false }
            )
        }
    }
}
