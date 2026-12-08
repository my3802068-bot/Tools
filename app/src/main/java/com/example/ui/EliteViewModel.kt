package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ArzenApiException
import com.example.data.ArzenNumberData
import com.example.data.ArzenSmsApi
import com.example.data.Cloud2009Api
import com.example.data.CountryFlagHelper
import com.example.data.CreatedAccountRecord
import com.example.data.FacebookRangeItem
import com.example.data.LiveConsoleHit
import com.example.data.LocalEliteStore
import com.example.data.NumberHistoryEntry
import com.example.data.SmsLyticApi
import com.example.data.TelegramGroupForwarder
import com.example.data.VirtualIdentity
import com.example.data.VirtualNameGenerator
import com.example.service.OtpWatchService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RangesUiState(
    val isLoading: Boolean = false,
    val ranges: List<FacebookRangeItem> = emptyList(),
    val selectedRange: FacebookRangeItem? = null,
    val error: String? = null,
    val isApiKeyMissing: Boolean = false
)

data class ConsoleUiState(
    val isLoading: Boolean = false,
    val hits: List<LiveConsoleHit> = emptyList(),
    val perMin: List<Int> = emptyList(),
    val totalHits: Int = 0,
    val isLivePolling: Boolean = false,
    val error: String? = null
)

data class TelegramForwardUiState(
    val isEnabled: Boolean = true,
    val isTokenConfigured: Boolean = false,
    val isLiveRunning: Boolean = false,
    val forwardedCount: Int = 0,
    val lastError: String? = null
)

data class HistoryUiState(
    val isLoading: Boolean = false,
    val entries: List<NumberHistoryEntry> = emptyList(),
    val error: String? = null
)

data class AccountSlotState(
    val slotIndex: Int,
    val sourcePanel: Int,
    val selectedRange: FacebookRangeItem?,
    val number: ArzenNumberData? = null,
    val identity: VirtualIdentity,
    val password: String,
    val countryName: String = "",
    val dialCode: String = "",
    val flagEmoji: String = "🌍",
    val otpCode: String = "",
    val fullSmsMessage: String = "",
    val statusText: String = "Preparing...",
    val isAllocating: Boolean = true,
    val isPollingOtp: Boolean = false,
    val isSwapping: Boolean = false,
    val isCheckingFresh: Boolean = false,
    val isFreshVerified: Boolean = false,
    val registrationSubmitted: Boolean = false,
    val otpScreenReached: Boolean = false,
    val attemptNumber: Int = 1,
    val error: String? = null
) {
    val dobFormatted: String
        get() = "%02d/%02d/%04d".format(identity.birthDay, identity.birthMonth, identity.birthYear)
}

data class AutoCreateSessionState(
    val isActive: Boolean = false,
    val isAutoLoopActive: Boolean = false,
    val sourcePanel: Int = 0,
    val selectedRange: FacebookRangeItem? = null,
    val currentNumber: ArzenNumberData? = null,
    val virtualIdentity: VirtualIdentity? = null,
    val passwordUsed: String = "",
    val otpCode: String = "",
    val fullSmsMessage: String = "",
    val statusText: String = "",
    val isAllocating: Boolean = false,
    val isPollingOtp: Boolean = false,
    val isSwapping: Boolean = false,
    val isCheckingFresh: Boolean = false,
    val isFreshVerified: Boolean = false,
    val attemptNumber: Int = 0,
    val error: String? = null
)

data class ForgetSessionState(
    val isActive: Boolean = false,
    val queue: List<CreatedAccountRecord> = emptyList(),
    val currentIndex: Int = 0,
    val phaseStatus: String = "",
    val isPausedForCaptcha: Boolean = false,
    val captchaHint: String = "",
    val isWaitingOtp: Boolean = false,
    val lastOtp: String = "",
    val lastOtpNumber: String = "",
    val completedCount: Int = 0,
    val skippedCount: Int = 0,
    val error: String? = null
) {
    val currentAccount: CreatedAccountRecord?
        get() = queue.getOrNull(currentIndex)
}

enum class ConsoleLogLevel {
    INFO,
    SUCCESS,
    WARNING,
    ERROR
}

data class ConsoleLogEntry(
    val id: Long,
    val slotNumber: Int,
    val number: String,
    val flagEmoji: String,
    val title: String,
    val detail: String,
    val level: ConsoleLogLevel,
    val timeLabel: String
)

class EliteViewModel(
    private val localStore: LocalEliteStore,
    private val arzenApi: ArzenSmsApi,
    private val smsLyticApi: SmsLyticApi,
    private val cloud2009Api: Cloud2009Api,
    private val appContext: Context? = null,
    private val telegramForwarder: TelegramGroupForwarder = TelegramGroupForwarder.shared
) : ViewModel() {

    val customPassword: StateFlow<String> = localStore.customPassword
    val autoVirtualNameEnabled: StateFlow<Boolean> = localStore.autoVirtualNameEnabled
    val freshNumberCheckEnabled: StateFlow<Boolean> = localStore.freshNumberCheckEnabled
    val autoForgetEnabled: StateFlow<Boolean> = localStore.autoForgetEnabled
    val batchAccountCount: StateFlow<Int> = localStore.batchAccountCount
    val createdAccounts: StateFlow<List<CreatedAccountRecord>> = localStore.createdAccounts

    private val _selectedPanel = MutableStateFlow(0) // 0 = Source 1, 1 = Source 2, 2 = Source 3
    val selectedPanel: StateFlow<Int> = _selectedPanel.asStateFlow()

    fun selectPanel(panel: Int) {
        _selectedPanel.value = panel.coerceIn(0, 2)
    }

    private val _autoCreateOnRangeSelect = MutableStateFlow(true)
    val autoCreateOnRangeSelect: StateFlow<Boolean> = _autoCreateOnRangeSelect.asStateFlow()

    fun setAutoCreateOnRangeSelect(enabled: Boolean) {
        _autoCreateOnRangeSelect.value = enabled
    }

    fun setBatchAccountCount(count: Int) {
        localStore.setBatchAccountCount(count.coerceIn(1, 5))
    }

    fun clearCreatedAccountsConsole() {
        localStore.clearCreatedAccounts()
        if (!_autoCreateState.value.isActive) {
            slotOtpJobs.values.forEach { it.cancel() }
            slotOtpJobs.clear()
            appContext?.let { OtpWatchService.stopWatching(it) }
        }
    }

    fun syncPersistedStateFromDisk() {
        localStore.reloadCreatedAccountsFromDisk()
    }

    private fun saveCompletedSlotToIdVault(
        slot: AccountSlotState,
        otpOverride: String = "",
        statusOverride: String = "Created • Waiting OTP"
    ): Boolean {
        val num = slot.number ?: return false
        val nowSec = System.currentTimeMillis() / 1000L
        val expSec = if (num.expiresAt > 0L) num.expiresAt else (nowSec + 1200L)
        if (nowSec > expSec) {
            localStore.markCreatedAccountExpired(num.noPlusNumber, "Expired")
            return false
        }
        val effectiveOtp = otpOverride.ifBlank { slot.otpCode }.trim()
        val effectiveStatus = if (effectiveOtp.isNotBlank()) "Created • OTP Ready" else statusOverride
        val dobText = "%02d/%02d/%04d".format(
            slot.identity.birthDay,
            slot.identity.birthMonth,
            slot.identity.birthYear
        )
        localStore.recordCreatedAccount(
            CreatedAccountRecord(
                id = "${slot.sourcePanel}_${num.noPlusNumber}",
                slotNumber = slot.slotIndex + 1,
                name = slot.identity.fullName,
                dob = dobText,
                gender = slot.identity.gender,
                number = num.fullNumber,
                noPlusNumber = num.noPlusNumber,
                country = slot.countryName,
                dialCode = slot.dialCode,
                flagEmoji = slot.flagEmoji,
                password = slot.password,
                otp = effectiveOtp,
                status = effectiveStatus,
                timestampSec = nowSec,
                expiresAtSec = expSec,
                numberId = num.id,
                rentalId = num.rentalId,
                sourcePanel = slot.sourcePanel,
                isExpired = false
            )
        )
        return true
    }

    private val _virtualIdentity = MutableStateFlow(VirtualNameGenerator.generate())
    val virtualIdentity: StateFlow<VirtualIdentity> = _virtualIdentity.asStateFlow()

    private val _rangesState = MutableStateFlow(
        RangesUiState(isApiKeyMissing = !arzenApi.isApiKeyConfigured())
    )
    val rangesState: StateFlow<RangesUiState> = _rangesState.asStateFlow()

    private val _smsLyticRangesState = MutableStateFlow(RangesUiState())
    val smsLyticRangesState: StateFlow<RangesUiState> = _smsLyticRangesState.asStateFlow()

    private val _cloud2009RangesState = MutableStateFlow(RangesUiState())
    val cloud2009RangesState: StateFlow<RangesUiState> = _cloud2009RangesState.asStateFlow()

    private val _consoleState = MutableStateFlow(ConsoleUiState())
    val consoleState: StateFlow<ConsoleUiState> = _consoleState.asStateFlow()

    private val _smsLyticConsoleState = MutableStateFlow(ConsoleUiState())
    val smsLyticConsoleState: StateFlow<ConsoleUiState> = _smsLyticConsoleState.asStateFlow()

    private val _cloud2009ConsoleState = MutableStateFlow(ConsoleUiState())
    val cloud2009ConsoleState: StateFlow<ConsoleUiState> = _cloud2009ConsoleState.asStateFlow()

    private val _telegramForwardState = MutableStateFlow(
        TelegramForwardUiState(
            isEnabled = localStore.telegramForwardEnabled.value,
            isTokenConfigured = telegramForwarder.isBotTokenConfigured()
        )
    )
    val telegramForwardState: StateFlow<TelegramForwardUiState> = _telegramForwardState.asStateFlow()

    private val _historyState = MutableStateFlow(
        HistoryUiState(entries = localStore.numberHistory.value)
    )
    val historyState: StateFlow<HistoryUiState> = _historyState.asStateFlow()

    private val _autoCreateState = MutableStateFlow(AutoCreateSessionState())
    val autoCreateState: StateFlow<AutoCreateSessionState> = _autoCreateState.asStateFlow()

    private val _accountSlots = MutableStateFlow<List<AccountSlotState>>(emptyList())
    val accountSlots: StateFlow<List<AccountSlotState>> = _accountSlots.asStateFlow()

    private val _forgetState = MutableStateFlow(ForgetSessionState())
    val forgetState: StateFlow<ForgetSessionState> = _forgetState.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private var consoleLogSeq = 0L
    private var otpPollingJob: Job? = null
    private var forgetOtpJob: Job? = null
    private var forgetAdvanceJob: Job? = null
    private var autoForgetAfterCreateJob: Job? = null
    @Volatile
    private var forgetSmsRequestedAtSec: Long = 0L
    private val slotOtpJobs = mutableMapOf<Int, Job>()
    private var consolePollingJob: Job? = null
    private var smsLyticConsolePollingJob: Job? = null
    private var cloud2009ConsolePollingJob: Job? = null
    private var cloud2009TelegramBgJob: Job? = null
    private val cloud2009ForwardMutex = Mutex()
    private var lastAutoSwapMs: Long = 0L
    private var lastSwappedNoPlusNumber: String = ""
    private var checkLoopActive: Boolean = false
    private val seenOtpKeys = mutableSetOf<String>()
    private var resendRequestedAtSec: Long = 0L
    @Volatile
    private var batchAllocationComplete: Boolean = false

    private var activeSlotOtpCallback: ((slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit)? = null
    var onAutoStoppedAfterCreation: ((createdCount: Int, reason: String) -> Unit)? = null
    var onAutoForgetLaunched: (() -> Unit)? = null
    var onLaunchForgetForAccount: ((CreatedAccountRecord) -> Unit)? = null
    var onForgetOtpArrived: ((CreatedAccountRecord, String) -> Unit)? = null
    var onForgetQueueCompleted: ((completedCount: Int, skippedCount: Int) -> Unit)? = null

    private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        if (throwable is CancellationException) return@CoroutineExceptionHandler
        appendConsoleLog(
            slotIndex = 0,
            flagEmoji = "⚠️",
            title = "Recovered Background Error",
            detail = throwable.message ?: "Network or API error recovered safely",
            level = ConsoleLogLevel.ERROR
        )
    }

    init {
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.liveOtpEvents.collect { evt ->
                    handleIncomingOtpEvent(evt.noPlusNumber, evt.otp, evt.message, evt.status)
                }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                telegramForwarder.forwardedEvents.collect { added ->
                    _telegramForwardState.update { cur ->
                        cur.copy(
                            forwardedCount = cur.forwardedCount + added,
                            isLiveRunning = true,
                            lastError = null
                        )
                    }
                }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.telegramBridgeError.collect { err ->
                    _telegramForwardState.update { cur ->
                        cur.copy(lastError = err)
                    }
                }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.panel1ConsoleFlow.collect { snapshot ->
                    if (snapshot != null) {
                        _consoleState.update {
                            it.copy(
                                isLoading = false,
                                hits = snapshot.hits,
                                perMin = snapshot.perMin,
                                totalHits = snapshot.total,
                                error = null
                            )
                        }
                    }
                }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.panel2ConsoleFlow.collect { snapshot ->
                    if (snapshot != null) {
                        _smsLyticConsoleState.update {
                            it.copy(
                                isLoading = false,
                                hits = snapshot.hits,
                                perMin = snapshot.perMin,
                                totalHits = snapshot.total,
                                error = null
                            )
                        }
                    }
                }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.panel3ConsoleFlow.collect { snapshot ->
                    if (snapshot != null) {
                        _cloud2009ConsoleState.update {
                            it.copy(
                                isLoading = false,
                                hits = snapshot.hits,
                                perMin = snapshot.perMin,
                                totalHits = snapshot.total,
                                error = null
                            )
                        }
                    }
                }
            }
        }
        startCloud2009TelegramBackgroundBridge()
    }

    fun clearConsoleLogs() {
        _consoleLogs.value = emptyList()
    }

    fun appendConsoleLog(
        slotIndex: Int,
        number: String = "",
        flagEmoji: String = "🌍",
        title: String,
        detail: String,
        level: ConsoleLogLevel = ConsoleLogLevel.INFO
    ) {
        val cal = java.util.Calendar.getInstance()
        val timeText = "%02d:%02d:%02d".format(
            cal.get(java.util.Calendar.HOUR_OF_DAY),
            cal.get(java.util.Calendar.MINUTE),
            cal.get(java.util.Calendar.SECOND)
        )
        consoleLogSeq += 1L
        val entry = ConsoleLogEntry(
            id = consoleLogSeq,
            slotNumber = slotIndex + 1,
            number = number,
            flagEmoji = flagEmoji.ifBlank { "🌍" },
            title = title,
            detail = detail,
            level = level,
            timeLabel = timeText
        )
        _consoleLogs.update { list -> (listOf(entry) + list).take(80) }
    }

    fun reportSlotError(slotIndex: Int, title: String, detail: String) {
        val slot = _accountSlots.value.firstOrNull { it.slotIndex == slotIndex }
        appendConsoleLog(
            slotIndex = slotIndex,
            number = slot?.number?.fullNumber.orEmpty(),
            flagEmoji = slot?.flagEmoji ?: "⚠️",
            title = title,
            detail = detail,
            level = ConsoleLogLevel.ERROR
        )
    }

    fun failSlotRateLimit(slotIndex: Int, reason: String) {
        reportSlotError(slotIndex, "Facebook Rate Limit", reason)
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(
                        isAllocating = false,
                        isSwapping = false,
                        isCheckingFresh = false,
                        statusText = "FB Limit",
                        error = reason
                    )
                } else s
            }
        }
        if (slotIndex == 0 || _accountSlots.value.none { it.error == null }) {
            _autoCreateState.update { current ->
                if (!current.isActive) current
                else current.copy(
                    isAllocating = false,
                    isSwapping = false,
                    isCheckingFresh = false,
                    statusText = reason,
                    error = reason
                )
            }
        }
        checkBatchAutoStopCondition()
    }

    private fun handleIncomingOtpEvent(
        noPlusNumber: String,
        otp: String,
        message: String,
        status: String
    ) {
        val cleanNoPlus = noPlusNumber.filter { it.isDigit() }
        if (cleanNoPlus.isBlank()) return
        val cleanOtp = otp.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        val cleanMessage = message.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        val cleanStatus = status.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        val slots = _accountSlots.value
        val matchedSlots = slots.filter {
            it.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus
        }

        if (cleanOtp.isNotBlank()) {
            val savedRec = localStore.createdAccounts.value.firstOrNull {
                it.noPlusNumber.filter { c -> c.isDigit() } == cleanNoPlus
            }
            val readySlots = matchedSlots.filter { it.otpScreenReached || it.registrationSubmitted }
            if (readySlots.isEmpty() && savedRec == null) {
                return
            }
            var accepted = false
            if (readySlots.isNotEmpty()) {
                readySlots.forEach { slot ->
                    if (saveCompletedSlotToIdVault(slot, otpOverride = cleanOtp, statusOverride = "Created • OTP Ready")) {
                        accepted = true
                    }
                }
            } else if (savedRec != null) {
                accepted = localStore.updateCreatedAccountOtp(cleanNoPlus, cleanOtp, "Created • OTP Ready")
            }
            if (!accepted) {
                appendConsoleLog(
                    slotIndex = matchedSlots.firstOrNull()?.slotIndex ?: 0,
                    number = "+$cleanNoPlus",
                    flagEmoji = "⏱️",
                    title = "Expired Number Ignored",
                    detail = "Number +$cleanNoPlus already expired — OTP not delivered",
                    level = ConsoleLogLevel.WARNING
                )
                return
            }

            val firstMatched = matchedSlots.firstOrNull()
            appendConsoleLog(
                slotIndex = firstMatched?.slotIndex ?: 0,
                number = firstMatched?.number?.fullNumber ?: "+$cleanNoPlus",
                flagEmoji = firstMatched?.flagEmoji ?: "📩",
                title = "OTP Received & Auto-Copied: $cleanOtp",
                detail = "Account verified on ${firstMatched?.number?.fullNumber ?: "+$cleanNoPlus"}",
                level = ConsoleLogLevel.SUCCESS
            )
            if (matchedSlots.isNotEmpty()) {
                _accountSlots.update { currentList ->
                    currentList.map { slot ->
                        if (slot.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus) {
                            val updatedNum = slot.number.copy(
                                status = cleanStatus.ifBlank { "success" },
                                otp = cleanOtp,
                                message = cleanMessage
                            )
                            recordToHistory(updatedNum, sourcePanel = slot.sourcePanel, otp = cleanOtp, message = cleanMessage)
                            slot.copy(
                                number = updatedNum,
                                otpCode = cleanOtp,
                                fullSmsMessage = cleanMessage,
                                isPollingOtp = false,
                                isCheckingFresh = false,
                                otpScreenReached = true,
                                statusText = "OTP Ready & Copied: $cleanOtp"
                            )
                        } else slot
                    }
                }
                matchedSlots.forEach { slot ->
                    val updatedNum = slot.number?.copy(
                        status = cleanStatus.ifBlank { "success" },
                        otp = cleanOtp,
                        message = cleanMessage
                    ) ?: return@forEach
                    activeSlotOtpCallback?.invoke(slot.slotIndex, cleanOtp, cleanMessage, updatedNum)
                }
            }

            val curNum = _autoCreateState.value.currentNumber
            if (curNum != null && curNum.noPlusNumber.filter { c -> c.isDigit() } == cleanNoPlus) {
                val updated = curNum.copy(
                    status = cleanStatus.ifBlank { "success" },
                    otp = cleanOtp,
                    message = cleanMessage
                )
                recordToHistory(updated, sourcePanel = _autoCreateState.value.sourcePanel, otp = cleanOtp, message = cleanMessage)
                _autoCreateState.update {
                    it.copy(
                        currentNumber = updated,
                        otpCode = cleanOtp,
                        fullSmsMessage = cleanMessage,
                        isPollingOtp = false,
                        isCheckingFresh = false,
                        isAutoLoopActive = false,
                        statusText = "OTP Ready & Copied: $cleanOtp"
                    )
                }
                if (matchedSlots.isEmpty()) {
                    activeSlotOtpCallback?.invoke(0, cleanOtp, cleanMessage, updated)
                }
            } else if (matchedSlots.isEmpty() && savedRec != null) {
                val nowSec = System.currentTimeMillis() / 1000L
                val fallbackNum = ArzenNumberData(
                    id = savedRec.numberId,
                    number = savedRec.number,
                    fullNumber = savedRec.number,
                    nationalNumber = cleanNoPlus,
                    noPlusNumber = cleanNoPlus,
                    dial = savedRec.dialCode,
                    country = savedRec.country,
                    operator = "",
                    service = "Facebook",
                    status = cleanStatus.ifBlank { "success" },
                    otp = cleanOtp,
                    message = cleanMessage,
                    range = activeSelectedRange()?.range.orEmpty(),
                    createdAt = savedRec.timestampSec,
                    expiresAt = savedRec.expiresAtSec.takeIf { it > 0L } ?: (nowSec + 1200L)
                )
                recordToHistory(fallbackNum, sourcePanel = savedRec.sourcePanel, otp = cleanOtp, message = cleanMessage)
                activeSlotOtpCallback?.invoke(((savedRec.slotNumber) - 1).coerceIn(0, 4), cleanOtp, cleanMessage, fallbackNum)
            }
            checkBatchAutoStopCondition()
        } else if (cleanStatus.isNotBlank()) {
            localStore.markCreatedAccountExpired(cleanNoPlus, cleanStatus.replaceFirstChar { it.uppercase() })
            val firstMatched = matchedSlots.firstOrNull()
            appendConsoleLog(
                slotIndex = firstMatched?.slotIndex ?: 0,
                number = firstMatched?.number?.fullNumber ?: "+$cleanNoPlus",
                flagEmoji = firstMatched?.flagEmoji ?: "⚠️",
                title = "Number Status: $cleanStatus",
                detail = cleanMessage.ifBlank { "Number stopped or expired ($cleanStatus)" },
                level = ConsoleLogLevel.ERROR
            )
            _accountSlots.update { currentList ->
                currentList.map { slot ->
                    if (slot.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus) {
                        slot.copy(isPollingOtp = false, isCheckingFresh = false, statusText = "Number $cleanStatus", error = "Expired ($cleanStatus)")
                    } else slot
                }
            }
            checkBatchAutoStopCondition()
        }
    }

    fun consumePendingAutoCopyOtp(): Pair<String, String>? {
        val pending = localStore.peekPendingAutoCopyOtp() ?: return null
        localStore.markPendingAutoCopyOtpDone(pending.first)
        return pending
    }

    fun markAutoCopyOtpDone(otp: String) {
        localStore.markPendingAutoCopyOtpDone(otp)
    }

    fun updateCustomPassword(password: String) {
        localStore.saveCustomPassword(password)
    }

    fun setAutoVirtualNameEnabled(enabled: Boolean) {
        localStore.setAutoVirtualNameEnabled(enabled)
        if (enabled) {
            regenerateVirtualIdentity()
        }
    }

    fun setFreshNumberCheckEnabled(enabled: Boolean) {
        localStore.setFreshNumberCheckEnabled(enabled)
    }

    fun setAutoForgetEnabled(enabled: Boolean) {
        localStore.setAutoForgetEnabled(enabled)
        if (!enabled) {
            autoForgetAfterCreateJob?.cancel()
        }
    }

    fun setManualVirtualName(firstName: String, lastName: String) {
        val cleanFirst = firstName.trim().ifBlank { _virtualIdentity.value.firstName }
        val cleanLast = lastName.trim().ifBlank { _virtualIdentity.value.lastName }
        _virtualIdentity.value = _virtualIdentity.value.copy(
            firstName = cleanFirst,
            lastName = cleanLast
        )
    }

    fun regenerateVirtualIdentity(countryHint: String? = activeSelectedRange()?.country): VirtualIdentity {
        val next = VirtualNameGenerator.generate(countryHint)
        _virtualIdentity.value = next
        return next
    }

    fun selectFacebookRange(sourcePanel: Int, rangeItem: FacebookRangeItem) {
        val cleanPanel = sourcePanel.coerceIn(0, 2)
        _selectedPanel.value = cleanPanel
        when (cleanPanel) {
            1 -> _smsLyticRangesState.update { it.copy(selectedRange = rangeItem) }
            2 -> _cloud2009RangesState.update { it.copy(selectedRange = rangeItem) }
            else -> _rangesState.update { it.copy(selectedRange = rangeItem) }
        }
        val resolvedCountry = CountryFlagHelper.countryNameFor(rangeItem.country, rangeItem.dial.ifBlank { rangeItem.prefix })
        val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, rangeItem.dial.ifBlank { rangeItem.prefix })
        appendConsoleLog(
            slotIndex = 0,
            flagEmoji = resolvedFlag,
            title = "Range Selected: ${rangeItem.range}",
            detail = "$resolvedCountry • Press Start (${localStore.batchAccountCount.value}x) when ready",
            level = ConsoleLogLevel.INFO
        )
    }

    fun activeSelectedRange(): FacebookRangeItem? {
        return when (_selectedPanel.value) {
            1 -> _smsLyticRangesState.value.selectedRange
            2 -> _cloud2009RangesState.value.selectedRange
            else -> _rangesState.value.selectedRange
        }
    }

    private fun prepareIdentityForSession(countryHint: String?): VirtualIdentity {
        return if (localStore.autoVirtualNameEnabled.value) {
            regenerateVirtualIdentity(countryHint)
        } else {
            _virtualIdentity.value
        }
    }

    private fun recordToHistory(
        number: ArzenNumberData,
        sourcePanel: Int,
        otp: String = number.otp,
        message: String = number.message
    ) {
        val cleanOtp = otp.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        val cleanMsg = message.trim()
            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
            .orEmpty()
        val cleanCountry = CountryFlagHelper.countryNameFor(number.country, number.noPlusNumber.ifBlank { number.range })
        val dial = number.dial.takeIf { it.isNotBlank() }?.let {
            if (it.startsWith("+")) it else "+$it"
        } ?: CountryFlagHelper.dialCodeFor(cleanCountry, number.noPlusNumber.ifBlank { number.range })
        val flag = CountryFlagHelper.flagFor(cleanCountry, dial.ifBlank { number.noPlusNumber })
        localStore.recordNumberHistory(
            NumberHistoryEntry(
                id = "${sourcePanel}_${number.noPlusNumber}",
                number = number.fullNumber.ifBlank { "+${number.noPlusNumber}" },
                country = cleanCountry,
                dialCode = dial,
                flagEmoji = flag,
                otp = cleanOtp,
                message = cleanMsg,
                range = number.range,
                sourceLabel = "Source ${sourcePanel + 1}",
                timestampSec = (System.currentTimeMillis() / 1000L).coerceAtLeast(number.createdAt)
            )
        )
        _historyState.update { it.copy(entries = mergeHistoryEntries(it.entries, localStore.numberHistory.value)) }
    }

    fun refreshNumberOtpHistory() {
        viewModelScope.launch(vmExceptionHandler) {
            try {
                _historyState.update {
                    it.copy(isLoading = true, entries = mergeHistoryEntries(localStore.numberHistory.value, it.entries), error = null)
                }
                val arzenDeferred = async {
                    if (arzenApi.isApiKeyConfigured()) arzenApi.fetchNumberHistory(50) else Result.success(emptyList())
                }
            val smsLyticDeferred = async { smsLyticApi.fetchSuccessOtpHistory() }
            val cloud2009Deferred = async { cloud2009Api.fetchSuccessOtpHistory() }

            val remoteEntries = mutableListOf<NumberHistoryEntry>()

            arzenDeferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber.ifBlank { n.range })
                val dial = CountryFlagHelper.dialCodeFor(c, n.noPlusNumber.ifBlank { n.range })
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s1_${n.id}_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 1",
                        timestampSec = n.createdAt
                    )
                )
            }

            smsLyticDeferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber)
                val dial = n.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, n.noPlusNumber) }
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s2_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 2",
                        timestampSec = n.timestampSec
                    )
                )
            }

            cloud2009Deferred.await().getOrNull()?.forEach { n ->
                val c = CountryFlagHelper.countryNameFor(n.country, n.noPlusNumber)
                val dial = n.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, n.noPlusNumber) }
                remoteEntries.add(
                    NumberHistoryEntry(
                        id = "s3_${n.noPlusNumber}",
                        number = n.fullNumber,
                        country = c,
                        dialCode = dial,
                        flagEmoji = CountryFlagHelper.flagFor(c, dial.ifBlank { n.noPlusNumber }),
                        otp = n.otp,
                        message = n.message,
                        range = n.range,
                        sourceLabel = "Source 3",
                        timestampSec = n.timestampSec
                    )
                )
            }

                val merged = mergeHistoryEntries(localStore.numberHistory.value, remoteEntries)
                _historyState.update { it.copy(isLoading = false, entries = merged) }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _historyState.update { it.copy(isLoading = false, error = t.message ?: "Failed to refresh history") }
            }
        }
    }

    fun clearLocalNumberHistory() {
        localStore.clearNumberHistory()
        _historyState.update { it.copy(entries = emptyList()) }
        refreshNumberOtpHistory()
    }

    private fun mergeHistoryEntries(
        primary: List<NumberHistoryEntry>,
        secondary: List<NumberHistoryEntry>
    ): List<NumberHistoryEntry> {
        val byNumber = linkedMapOf<String, NumberHistoryEntry>()
        (primary + secondary).forEach { entry ->
            val key = entry.number.removePrefix("+").trim()
            if (key.isEmpty()) return@forEach
            val existing = byNumber[key]
            val mergedEntry = if (existing == null) {
                entry
            } else {
                existing.copy(
                    otp = existing.otp.ifBlank { entry.otp },
                    message = existing.message.ifBlank { entry.message },
                    country = existing.country.ifBlank { entry.country },
                    dialCode = existing.dialCode.ifBlank { entry.dialCode },
                    flagEmoji = if (existing.flagEmoji == "🌍" && entry.flagEmoji != "🌍") entry.flagEmoji else existing.flagEmoji,
                    range = existing.range.ifBlank { entry.range },
                    timestampSec = maxOf(existing.timestampSec, entry.timestampSec)
                )
            }
            val hint = mergedEntry.dialCode.ifBlank { mergedEntry.number.ifBlank { mergedEntry.range } }
            val cleanCountry = CountryFlagHelper.countryNameFor(mergedEntry.country, hint)
            val cleanDial = mergedEntry.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(cleanCountry, hint) }
            val cleanFlag = CountryFlagHelper.flagFor(cleanCountry, hint)
            byNumber[key] = mergedEntry.copy(
                country = cleanCountry,
                dialCode = cleanDial,
                flagEmoji = cleanFlag
            )
        }
        return byNumber.values.sortedByDescending { it.timestampSec }
    }

    fun loadFacebookRanges() {
        viewModelScope.launch(vmExceptionHandler) {
            if (!arzenApi.isApiKeyConfigured()) {
                _rangesState.update {
                    it.copy(
                        isLoading = false,
                        isApiKeyMissing = true,
                        error = "SL_VIRTUAL_NUMBER_API_KEY not set in Secrets panel"
                    )
                }
                return@launch
            }
            _rangesState.update { it.copy(isLoading = true, error = null, isApiKeyMissing = false) }
            val result = arzenApi.fetchFacebookRanges()
            result.onSuccess { list ->
                _rangesState.update {
                    it.copy(isLoading = false, ranges = list, error = null)
                }
            }.onFailure { err ->
                _rangesState.update {
                    it.copy(isLoading = false, error = err.message ?: "Failed to load ranges")
                }
            }
        }
    }

    fun loadSmsLyticRanges() {
        viewModelScope.launch(vmExceptionHandler) {
            _smsLyticRangesState.update { it.copy(isLoading = true, error = null) }
            val result = smsLyticApi.fetchActiveRanges()
            result.onSuccess { smsList ->
                val mapped = smsList.map { sl ->
                    FacebookRangeItem(
                        range = sl.range,
                        prefix = sl.range.replace("X", "", ignoreCase = true),
                        country = sl.country,
                        dial = sl.dialCode,
                        count = sl.hits,
                        lastAt = sl.lastAt,
                        bulk = false,
                        isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                        flagEmoji = sl.flagEmoji
                    )
                }.sortedWith(compareByDescending<FacebookRangeItem> { it.count }.thenByDescending { it.lastAt })
                _smsLyticRangesState.update {
                    it.copy(isLoading = false, ranges = mapped, error = null)
                }
            }.onFailure { err ->
                _smsLyticRangesState.update {
                    it.copy(isLoading = false, error = err.message ?: "Failed to load Source 2 ranges")
                }
            }
        }
    }

    fun loadCloud2009Ranges() {
        viewModelScope.launch(vmExceptionHandler) {
            _cloud2009RangesState.update { it.copy(isLoading = true, error = null) }
            cloud2009Api.fetchActiveRanges().onSuccess { list ->
                val mapped = list.map { sl ->
                    FacebookRangeItem(
                        range = sl.range,
                        prefix = sl.range.replace("X", "", ignoreCase = true),
                        country = sl.country,
                        dial = sl.dialCode,
                        count = sl.hits,
                        lastAt = sl.lastAt,
                        bulk = false,
                        isHot = sl.hits >= 2 || sl.tag.contains("Hot", ignoreCase = true),
                        flagEmoji = sl.flagEmoji
                    )
                }.sortedWith(compareByDescending<FacebookRangeItem> { it.count }.thenByDescending { it.lastAt })
                _cloud2009RangesState.update { it.copy(isLoading = false, ranges = mapped, error = null) }
            }.onFailure { err ->
                _cloud2009RangesState.update { it.copy(isLoading = false, error = err.message ?: "Failed to load Source 3 ranges") }
            }
        }
    }

    fun startConsolePolling() {
        if (consolePollingJob?.isActive == true) return
        consolePollingJob = viewModelScope.launch(vmExceptionHandler) {
            _consoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                if (!arzenApi.isApiKeyConfigured()) {
                    _consoleState.update {
                        it.copy(
                            isLoading = false,
                            isLivePolling = false,
                            error = "SL_VIRTUAL_NUMBER_API_KEY not set in Secrets panel"
                        )
                    }
                    break
                }
                _consoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                val res = arzenApi.fetchConsoleAndMonitor()
                res.onSuccess { (snapshot, monitorHits) ->
                    _consoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    if (monitorHits.isNotEmpty()) {
                        forwardConsoleHitsIfEnabled(monitorHits)
                    }
                }.onFailure { err ->
                    _consoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Console fetch failed")
                    }
                }
                delay(3500L)
            }
        }
    }

    fun stopConsolePolling() {
        consolePollingJob?.cancel()
        consolePollingJob = null
        _consoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshConsoleOnce() {
        viewModelScope.launch(vmExceptionHandler) {
            _consoleState.update { it.copy(isLoading = true, error = null) }
            arzenApi.fetchConsoleAndMonitor().onSuccess { (snapshot, monitorHits) ->
                _consoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                if (monitorHits.isNotEmpty()) {
                    forwardConsoleHitsIfEnabled(monitorHits)
                }
            }.onFailure { err ->
                _consoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Console refresh failed")
                }
            }
        }
    }

    fun startSmsLyticConsolePolling() {
        if (smsLyticConsolePollingJob?.isActive == true) return
        smsLyticConsolePollingJob = viewModelScope.launch(vmExceptionHandler) {
            _smsLyticConsoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                _smsLyticConsoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                smsLyticApi.fetchLiveConsole().onSuccess { snapshot ->
                    _smsLyticConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    forwardConsoleHitsIfEnabled(snapshot.hits)
                }.onFailure { err ->
                    _smsLyticConsoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Source 2 console failed")
                    }
                }
                delay(1500L)
            }
        }
    }

    fun stopSmsLyticConsolePolling() {
        smsLyticConsolePollingJob?.cancel()
        smsLyticConsolePollingJob = null
        _smsLyticConsoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshSmsLyticConsoleOnce() {
        viewModelScope.launch(vmExceptionHandler) {
            _smsLyticConsoleState.update { it.copy(isLoading = true, error = null) }
            smsLyticApi.fetchLiveConsole().onSuccess { snapshot ->
                _smsLyticConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                forwardConsoleHitsIfEnabled(snapshot.hits)
            }.onFailure { err ->
                _smsLyticConsoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Source 2 refresh failed")
                }
            }
        }
    }

    fun setTelegramForwardEnabled(enabled: Boolean) {
        localStore.setTelegramForwardEnabled(enabled)
        _telegramForwardState.update {
            it.copy(
                isEnabled = enabled,
                isTokenConfigured = telegramForwarder.isBotTokenConfigured(),
                lastError = if (!enabled) null else it.lastError
            )
        }
        if (enabled) {
            startCloud2009TelegramBackgroundBridge()
        } else {
            cloud2009TelegramBgJob?.cancel()
            cloud2009TelegramBgJob = null
            appContext?.let { OtpWatchService.stopTelegramBridge(it) }
            _telegramForwardState.update { it.copy(isLiveRunning = false) }
        }
    }

    private fun startCloud2009TelegramBackgroundBridge() {
        val tokenOk = telegramForwarder.isBotTokenConfigured()
        if (!localStore.telegramForwardEnabled.value) {
            _telegramForwardState.update { it.copy(isEnabled = false, isTokenConfigured = tokenOk, isLiveRunning = false) }
            return
        }
        if (!tokenOk) {
            _telegramForwardState.update {
                it.copy(
                    isEnabled = true,
                    isTokenConfigured = false,
                    isLiveRunning = false,
                    lastError = "Add TELEGRAM_BOT_TOKEN in Secrets panel"
                )
            }
            return
        }
        val startedService = appContext?.let { OtpWatchService.startTelegramBridge(it) } ?: false
        if (cloud2009TelegramBgJob?.isActive == true) return
        cloud2009TelegramBgJob = viewModelScope.launch(vmExceptionHandler) {
            _telegramForwardState.update { it.copy(isEnabled = true, isTokenConfigured = true, isLiveRunning = true, lastError = null) }
            if (startedService) {
                // Give foreground service a moment to spin up before checking whether fallback polling is needed
                delay(1000L)
            }
            while (isActive && localStore.telegramForwardEnabled.value) {
                if (OtpWatchService.isTelegramBridgeRunning.value) {
                    // OtpWatchService already polls Panel 2 & 3 and publishes snapshots + Telegram forwards
                    delay(2500L)
                    continue
                }
                appContext?.let { OtpWatchService.startTelegramBridge(it) }
                try {
                    coroutineScope {
                        val p1Deferred = if (arzenApi.isApiKeyConfigured() && consolePollingJob?.isActive != true) {
                            async { arzenApi.fetchConsoleAndMonitor() }
                        } else null
                        val p2Deferred = if (smsLyticConsolePollingJob?.isActive != true) {
                            async { smsLyticApi.fetchLiveConsole() }
                        } else null
                        val p3Deferred = if (cloud2009ConsolePollingJob?.isActive != true) {
                            async { cloud2009Api.fetchLiveConsole() }
                        } else null

                        val combinedHits = mutableListOf<LiveConsoleHit>()
                        p1Deferred?.await()?.onSuccess { (snapshot, monitorHits) ->
                            _consoleState.update {
                                it.copy(
                                    isLoading = false,
                                    hits = snapshot.hits,
                                    perMin = snapshot.perMin,
                                    totalHits = snapshot.total,
                                    error = null
                                )
                            }
                            combinedHits.addAll(monitorHits)
                        }
                        p2Deferred?.await()?.onSuccess { snapshot ->
                            _smsLyticConsoleState.update {
                                it.copy(
                                    isLoading = false,
                                    hits = snapshot.hits,
                                    perMin = snapshot.perMin,
                                    totalHits = snapshot.total,
                                    error = null
                                )
                            }
                            combinedHits.addAll(snapshot.hits)
                        }
                        p3Deferred?.await()?.onSuccess { snapshot ->
                            _cloud2009ConsoleState.update {
                                it.copy(
                                    isLoading = false,
                                    hits = snapshot.hits,
                                    perMin = snapshot.perMin,
                                    totalHits = snapshot.total,
                                    error = null
                                )
                            }
                            combinedHits.addAll(snapshot.hits)
                        }
                        if (combinedHits.isNotEmpty()) {
                            forwardConsoleHitsIfEnabled(combinedHits)
                        }
                    }
                } catch (_: Throwable) {
                    // Recover cleanly and continue live bridge on next tick
                }
                delay(2500L)
            }
            _telegramForwardState.update { it.copy(isLiveRunning = false) }
        }
    }

    private suspend fun forwardConsoleHitsIfEnabled(hits: List<LiveConsoleHit>) {
        if (!localStore.telegramForwardEnabled.value || hits.isEmpty()) return
        if (!telegramForwarder.isBotTokenConfigured()) {
            _telegramForwardState.update {
                it.copy(
                    isTokenConfigured = false,
                    isLiveRunning = false,
                    lastError = "Add TELEGRAM_BOT_TOKEN in Secrets panel"
                )
            }
            return
        }
        cloud2009ForwardMutex.withLock {
            val res = telegramForwarder.forwardNewConsoleHits(hits, localStore)
            res.onSuccess {
                _telegramForwardState.update { cur ->
                    cur.copy(
                        isTokenConfigured = true,
                        isLiveRunning = true,
                        lastError = null
                    )
                }
            }.onFailure { err ->
                _telegramForwardState.update { cur ->
                    cur.copy(
                        isTokenConfigured = telegramForwarder.isBotTokenConfigured(),
                        lastError = err.message ?: "Telegram forward failed"
                    )
                }
            }
        }
    }

    fun startCloud2009ConsolePolling() {
        if (cloud2009ConsolePollingJob?.isActive == true) return
        cloud2009ConsolePollingJob = viewModelScope.launch(vmExceptionHandler) {
            _cloud2009ConsoleState.update { it.copy(isLivePolling = true, error = null) }
            while (isActive) {
                _cloud2009ConsoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                cloud2009Api.fetchLiveConsole().onSuccess { snapshot ->
                    _cloud2009ConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = snapshot.hits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    forwardConsoleHitsIfEnabled(snapshot.hits)
                }.onFailure { err ->
                    _cloud2009ConsoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Source 3 console failed")
                    }
                }
                delay(1500L)
            }
        }
    }

    fun stopCloud2009ConsolePolling() {
        cloud2009ConsolePollingJob?.cancel()
        cloud2009ConsolePollingJob = null
        _cloud2009ConsoleState.update { it.copy(isLivePolling = false) }
    }

    fun refreshCloud2009ConsoleOnce() {
        viewModelScope.launch(vmExceptionHandler) {
            _cloud2009ConsoleState.update { it.copy(isLoading = true, error = null) }
            cloud2009Api.fetchLiveConsole().onSuccess { snapshot ->
                _cloud2009ConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = snapshot.hits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                forwardConsoleHitsIfEnabled(snapshot.hits)
            }.onFailure { err ->
                _cloud2009ConsoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Source 3 refresh failed")
                }
            }
        }
    }

    fun setSlotOtpCallback(callback: ((slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit)?) {
        activeSlotOtpCallback = callback
    }

    fun turnOffAutoCreateManualMode() {
        _autoCreateState.update { current ->
            if (!current.isActive) {
                current.copy(isAutoLoopActive = false, statusText = "Auto Create OFF")
            } else {
                val numText = current.currentNumber?.fullNumber.orEmpty()
                current.copy(
                    isAutoLoopActive = false,
                    statusText = if (numText.isNotBlank()) {
                        "Auto Create OFF • Work manually with $numText"
                    } else {
                        "Auto Create OFF • Manual mode"
                    }
                )
            }
        }
    }

    fun toggleAutoCreate(
        onTurnedOffManual: () -> Unit,
        onResumeExisting: () -> Unit,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val current = _autoCreateState.value
        if (current.isAutoLoopActive) {
            turnOffAutoCreateManualMode()
            onTurnedOffManual()
            return
        }

        val pendingNum = current.currentNumber
        if (current.isActive && pendingNum != null && pendingNum.status == "pending" && current.otpCode.isBlank()) {
            _autoCreateState.update {
                it.copy(
                    isAutoLoopActive = true,
                    isCheckingFresh = false,
                    statusText = "Auto Create ON • Filling Name, DOB, Number, Pass..."
                )
            }
            onResumeExisting()
            return
        }

        startOneTapAutoCreate(
            runAutomation = true,
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived,
            onFallbackError = onFallbackError
        )
    }

    fun startAutoCreate(
        onResumeExisting: () -> Unit,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val chosenRange = activeSelectedRange()
        if (chosenRange == null) {
            _autoCreateState.update {
                it.copy(
                    isActive = false,
                    isAutoLoopActive = false,
                    isAllocating = false,
                    statusText = "Select Country Range First",
                    error = null
                )
            }
            appendConsoleLog(
                slotIndex = 0,
                flagEmoji = "🌐",
                title = "Range Not Selected",
                detail = "Please select a Country Range first before starting",
                level = ConsoleLogLevel.WARNING
            )
            onFallbackError("Please select a Country Range first!")
            return
        }

        val current = _autoCreateState.value
        val pendingNum = current.currentNumber
        val canResumePaused = current.isActive &&
            !current.isAutoLoopActive &&
            pendingNum != null &&
            pendingNum.status == "pending" &&
            current.otpCode.isBlank() &&
            _accountSlots.value.any { it.number != null && !it.otpScreenReached && it.error == null }
        if (canResumePaused) {
            _autoCreateState.update {
                it.copy(
                    isAutoLoopActive = true,
                    isCheckingFresh = false,
                    statusText = "Auto Create ON • Filling Name, DOB, Number, Pass..."
                )
            }
            appendConsoleLog(
                slotIndex = 0,
                number = pendingNum!!.fullNumber,
                title = "Resumed Account Creation",
                detail = "Continuing registration on ${pendingNum.fullNumber}",
                level = ConsoleLogLevel.INFO
            )
            onResumeExisting()
            return
        }

        startOneTapAutoCreate(
            runAutomation = true,
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived,
            onFallbackError = onFallbackError
        )
    }

    fun onNumberFreshVerified(slotIndex: Int = 0) {
        val shouldRunAuto = checkLoopActive || _autoCreateState.value.isAutoLoopActive
        val matched = _accountSlots.value.firstOrNull { it.slotIndex == slotIndex }
        appendConsoleLog(
            slotIndex = slotIndex,
            number = matched?.number?.fullNumber.orEmpty(),
            flagEmoji = matched?.flagEmoji ?: "✅",
            title = "Fresh Number Verified",
            detail = "${matched?.number?.fullNumber.orEmpty()} has no Facebook account • Creating...",
            level = ConsoleLogLevel.SUCCESS
        )
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(
                        isCheckingFresh = false,
                        isFreshVerified = true,
                        statusText = if (shouldRunAuto) "✅ Fresh! Auto-creating..." else "✅ Fresh number ready"
                    )
                } else s
            }
        }
        if (slotIndex == 0) {
            _autoCreateState.update { current ->
                if (!current.isActive) current
                else current.copy(
                    isCheckingFresh = false,
                    isFreshVerified = true,
                    isAutoLoopActive = shouldRunAuto,
                    statusText = if (shouldRunAuto) {
                        "✅ Fresh number! Auto-creating via limited.facebook.com..."
                    } else {
                        "✅ Fresh number verified! Ready for signup"
                    }
                )
            }
        }
    }

    fun onFreshCheckTimedOut(slotIndex: Int = 0) {
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex && s.isCheckingFresh) {
                    s.copy(isCheckingFresh = false, statusText = "Opening limited.facebook.com/reg/...")
                } else s
            }
        }
        if (slotIndex == 0) {
            _autoCreateState.update { current ->
                if (!current.isActive || !current.isCheckingFresh) current
                else current.copy(
                    isCheckingFresh = false,
                    statusText = if (current.isAutoLoopActive || checkLoopActive) {
                        "Opening limited.facebook.com/reg/ (duplicate guard active)..."
                    } else {
                        "Manual mode • ${current.currentNumber?.fullNumber.orEmpty()}"
                    }
                )
            }
        }
    }

    fun beginManualFreshCheck(slotIndex: Int = 0) {
        checkLoopActive = true
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex && s.number != null) {
                    s.copy(
                        isCheckingFresh = true,
                        isFreshVerified = false,
                        statusText = "Checking if ${s.number.fullNumber} already has FB..."
                    )
                } else s
            }
        }
        if (slotIndex == 0) {
            _autoCreateState.update { current ->
                if (!current.isActive || current.currentNumber == null) current
                else current.copy(
                    isCheckingFresh = true,
                    isFreshVerified = false,
                    isAutoLoopActive = true,
                    statusText = "Checking if ${current.currentNumber.fullNumber} already has FB..."
                )
            }
        }
    }

    fun updateSlotPhase(slotIndex: Int, phase: String) {
        val cleanPhase = phase.trim()
        if (cleanPhase.isBlank()) return
        val matched = _accountSlots.value.firstOrNull { it.slotIndex == slotIndex }
        matched?.number?.noPlusNumber?.let { noPlus ->
            if (matched.otpCode.isBlank()) {
                localStore.updateCreatedAccountStatus(noPlus, cleanPhase)
            }
        }
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex && !s.isAllocating && !s.isSwapping && s.otpCode.isBlank() && s.error == null) {
                    s.copy(statusText = "Background • $cleanPhase")
                } else s
            }
        }
        if (slotIndex == 0) {
            _autoCreateState.update { current ->
                if (!current.isActive || current.otpCode.isNotBlank() || !current.error.isNullOrBlank()) current
                else current.copy(statusText = "Background • $cleanPhase")
            }
        }
    }

    fun onRegistrationSubmitted(slotIndex: Int = 0) {
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(registrationSubmitted = true, statusText = "Submitting registration...")
                } else s
            }
        }
    }

    fun onOtpScreenReached(slotIndex: Int = 0) {
        val slotObj = _accountSlots.value.firstOrNull { it.slotIndex == slotIndex }
        val slotNum = slotObj?.number
        if (slotObj != null && slotNum != null) {
            saveCompletedSlotToIdVault(
                slot = slotObj,
                otpOverride = slotObj.otpCode,
                statusOverride = "Created • Waiting OTP"
            )
        }
        appendConsoleLog(
            slotIndex = slotIndex,
            number = slotNum?.fullNumber.orEmpty(),
            flagEmoji = slotObj?.flagEmoji ?: "📲",
            title = "Account Created • Saved to ID",
            detail = "OTP confirmation reached for ${slotNum?.fullNumber ?: "Slot #${slotIndex + 1}"}",
            level = ConsoleLogLevel.SUCCESS
        )
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(
                        isCheckingFresh = false,
                        otpScreenReached = true,
                        statusText = if (s.otpCode.isNotBlank()) "OTP Ready: ${s.otpCode}" else "Created • Waiting SMS OTP"
                    )
                } else s
            }
        }
        if (slotIndex == 0 || slotObj?.number?.noPlusNumber == _autoCreateState.value.currentNumber?.noPlusNumber) {
            _autoCreateState.update { current ->
                if (!current.isActive) current
                else current.copy(
                    isCheckingFresh = false,
                    statusText = if (current.otpCode.isNotBlank()) "OTP Ready: ${current.otpCode}" else "Account Created • Waiting SMS OTP"
                )
            }
        }
        checkBatchAutoStopCondition()
    }

    private fun checkBatchAutoStopCondition() {
        if (!_autoCreateState.value.isActive) return
        val slots = _accountSlots.value
        if (slots.isEmpty()) return

        val createdDoneCount = slots.count {
            it.number != null && !it.isAllocating && !it.isSwapping && !it.isCheckingFresh &&
                (it.otpScreenReached || it.otpCode.isNotBlank())
        }
        val allFinished = slots.all {
            !it.isAllocating && !it.isSwapping && !it.isCheckingFresh &&
                (it.otpScreenReached || it.otpCode.isNotBlank() || it.error != null)
        }

        if (createdDoneCount >= 5 || (batchAllocationComplete && allFinished)) {
            completeAndAutoStopCreation(createdDoneCount)
        }
    }

    private fun completeAndAutoStopCreation(createdCount: Int) {
        otpPollingJob?.cancel()
        otpPollingJob = null
        checkLoopActive = false
        lastSwappedNoPlusNumber = ""
        appContext?.let { OtpWatchService.finishCreationKeepWatchers(it) }

        val createdBatchNoPlus = _accountSlots.value
            .filter {
                it.number != null && !it.isAllocating && !it.isSwapping && !it.isCheckingFresh &&
                    (it.otpScreenReached || it.otpCode.isNotBlank())
            }
            .mapNotNull { it.number?.noPlusNumber?.filter { ch -> ch.isDigit() }?.takeIf { d -> d.isNotBlank() } }
            .toSet()

        val firstSlotError = _accountSlots.value.firstNotNullOfOrNull { it.error?.takeIf { e -> e.isNotBlank() } }
        val shouldAutoForget = createdCount > 0 && localStore.autoForgetEnabled.value
        val summary = if (createdCount > 0) {
            if (shouldAutoForget) {
                "$createdCount Account(s) Created • Auto Forget Starting..."
            } else {
                "$createdCount Account(s) Created • Stopped (Waiting OTPs)"
            }
        } else {
            firstSlotError ?: "Stopped • No account created"
        }
        appendConsoleLog(
            slotIndex = 0,
            flagEmoji = if (createdCount > 0) "✅" else "⚠️",
            title = if (createdCount > 0) summary else "Creation Stopped • No Account",
            detail = if (shouldAutoForget) {
                "Auto Forget (SMS only) launching automatically for created accounts"
            } else if (createdCount > 0) {
                "OTP monitoring stays active for created accounts even after Stop or app exit"
            } else {
                firstSlotError ?: "Check range or connection and try again"
            },
            level = if (createdCount > 0) ConsoleLogLevel.SUCCESS else ConsoleLogLevel.ERROR
        )

        _accountSlots.value = emptyList()
        _autoCreateState.update {
            it.copy(
                isActive = false,
                isAutoLoopActive = false,
                isAllocating = false,
                isSwapping = false,
                isCheckingFresh = false,
                isPollingOtp = false,
                statusText = summary,
                error = if (createdCount == 0) firstSlotError else null
            )
        }
        onAutoStoppedAfterCreation?.invoke(createdCount, summary)

        if (shouldAutoForget && !_forgetState.value.isActive) {
            autoForgetAfterCreateJob?.cancel()
            autoForgetAfterCreateJob = viewModelScope.launch(vmExceptionHandler) {
                delay(1200L)
                val nowSec = System.currentTimeMillis() / 1000L
                val activeList = localStore.createdAccounts.value.filter { rec ->
                    !rec.isExpired && (rec.expiresAtSec <= 0L || nowSec < rec.expiresAtSec)
                }
                val batchTargets = if (createdBatchNoPlus.isNotEmpty()) {
                    activeList.filter { it.noPlusNumber.filter { ch -> ch.isDigit() } in createdBatchNoPlus }
                } else {
                    emptyList()
                }
                val queueToRun = batchTargets.ifEmpty { activeList }
                if (queueToRun.isNotEmpty() && !_autoCreateState.value.isActive && !_forgetState.value.isActive) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        startForgetQueue(customQueue = queueToRun)
                        onAutoForgetLaunched?.invoke()
                    }
                }
            }
        }
    }

    fun startOneTapAutoCreate(
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val chosen = activeSelectedRange()
        if (chosen == null) {
            _autoCreateState.update {
                it.copy(
                    isActive = false,
                    isAutoLoopActive = false,
                    isAllocating = false,
                    statusText = "Select Country Range First",
                    error = null
                )
            }
            appendConsoleLog(
                slotIndex = 0,
                flagEmoji = "🌐",
                title = "Range Not Selected",
                detail = "Please select a Country Range first before starting",
                level = ConsoleLogLevel.WARNING
            )
            onFallbackError("Please select a Country Range first!")
            return
        }

        when (_selectedPanel.value) {
            1 -> startSmsLyticAutoCreateWithRange(chosen, runAutomation, onSlotSessionReady, onSlotOtpReceived)
            2 -> startCloud2009AutoCreateWithRange(chosen, runAutomation, onSlotSessionReady, onSlotOtpReceived)
            else -> {
                if (!arzenApi.isApiKeyConfigured()) {
                    onFallbackError("SL_VIRTUAL_NUMBER_API_KEY missing in Secrets panel")
                    return
                }
                startAutoCreateWithRange(chosen, runAutomation, onSlotSessionReady, onSlotOtpReceived)
            }
        }
    }

    fun startAutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        _rangesState.update { it.copy(selectedRange = rangeItem) }
        startMultiAccountBatch(
            rangeItem = rangeItem,
            sourcePanel = 0,
            runAutomation = runAutomation,
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived
        )
    }

    fun startSmsLyticAutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        _smsLyticRangesState.update { it.copy(selectedRange = rangeItem) }
        startMultiAccountBatch(
            rangeItem = rangeItem,
            sourcePanel = 1,
            runAutomation = runAutomation,
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived
        )
    }

    fun startCloud2009AutoCreateWithRange(
        rangeItem: FacebookRangeItem,
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        _cloud2009RangesState.update { it.copy(selectedRange = rangeItem) }
        startMultiAccountBatch(
            rangeItem = rangeItem,
            sourcePanel = 2,
            runAutomation = runAutomation,
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived
        )
    }

    fun startAutoCreateFromRangeString(
        rangeCode: String,
        country: String,
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val cleanRange = rangeCode.trim()
        val resolvedCountry = CountryFlagHelper.countryNameFor(country, cleanRange)
        val cleanPrefix = cleanRange
            .substringBefore('X')
            .substringBefore('x')
            .substringBefore('*')
            .filter { it.isDigit() }
        val item = _rangesState.value.ranges.firstOrNull { it.range == cleanRange }
            ?: FacebookRangeItem(
                range = cleanRange,
                prefix = cleanPrefix,
                country = resolvedCountry,
                dial = CountryFlagHelper.dialCodeFor(resolvedCountry, cleanRange),
                count = 1,
                lastAt = System.currentTimeMillis() / 1000L,
                bulk = false,
                isHot = true,
                flagEmoji = CountryFlagHelper.flagFor(resolvedCountry, cleanRange),
                countryCode = CountryFlagHelper.isoCodeFor(resolvedCountry, cleanRange)
            )
        startAutoCreateWithRange(item, runAutomation, onSlotSessionReady, onSlotOtpReceived)
    }

    private fun startMultiAccountBatch(
        rangeItem: FacebookRangeItem,
        sourcePanel: Int,
        runAutomation: Boolean,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob?.cancel()
        autoForgetAfterCreateJob?.cancel()
        batchAllocationComplete = false
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        lastAutoSwapMs = 0L
        lastSwappedNoPlusNumber = ""
        checkLoopActive = false
        _selectedPanel.value = sourcePanel
        activeSlotOtpCallback = onSlotOtpReceived

        val batchCount = localStore.batchAccountCount.value.coerceIn(1, 5)
        val identities = if (batchCount == 1) {
            listOf(prepareIdentityForSession(rangeItem.country))
        } else {
            VirtualNameGenerator.generateUniqueBatch(batchCount, rangeItem.country)
        }
        val password = localStore.customPassword.value

        val resolvedCountry = CountryFlagHelper.countryNameFor(rangeItem.country, rangeItem.dial.ifBlank { rangeItem.prefix })
        val resolvedDial = rangeItem.dial.ifBlank { CountryFlagHelper.dialCodeFor(resolvedCountry, rangeItem.prefix) }
        val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { rangeItem.prefix })

        val initialSlots = identities.mapIndexed { idx, idn ->
            AccountSlotState(
                slotIndex = idx,
                sourcePanel = sourcePanel,
                selectedRange = rangeItem,
                number = null,
                identity = idn,
                password = password,
                countryName = resolvedCountry,
                dialCode = resolvedDial,
                flagEmoji = resolvedFlag,
                statusText = "Getting number #${idx + 1}/$batchCount...",
                isAllocating = true,
                isPollingOtp = false
            )
        }
        _accountSlots.value = initialSlots
        _virtualIdentity.value = identities.first()

        _autoCreateState.value = AutoCreateSessionState(
            isActive = true,
            isAutoLoopActive = runAutomation,
            sourcePanel = sourcePanel,
            selectedRange = rangeItem,
            virtualIdentity = identities.first(),
            passwordUsed = password,
            statusText = if (batchCount > 1) {
                "Allocating $batchCount accounts • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            } else if (runAutomation) {
                "Auto creating ${identities.first().fullName} • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            } else {
                "Manual mode: Getting number • ${rangeItem.flagEmoji} ${rangeItem.range}..."
            },
            isAllocating = true,
            attemptNumber = 1
        )

        appContext?.let { OtpWatchService.startKeepAlive(it, "${batchCount}x • ${rangeItem.range}") }
        appendConsoleLog(
            slotIndex = 0,
            flagEmoji = resolvedFlag,
            title = "Start ${batchCount}x Account Create",
            detail = "Range: ${rangeItem.range} ($resolvedCountry)",
            level = ConsoleLogLevel.INFO
        )

        otpPollingJob = viewModelScope.launch(vmExceptionHandler) {
            try {
                val usedBatchNumbers = mutableSetOf<String>()
                // Start directly on https://limited.facebook.com/reg/ immediately without mbasic identify stall;
                // duplicate guard still auto-swaps any already-used number.
                val shouldCheckFresh = false

                for (slotIdx in 0 until batchCount) {
                if (!isActive) break
                val slotIdentity = identities[slotIdx]
                val allocResult = allocateDistinctNumberForSlot(
                    rangeItem = rangeItem,
                    sourcePanel = sourcePanel,
                    excludedNumbers = usedBatchNumbers,
                    onAttemptStatus = { status ->
                        _accountSlots.update { list ->
                            list.map { s -> if (s.slotIndex == slotIdx) s.copy(statusText = status) else s }
                        }
                    }
                )

                val allocated = allocResult.getOrNull()
                if (allocated == null) {
                    val errMsg = allocResult.exceptionOrNull()?.message ?: "Number allocation failed"
                    appendConsoleLog(
                        slotIndex = slotIdx,
                        flagEmoji = resolvedFlag,
                        title = "Account Failed • No Number",
                        detail = errMsg,
                        level = ConsoleLogLevel.ERROR
                    )
                    _accountSlots.update { list ->
                        list.map { s ->
                            if (s.slotIndex == slotIdx) {
                                s.copy(isAllocating = false, isPollingOtp = false, statusText = "Failed", error = errMsg)
                            } else s
                        }
                    }
                    if (slotIdx == 0) {
                        _autoCreateState.update {
                            it.copy(
                                isAllocating = false,
                                isAutoLoopActive = false,
                                statusText = "Failed to get number",
                                error = errMsg
                            )
                        }
                    }
                    continue
                }

                usedBatchNumbers.add(allocated.noPlusNumber)
                recordToHistory(allocated, sourcePanel = sourcePanel)

                val slotCountry = CountryFlagHelper.countryNameFor(allocated.country.ifBlank { rangeItem.country }, allocated.noPlusNumber.ifBlank { rangeItem.range })
                val slotDial = allocated.dial.takeIf { it.isNotBlank() }?.let { if (it.startsWith("+")) it else "+$it" }
                    ?: CountryFlagHelper.dialCodeFor(slotCountry, allocated.noPlusNumber.ifBlank { rangeItem.range })
                val slotFlag = CountryFlagHelper.flagFor(slotCountry, slotDial.ifBlank { allocated.noPlusNumber })
                val dobText = "%02d/%02d/%04d".format(slotIdentity.birthDay, slotIdentity.birthMonth, slotIdentity.birthYear)

                appendConsoleLog(
                    slotIndex = slotIdx,
                    number = allocated.fullNumber,
                    flagEmoji = slotFlag,
                    title = "Creating Account #${slotIdx + 1} on ${allocated.fullNumber}",
                    detail = "${slotIdentity.fullName} ($slotCountry) • ${if (shouldCheckFresh) "Checking fresh..." else "Filling limited.facebook.com"}",
                    level = ConsoleLogLevel.INFO
                )

                val effectiveAuto = runAutomation && (batchCount > 1 || _autoCreateState.value.isAutoLoopActive)
                _accountSlots.update { list ->
                    list.map { s ->
                        if (s.slotIndex == slotIdx) {
                            s.copy(
                                number = allocated,
                                countryName = slotCountry,
                                dialCode = slotDial,
                                flagEmoji = slotFlag,
                                otpCode = allocated.otp,
                                fullSmsMessage = allocated.message,
                                isAllocating = false,
                                isSwapping = false,
                                isPollingOtp = true,
                                isCheckingFresh = shouldCheckFresh,
                                isFreshVerified = false,
                                statusText = when {
                                    shouldCheckFresh -> "Checking fresh..."
                                    effectiveAuto -> "Auto creating..."
                                    else -> "Ready • Manual"
                                },
                                error = null
                            )
                        } else s
                    }
                }

                _autoCreateState.update {
                    it.copy(
                        isAllocating = false,
                        isSwapping = false,
                        isAutoLoopActive = effectiveAuto,
                        isCheckingFresh = shouldCheckFresh,
                        isFreshVerified = false,
                        currentNumber = allocated,
                        virtualIdentity = slotIdentity,
                        passwordUsed = password,
                        otpCode = allocated.otp,
                        fullSmsMessage = allocated.message,
                        attemptNumber = 1,
                        statusText = when {
                            batchCount > 1 -> "Creating #${slotIdx + 1}/$batchCount • ${slotIdentity.fullName}"
                            shouldCheckFresh -> "Checking if ${allocated.fullNumber} is fresh..."
                            effectiveAuto -> "Auto-filling ${slotIdentity.fullName}..."
                            else -> "Manual mode • ${allocated.fullNumber}"
                        },
                        isPollingOtp = true,
                        error = null
                    )
                }

                onSlotSessionReady(slotIdx, allocated, slotIdentity, password, effectiveAuto, shouldCheckFresh)
                startSlotOtpWatcher(
                    slotIndex = slotIdx,
                    allocated = allocated,
                    sourcePanel = sourcePanel,
                    keepExisting = true,
                    onSlotOtpReceived = onSlotOtpReceived
                )

                if (slotIdx < batchCount - 1) {
                    val waitStart = System.currentTimeMillis()
                    val maxWaitPerAccountMs = 95000L
                    while (isActive && (System.currentTimeMillis() - waitStart) < maxWaitPerAccountMs) {
                        val slotState = _accountSlots.value.firstOrNull { it.slotIndex == slotIdx }
                        val isComplete = slotState != null && (
                            slotState.otpScreenReached ||
                                slotState.otpCode.isNotBlank() ||
                                slotState.error != null
                            )
                        if (isComplete) break
                        delay(80L)
                    }
                }
                }
                batchAllocationComplete = true
                checkBatchAutoStopCondition()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val msg = t.message ?: "Account creation batch error"
                appendConsoleLog(
                    slotIndex = 0,
                    flagEmoji = "⚠️",
                    title = "Creation Error Recovered",
                    detail = msg,
                    level = ConsoleLogLevel.ERROR
                )
                _accountSlots.update { list ->
                    list.map { s ->
                        if (s.isAllocating) s.copy(isAllocating = false, statusText = "Failed", error = msg) else s
                    }
                }
                _autoCreateState.update {
                    it.copy(isAllocating = false, isAutoLoopActive = false, statusText = "Error", error = msg)
                }
            }
        }
    }

    private suspend fun allocateDistinctNumberForSlot(
        rangeItem: FacebookRangeItem,
        sourcePanel: Int,
        excludedNumbers: Set<String>,
        onAttemptStatus: (String) -> Unit
    ): Result<ArzenNumberData> {
        val freshCheckEnabled = localStore.freshNumberCheckEnabled.value
        var lastError: Throwable? = null

        val effectiveRangeItem = if (sourcePanel == 0 && (rangeItem.tag.isBlank() || rangeItem.countryCode.isBlank())) {
            val targetPrefix = rangeItem.prefix.ifBlank {
                rangeItem.range.substringBefore('X').substringBefore('x').substringBefore('*')
            }.filter { it.isDigit() }
            val targetIso = CountryFlagHelper.isoCodeFor(rangeItem.country, rangeItem.dial.ifBlank { targetPrefix })
            val match = _rangesState.value.ranges.firstOrNull { cand ->
                (cand.range.equals(rangeItem.range, ignoreCase = true) && cand.tag.isNotBlank()) ||
                    (targetPrefix.isNotBlank() && cand.prefix == targetPrefix && cand.tag.isNotBlank()) ||
                    (targetIso.isNotBlank() && cand.countryCode.equals(targetIso, ignoreCase = true) && cand.tag.isNotBlank())
            }
            if (match != null) {
                rangeItem.copy(
                    countryCode = rangeItem.countryCode.ifBlank { match.countryCode },
                    tag = rangeItem.tag.ifBlank { match.tag }
                )
            } else {
                rangeItem
            }
        } else {
            rangeItem
        }

        for (retryIdx in 0 until 6) {
            when (sourcePanel) {
                1 -> {
                    val res = smsLyticApi.requestNumber(effectiveRangeItem.range)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        delay(250L)
                        continue
                    }
                    val slNum = res.getOrNull() ?: continue
                    val cleanNoPlus = slNum.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 5) {
                        onAttemptStatus("Retrying distinct number...")
                        delay(200L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 4) {
                        onAttemptStatus("Skipping used ${slNum.fullNumber}...")
                        delay(200L)
                        continue
                    }
                    return Result.success(
                        ArzenNumberData(
                            id = slNum.id,
                            number = slNum.number,
                            fullNumber = slNum.fullNumber,
                            nationalNumber = cleanNoPlus,
                            noPlusNumber = cleanNoPlus,
                            dial = slNum.dialCode,
                            country = slNum.country,
                            operator = slNum.operator,
                            service = "Facebook",
                            status = slNum.status,
                            otp = slNum.otp,
                            message = slNum.message,
                            range = slNum.range,
                            createdAt = System.currentTimeMillis() / 1000L,
                            expiresAt = (System.currentTimeMillis() / 1000L) + 1200L
                        )
                    )
                }
                2 -> {
                    val res = cloud2009Api.requestNumber(effectiveRangeItem.range)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        delay(250L)
                        continue
                    }
                    val slNum = res.getOrNull() ?: continue
                    val cleanNoPlus = slNum.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 5) {
                        onAttemptStatus("Retrying distinct number...")
                        delay(200L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 4) {
                        onAttemptStatus("Skipping used ${slNum.fullNumber}...")
                        delay(200L)
                        continue
                    }
                    return Result.success(
                        ArzenNumberData(
                            id = slNum.id,
                            number = slNum.number,
                            fullNumber = slNum.fullNumber,
                            nationalNumber = cleanNoPlus,
                            noPlusNumber = cleanNoPlus,
                            dial = slNum.dialCode,
                            country = slNum.country,
                            operator = slNum.operator,
                            service = "Facebook",
                            status = slNum.status,
                            otp = slNum.otp,
                            message = slNum.message,
                            range = slNum.range,
                            createdAt = System.currentTimeMillis() / 1000L,
                            expiresAt = (System.currentTimeMillis() / 1000L) + 1200L
                        )
                    )
                }
                else -> {
                    val res = arzenApi.requestFacebookNumber(effectiveRangeItem)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        val apiCode = (lastError as? ArzenApiException)?.code.orEmpty()
                        if (apiCode in listOf("wrong_range", "no_stock", "missing_api_key")) {
                            break
                        }
                        delay(250L)
                        continue
                    }
                    val cand = res.getOrNull() ?: continue
                    val cleanNoPlus = cand.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 5) {
                        onAttemptStatus("Retrying distinct number...")
                        arzenApi.cancelNumber(cand.rentalId, cand.id)
                        delay(200L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 4) {
                        onAttemptStatus("Skipping used ${cand.fullNumber}...")
                        arzenApi.cancelNumber(cand.rentalId, cand.id)
                        delay(200L)
                        continue
                    }
                    return Result.success(cand)
                }
            }
        }
        return Result.failure(lastError ?: IllegalStateException("Could not allocate number from range"))
    }

    private fun startSlotOtpWatcher(
        slotIndex: Int,
        allocated: ArzenNumberData,
        sourcePanel: Int,
        keepExisting: Boolean,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val expMs = if (allocated.expiresAt > 0L) allocated.expiresAt * 1000L else (System.currentTimeMillis() + 1_200_000L)
        val ctx = appContext
        val serviceStarted = if (ctx != null) {
            OtpWatchService.startWatching(
                context = ctx,
                numberId = allocated.id,
                rentalId = allocated.rentalId,
                fullNumber = allocated.fullNumber,
                noPlusNumber = allocated.noPlusNumber,
                sourcePanel = sourcePanel,
                range = allocated.range,
                country = allocated.country,
                dial = allocated.dial,
                keepExisting = keepExisting,
                expiresAtMs = expMs
            )
        } else {
            false
        }
        if (!serviceStarted) {
            slotOtpJobs[slotIndex]?.cancel()
            slotOtpJobs[slotIndex] = viewModelScope.launch(vmExceptionHandler) {
                pollSlotOtpFallback(slotIndex, allocated, sourcePanel, onSlotOtpReceived)
            }
        }
    }

    fun swapToFreshNumber(
        reason: String,
        isAutoDetectedDuplicate: Boolean,
        slotIndex: Int = 0,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val currentSlot = _accountSlots.value.firstOrNull { it.slotIndex == slotIndex }
        val currentState = _autoCreateState.value
        val rangeItem = currentSlot?.selectedRange ?: currentState.selectedRange ?: return
        if (currentSlot != null && (currentSlot.isAllocating || currentSlot.isSwapping)) return
        if (currentSlot == null && (!currentState.isActive || currentState.isAllocating || currentState.isSwapping)) return

        val previousNumber = currentSlot?.number ?: currentState.currentNumber
        if (previousNumber != null) {
            localStore.removeCreatedAccountByNumber(previousNumber.noPlusNumber)
            if (isAutoDetectedDuplicate) {
                localStore.markNumberKnownUsed(previousNumber.noPlusNumber)
            }
            appendConsoleLog(
                slotIndex = slotIndex,
                number = previousNumber.fullNumber,
                flagEmoji = currentSlot?.flagEmoji ?: "⚠️",
                title = if (isAutoDetectedDuplicate) {
                    "Cannot Create on ${previousNumber.fullNumber}"
                } else {
                    "Swapped ${previousNumber.fullNumber}"
                },
                detail = "$reason → Replacing with fresh number...",
                level = if (isAutoDetectedDuplicate) ConsoleLogLevel.ERROR else ConsoleLogLevel.WARNING
            )
        }

        val now = System.currentTimeMillis()
        if (isAutoDetectedDuplicate) {
            if (previousNumber != null &&
                previousNumber.noPlusNumber.isNotBlank() &&
                previousNumber.noPlusNumber == lastSwappedNoPlusNumber &&
                now - lastAutoSwapMs < 5000L
            ) {
                return
            }
            val attemptNum = currentSlot?.attemptNumber ?: currentState.attemptNumber
            if (attemptNum >= 15) {
                checkLoopActive = false
                appendConsoleLog(
                    slotIndex = slotIndex,
                    number = previousNumber?.fullNumber.orEmpty(),
                    flagEmoji = "❌",
                    title = "Stopped After 15 Used Numbers",
                    detail = "All checked numbers already had FB accounts — change range",
                    level = ConsoleLogLevel.ERROR
                )
                _accountSlots.update { list ->
                    list.map { s ->
                        if (s.slotIndex == slotIndex) {
                            s.copy(isCheckingFresh = false, statusText = "Tried 15 numbers", error = "All checked numbers used")
                        } else s
                    }
                }
                if (slotIndex == 0) {
                    _autoCreateState.update {
                        it.copy(
                            isCheckingFresh = false,
                            isAutoLoopActive = false,
                            statusText = "Tried 15 numbers — tap Swap manually or change range",
                            error = "All checked numbers already had Facebook accounts"
                        )
                    }
                }
                return
            }
            lastAutoSwapMs = now
            lastSwappedNoPlusNumber = previousNumber?.noPlusNumber.orEmpty()
            checkLoopActive = true
        }

        if (previousNumber != null) {
            appContext?.let { OtpWatchService.stopWatchingNumber(it, previousNumber.noPlusNumber) }
        }
        slotOtpJobs[slotIndex]?.cancel()

        val nextAttempt = (currentSlot?.attemptNumber ?: currentState.attemptNumber) + 1
        val identity = currentSlot?.identity ?: currentState.virtualIdentity ?: prepareIdentityForSession(rangeItem.country)
        val password = currentSlot?.password ?: currentState.passwordUsed.ifBlank { localStore.customPassword.value }
        val panel = currentSlot?.sourcePanel ?: currentState.sourcePanel
        val keepAutomation = if (isAutoDetectedDuplicate) true else currentState.isAutoLoopActive

        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(
                        isSwapping = true,
                        isPollingOtp = false,
                        isCheckingFresh = false,
                        isFreshVerified = false,
                        otpCode = "",
                        fullSmsMessage = "",
                        attemptNumber = nextAttempt,
                        statusText = "$reason → Fetching fresh (#$nextAttempt)...",
                        error = null
                    )
                } else s
            }
        }
        if (slotIndex == 0) {
            _autoCreateState.update {
                it.copy(
                    isAutoLoopActive = keepAutomation,
                    isSwapping = true,
                    isPollingOtp = false,
                    isCheckingFresh = false,
                    isFreshVerified = false,
                    otpCode = "",
                    fullSmsMessage = "",
                    attemptNumber = nextAttempt,
                    statusText = "$reason → Fetching fresh number (#$nextAttempt)...",
                    error = null
                )
            }
        }

        viewModelScope.launch(vmExceptionHandler) {
            try {
                if (panel == 0 && previousNumber != null && previousNumber.status == "pending") {
                    arzenApi.cancelNumber(previousNumber.rentalId, previousNumber.id)
                }
            val excluded = _accountSlots.value
                .filter { it.slotIndex != slotIndex }
                .mapNotNull { it.number?.noPlusNumber?.filter { c -> c.isDigit() } }
                .toMutableSet()
            previousNumber?.noPlusNumber?.filter { it.isDigit() }?.let { excluded.add(it) }

            val res = allocateDistinctNumberForSlot(
                rangeItem = rangeItem,
                sourcePanel = panel,
                excludedNumbers = excluded,
                onAttemptStatus = { st ->
                    _accountSlots.update { list ->
                        list.map { s -> if (s.slotIndex == slotIndex) s.copy(statusText = st) else s }
                    }
                }
            )
            val allocated = res.getOrNull()
            if (allocated == null) {
                val errMsg = res.exceptionOrNull()?.message ?: "Swap allocation failed"
                _accountSlots.update { list ->
                    list.map { s ->
                        if (s.slotIndex == slotIndex) {
                            s.copy(isSwapping = false, statusText = "Swap failed", error = errMsg)
                        } else s
                    }
                }
                if (slotIndex == 0) {
                    _autoCreateState.update {
                        it.copy(isSwapping = false, isAutoLoopActive = false, statusText = "Swap failed", error = errMsg)
                    }
                }
                return@launch
            }

            recordToHistory(allocated, sourcePanel = panel)
            val shouldCheckFresh = localStore.freshNumberCheckEnabled.value || checkLoopActive
            val slotCountry = CountryFlagHelper.countryNameFor(allocated.country.ifBlank { rangeItem.country }, allocated.noPlusNumber)
            val slotDial = allocated.dial.takeIf { it.isNotBlank() }?.let { if (it.startsWith("+")) it else "+$it" }
                ?: CountryFlagHelper.dialCodeFor(slotCountry, allocated.noPlusNumber)
            val slotFlag = CountryFlagHelper.flagFor(slotCountry, slotDial.ifBlank { allocated.noPlusNumber })

            _accountSlots.update { list ->
                list.map { s ->
                    if (s.slotIndex == slotIndex) {
                        s.copy(
                            number = allocated,
                            countryName = slotCountry,
                            dialCode = slotDial,
                            flagEmoji = slotFlag,
                            isSwapping = false,
                            isPollingOtp = true,
                            isCheckingFresh = shouldCheckFresh,
                            statusText = if (shouldCheckFresh) "Checking fresh..." else "Auto creating...",
                            error = null
                        )
                    } else s
                }
            }
            if (slotIndex == 0) {
                _autoCreateState.update {
                    it.copy(
                        isSwapping = false,
                        isPollingOtp = true,
                        isCheckingFresh = shouldCheckFresh,
                        currentNumber = allocated,
                        otpCode = allocated.otp,
                        fullSmsMessage = allocated.message,
                        statusText = if (shouldCheckFresh) "Checking if ${allocated.fullNumber} is fresh..." else "Auto-filling ${identity.fullName}...",
                        error = null
                    )
                }
            }
            onSlotSessionReady(slotIndex, allocated, identity, password, keepAutomation, shouldCheckFresh)
                startSlotOtpWatcher(
                    slotIndex = slotIdxOrDefault(slotIndex),
                    allocated = allocated,
                    sourcePanel = panel,
                    keepExisting = _accountSlots.value.size > 1,
                    onSlotOtpReceived = onSlotOtpReceived
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                val errMsg = t.message ?: "Swap failed"
                appendConsoleLog(
                    slotIndex = slotIndex,
                    flagEmoji = "⚠️",
                    title = "Swap Error",
                    detail = errMsg,
                    level = ConsoleLogLevel.ERROR
                )
                _accountSlots.update { list ->
                    list.map { s ->
                        if (s.slotIndex == slotIndex) s.copy(isSwapping = false, statusText = "Swap failed", error = errMsg) else s
                    }
                }
                if (slotIndex == 0) {
                    _autoCreateState.update {
                        it.copy(isSwapping = false, isAutoLoopActive = false, statusText = "Swap failed", error = errMsg)
                    }
                }
            }
        }
    }

    private fun slotIdxOrDefault(idx: Int): Int = idx.coerceIn(0, 4)

    private suspend fun pollSlotOtpFallback(
        slotIndex: Int,
        allocated: ArzenNumberData,
        sourcePanel: Int,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        val expMs = if (allocated.expiresAt > 0L) allocated.expiresAt * 1000L else (System.currentTimeMillis() + 1_200_000L)
        while (kotlinx.coroutines.currentCoroutineContext().isActive &&
            System.currentTimeMillis() < expMs
        ) {
            if (sourcePanel == 0) {
                val updated = arzenApi.pollNumberOtp(
                    rentalId = allocated.rentalId,
                    numberId = allocated.id,
                    noPlusNumber = allocated.noPlusNumber,
                    waitSeconds = 12
                ).getOrNull()
                if (updated != null) {
                    val cleanOtp = updated.otp.trim()
                        .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    val cleanMsg = updated.message.trim()
                        .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    val extractedOtp = cleanOtp.ifBlank {
                        Regex("""\b(\d{4,8})\b""").find(cleanMsg)?.groupValues?.getOrNull(1).orEmpty()
                    }
                    if (extractedOtp.isNotBlank()) {
                        if (System.currentTimeMillis() >= expMs) break
                        handleIncomingOtpEvent(allocated.noPlusNumber, extractedOtp, cleanMsg, updated.status)
                        return
                    } else if (updated.status != "pending" && updated.status != "waiting" && updated.status != "success") {
                        handleIncomingOtpEvent(allocated.noPlusNumber, "", cleanMsg, updated.status)
                        return
                    }
                }
                delay(1200L)
            } else {
                val updatedSl = if (sourcePanel == 1) {
                    smsLyticApi.pollNumberOtp(
                        numberWithoutPlus = allocated.noPlusNumber,
                        waitSeconds = 15,
                        ignoreKeys = seenOtpKeys.toSet(),
                        minTimestampSec = resendRequestedAtSec
                    ).getOrNull()
                } else {
                    cloud2009Api.pollNumberOtp(
                        numberWithoutPlus = allocated.noPlusNumber,
                        waitSeconds = 15,
                        ignoreKeys = seenOtpKeys.toSet(),
                        minTimestampSec = resendRequestedAtSec
                    ).getOrNull()
                }
                val cleanSlOtp = updatedSl?.otp?.trim()
                    ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                    .orEmpty()
                val cleanSlMsg = updatedSl?.message?.trim()
                    ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                    .orEmpty()
                if (updatedSl != null && cleanSlOtp.isNotBlank()) {
                    if (System.currentTimeMillis() >= expMs) break
                    handleIncomingOtpEvent(allocated.noPlusNumber, cleanSlOtp, cleanSlMsg, updatedSl.status)
                    return
                }
                delay(150L)
            }
        }
        if (System.currentTimeMillis() >= expMs) {
            localStore.markCreatedAccountExpired(allocated.noPlusNumber, "Expired")
        }
    }

    fun cancelActiveNumber() {
        otpPollingJob?.cancel()
        otpPollingJob = null
        autoForgetAfterCreateJob?.cancel()
        batchAllocationComplete = false
        // Keep OtpWatchService & fallback OTP pollers alive for accounts already created so arriving OTPs still show in ID
        appContext?.let { OtpWatchService.finishCreationKeepWatchers(it) }
        checkLoopActive = false
        lastSwappedNoPlusNumber = ""
        resendRequestedAtSec = 0L
        val state = _autoCreateState.value
        val activeNum = state.currentNumber
        appendConsoleLog(
            slotIndex = 0,
            number = activeNum?.fullNumber.orEmpty(),
            flagEmoji = "⏹️",
            title = "Stopped Account Creation",
            detail = "Creation stopped • Created accounts stay in ID & receive OTP until expired",
            level = ConsoleLogLevel.WARNING
        )
        _accountSlots.value = emptyList()
        _autoCreateState.value = AutoCreateSessionState(
            isActive = false,
            isAutoLoopActive = false,
            statusText = "Stopped • Watching created IDs for OTP"
        )
    }

    fun startForgetQueue(
        startFromRecord: CreatedAccountRecord? = null,
        customQueue: List<CreatedAccountRecord>? = null,
        onError: (String) -> Unit = {}
    ) {
        val nowSec = System.currentTimeMillis() / 1000L
        val all = localStore.createdAccounts.value
        val activeAccounts = all.filter { rec ->
            !rec.isExpired && (rec.expiresAtSec <= 0L || nowSec < rec.expiresAtSec)
        }
        if (all.isEmpty() && customQueue.isNullOrEmpty()) {
            onError("No created accounts in ID Vault yet")
            return
        }
        if (activeAccounts.isEmpty() && customQueue.isNullOrEmpty()) {
            onError("All created numbers expired — cannot receive new Forget OTP")
            return
        }

        val queue = if (!customQueue.isNullOrEmpty()) {
            customQueue.filter { rec ->
                !rec.isExpired && (rec.expiresAtSec <= 0L || nowSec < rec.expiresAtSec)
            }
        } else if (startFromRecord != null) {
            val targetExpired = startFromRecord.isExpired ||
                (startFromRecord.expiresAtSec > 0L && nowSec >= startFromRecord.expiresAtSec)
            if (targetExpired) {
                onError("This number (${startFromRecord.number}) already expired")
                return
            }
            val startIdx = activeAccounts.indexOfFirst {
                it.noPlusNumber == startFromRecord.noPlusNumber
            }.coerceAtLeast(0)
            activeAccounts.drop(startIdx)
        } else {
            activeAccounts
        }
        if (queue.isEmpty()) {
            onError("No active accounts available for Forget")
            return
        }

        autoForgetAfterCreateJob?.cancel()
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        _forgetState.value = ForgetSessionState(
            isActive = true,
            queue = queue,
            currentIndex = 0,
            phaseStatus = "Starting Auto Forget #1/${queue.size}...",
            isPausedForCaptcha = false,
            isWaitingOtp = false
        )
        runCurrentForgetAccount()
    }

    private fun runCurrentForgetAccount() {
        val state = _forgetState.value
        if (!state.isActive) return
        val rec = state.currentAccount
        if (rec == null) {
            finishForgetQueue()
            return
        }

        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        forgetSmsRequestedAtSec = 0L
        val cleanNoPlus = rec.noPlusNumber.filter { it.isDigit() }
        appContext?.let { OtpWatchService.stopWatchingNumber(it, cleanNoPlus) }

        _forgetState.update {
            it.copy(
                phaseStatus = "Preparing ${rec.number}...",
                isPausedForCaptcha = false,
                captchaHint = "",
                isWaitingOtp = false,
                error = null
            )
        }
        appendConsoleLog(
            slotIndex = 0,
            number = rec.number,
            flagEmoji = rec.flagEmoji,
            title = "Forget Account #${state.currentIndex + 1}/${state.queue.size}",
            detail = "Opening FB Recover (SMS-only) for ${rec.number}",
            level = ConsoleLogLevel.INFO
        )

        forgetOtpJob = viewModelScope.launch(vmExceptionHandler) {
            val preExistingKeys = mutableSetOf<String>()
            val snapshotKeys = when (rec.sourcePanel) {
                1 -> smsLyticApi.snapshotExistingSmsKeys(cleanNoPlus)
                2 -> cloud2009Api.snapshotExistingSmsKeys(cleanNoPlus)
                else -> arzenApi.snapshotExistingSmsKeys(rec.rentalId, cleanNoPlus)
            }
            preExistingKeys.addAll(snapshotKeys)
            if (rec.otp.isNotBlank() && snapshotKeys.isEmpty() && rec.sourcePanel == 0) {
                preExistingKeys.add("otp:${rec.otp.trim()}")
            }
            var forgetStartSec = System.currentTimeMillis() / 1000L
            var didSnapshotAfterSmsClick = false

            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onLaunchForgetForAccount?.invoke(rec)
            }

            val expMs = if (rec.expiresAtSec > 0L) {
                rec.expiresAtSec * 1000L
            } else {
                System.currentTimeMillis() + 1_200_000L
            }

            while (kotlinx.coroutines.currentCoroutineContext().isActive &&
                _forgetState.value.isActive &&
                _forgetState.value.currentAccount?.noPlusNumber == rec.noPlusNumber &&
                System.currentTimeMillis() < expMs
            ) {
                if (!_forgetState.value.isWaitingOtp) {
                    delay(350L)
                    continue
                }
                if (!didSnapshotAfterSmsClick) {
                    didSnapshotAfterSmsClick = true
                    val latestKeys = when (rec.sourcePanel) {
                        1 -> smsLyticApi.snapshotExistingSmsKeys(cleanNoPlus)
                        2 -> cloud2009Api.snapshotExistingSmsKeys(cleanNoPlus)
                        else -> arzenApi.snapshotExistingSmsKeys(rec.rentalId, cleanNoPlus)
                    }
                    preExistingKeys.addAll(latestKeys)
                    val reqSec = forgetSmsRequestedAtSec
                    if (reqSec > 0L) {
                        forgetStartSec = reqSec - 2L
                    }
                }
                if (rec.sourcePanel == 0) {
                    val updated = arzenApi.pollNumberOtp(
                        rentalId = rec.rentalId,
                        numberId = rec.numberId,
                        noPlusNumber = cleanNoPlus,
                        waitSeconds = 10,
                        ignoreKeys = preExistingKeys
                    ).getOrNull()
                    if (updated != null) {
                        val cleanOtp = updated.otp.trim()
                            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                            .orEmpty()
                        val cleanMsg = updated.message.trim()
                            .takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                            .orEmpty()
                        val extracted = cleanOtp.ifBlank {
                            Regex("""\b(\d{4,8})\b""").find(cleanMsg)?.groupValues?.getOrNull(1).orEmpty()
                        }
                        if (extracted.isNotBlank()) {
                            onFreshForgetOtpArrived(rec, extracted, cleanMsg)
                            return@launch
                        } else if (updated.status in listOf("cancelled", "expired", "failed", "refunded")) {
                            localStore.markCreatedAccountExpired(cleanNoPlus, updated.status.replaceFirstChar { it.uppercase() })
                            onForgetAccountSkipped("Number ${updated.status} — skipping...")
                            return@launch
                        }
                    }
                    delay(1200L)
                } else {
                    val updatedSl = if (rec.sourcePanel == 1) {
                        smsLyticApi.pollNumberOtp(
                            numberWithoutPlus = cleanNoPlus,
                            waitSeconds = 12,
                            ignoreKeys = preExistingKeys,
                            minTimestampSec = forgetStartSec
                        ).getOrNull()
                    } else {
                        cloud2009Api.pollNumberOtp(
                            numberWithoutPlus = cleanNoPlus,
                            waitSeconds = 12,
                            ignoreKeys = preExistingKeys,
                            minTimestampSec = forgetStartSec
                        ).getOrNull()
                    }
                    val cleanSlOtp = updatedSl?.otp?.trim()
                        ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    val cleanSlMsg = updatedSl?.message?.trim()
                        ?.takeUnless { it.equals("null", true) || it.equals("undefined", true) }
                        .orEmpty()
                    if (updatedSl != null && cleanSlOtp.isNotBlank()) {
                        onFreshForgetOtpArrived(rec, cleanSlOtp, cleanSlMsg)
                        return@launch
                    }
                    delay(300L)
                }
            }

            if (System.currentTimeMillis() >= expMs &&
                _forgetState.value.isActive &&
                _forgetState.value.currentAccount?.noPlusNumber == rec.noPlusNumber
            ) {
                localStore.markCreatedAccountExpired(cleanNoPlus, "Expired")
                onForgetAccountSkipped("Number expired — moving to next...")
            }
        }
    }

    private fun onFreshForgetOtpArrived(
        rec: CreatedAccountRecord,
        otp: String,
        message: String
    ) {
        val state = _forgetState.value
        if (!state.isActive || state.currentAccount?.noPlusNumber != rec.noPlusNumber) return

        val cleanNoPlus = rec.noPlusNumber.filter { it.isDigit() }
        localStore.updateCreatedAccountOtp(cleanNoPlus, otp, "Forget OTP: $otp")
        localStore.savePendingAutoCopyOtp(otp = otp, fullNumber = rec.number, alreadyCopied = true)

        val nowSec = System.currentTimeMillis() / 1000L
        recordToHistory(
            number = ArzenNumberData(
                id = rec.numberId,
                number = rec.number,
                fullNumber = rec.number,
                nationalNumber = cleanNoPlus,
                noPlusNumber = cleanNoPlus,
                dial = rec.dialCode,
                country = rec.country,
                operator = "Facebook",
                service = "Facebook Forget",
                status = "success",
                otp = otp,
                message = message,
                range = if (cleanNoPlus.length >= 4) "${cleanNoPlus.take(4)}XXX" else "",
                createdAt = nowSec,
                expiresAt = rec.expiresAtSec.takeIf { it > 0L } ?: (nowSec + 1200L),
                rentalId = rec.rentalId
            ),
            sourcePanel = rec.sourcePanel,
            otp = otp,
            message = message
        )
        appendConsoleLog(
            slotIndex = 0,
            number = rec.number,
            flagEmoji = rec.flagEmoji,
            title = "Forget OTP Arrived: $otp",
            detail = "SMS OTP received on ${rec.number} — Switching next...",
            level = ConsoleLogLevel.SUCCESS
        )

        onForgetOtpArrived?.invoke(rec, otp)
        _forgetState.update {
            it.copy(
                completedCount = it.completedCount + 1,
                lastOtp = otp,
                lastOtpNumber = rec.number,
                isPausedForCaptcha = false,
                isWaitingOtp = false,
                phaseStatus = "OTP $otp arrived! Taking next number..."
            )
        }

        forgetAdvanceJob?.cancel()
        forgetAdvanceJob = viewModelScope.launch(vmExceptionHandler) {
            delay(1000L)
            advanceForgetQueue()
        }
    }

    fun onForgetPhaseUpdate(phase: String) {
        if (phase.isBlank()) return
        _forgetState.update { cur ->
            if (!cur.isActive) cur else cur.copy(phaseStatus = phase)
        }
    }

    fun onForgetCaptchaStateUpdate(paused: Boolean, hint: String) {
        _forgetState.update { cur ->
            if (!cur.isActive) cur
            else cur.copy(
                isPausedForCaptcha = paused,
                captchaHint = if (paused) hint.ifBlank { "Complete CAPTCHA below — auto-resumes right after" } else "",
                phaseStatus = if (paused) "CAPTCHA — Solve below to continue" else "CAPTCHA solved — selecting SMS..."
            )
        }
    }

    fun onForgetSmsRequestedUpdate() {
        if (forgetSmsRequestedAtSec == 0L) {
            forgetSmsRequestedAtSec = System.currentTimeMillis() / 1000L
        }
        _forgetState.update { cur ->
            if (!cur.isActive) cur
            else cur.copy(
                isPausedForCaptcha = false,
                isWaitingOtp = true,
                phaseStatus = "SMS OTP requested • Waiting OTP..."
            )
        }
    }

    fun onForgetCodeScreenUpdate() {
        if (forgetSmsRequestedAtSec == 0L) {
            forgetSmsRequestedAtSec = System.currentTimeMillis() / 1000L
        }
        _forgetState.update { cur ->
            if (!cur.isActive) cur
            else cur.copy(
                isPausedForCaptcha = false,
                isWaitingOtp = true,
                phaseStatus = "SMS Code sent • Waiting OTP..."
            )
        }
    }

    fun onForgetAccountSkipped(reason: String) {
        val state = _forgetState.value
        if (!state.isActive) return
        val curRec = state.currentAccount
        appendConsoleLog(
            slotIndex = 0,
            number = curRec?.number.orEmpty(),
            flagEmoji = curRec?.flagEmoji ?: "⏭️",
            title = "Forget Skipped",
            detail = reason,
            level = ConsoleLogLevel.WARNING
        )
        _forgetState.update {
            it.copy(
                skippedCount = it.skippedCount + 1,
                isPausedForCaptcha = false,
                isWaitingOtp = false,
                phaseStatus = reason
            )
        }
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        forgetAdvanceJob = viewModelScope.launch(vmExceptionHandler) {
            delay(1000L)
            advanceForgetQueue()
        }
    }

    fun onForgetRateLimit(reason: String) {
        val state = _forgetState.value
        if (!state.isActive) return
        appendConsoleLog(
            slotIndex = 0,
            number = state.currentAccount?.number.orEmpty(),
            flagEmoji = "⚠️",
            title = "Forget Rate Limited",
            detail = reason,
            level = ConsoleLogLevel.ERROR
        )
        _forgetState.update {
            it.copy(
                isPausedForCaptcha = false,
                phaseStatus = reason,
                error = reason
            )
        }
    }

    fun skipCurrentForgetAccount() {
        if (!_forgetState.value.isActive) return
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        _forgetState.update {
            it.copy(
                skippedCount = it.skippedCount + 1,
                isPausedForCaptcha = false,
                isWaitingOtp = false,
                error = null
            )
        }
        advanceForgetQueue()
    }

    fun retryCurrentForgetAccount() {
        if (!_forgetState.value.isActive) return
        runCurrentForgetAccount()
    }

    private fun advanceForgetQueue() {
        val cur = _forgetState.value
        if (!cur.isActive) return
        val nextIdx = cur.currentIndex + 1
        if (nextIdx >= cur.queue.size) {
            finishForgetQueue()
        } else {
            _forgetState.update {
                it.copy(
                    currentIndex = nextIdx,
                    isPausedForCaptcha = false,
                    captchaHint = "",
                    isWaitingOtp = false,
                    error = null
                )
            }
            runCurrentForgetAccount()
        }
    }

    private fun finishForgetQueue() {
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        val done = _forgetState.value.completedCount
        val skipped = _forgetState.value.skippedCount
        _forgetState.update {
            it.copy(
                isActive = false,
                isPausedForCaptcha = false,
                captchaHint = "",
                isWaitingOtp = false,
                phaseStatus = "Finished • $done OTP(s) received"
            )
        }
        onForgetQueueCompleted?.invoke(done, skipped)
    }

    fun stopForgetQueue() {
        autoForgetAfterCreateJob?.cancel()
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        _forgetState.value = ForgetSessionState(
            isActive = false,
            phaseStatus = "Forget stopped"
        )
    }

    override fun onCleared() {
        super.onCleared()
        otpPollingJob?.cancel()
        autoForgetAfterCreateJob?.cancel()
        forgetOtpJob?.cancel()
        forgetAdvanceJob?.cancel()
        slotOtpJobs.values.forEach { it.cancel() }
        consolePollingJob?.cancel()
        smsLyticConsolePollingJob?.cancel()
        cloud2009ConsolePollingJob?.cancel()
        cloud2009TelegramBgJob?.cancel()
    }
}
