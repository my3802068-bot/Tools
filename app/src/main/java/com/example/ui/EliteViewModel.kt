package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.EliteAiRepository
import com.example.data.ApprovedKeyEntry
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
import com.example.data.SmsLyticRangeItem
import com.example.data.VirtualIdentity
import com.example.data.VirtualNameGenerator
import com.example.data.sanitizeAccountCount
import com.example.service.EliteReminderHelper
import com.example.service.OtpWatchService
import com.example.service.TopRangeInsight
import com.example.service.panelLabelFor
import com.example.ui.components.EliteAiMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private val aiRepository: EliteAiRepository = EliteAiRepository(appContext)
) : ViewModel() {

    val customPassword: StateFlow<String> = localStore.customPassword
    val autoVirtualNameEnabled: StateFlow<Boolean> = localStore.autoVirtualNameEnabled
    val freshNumberCheckEnabled: StateFlow<Boolean> = localStore.freshNumberCheckEnabled
    val batchAccountCount: StateFlow<Int> = localStore.batchAccountCount
    val isOverlayBubbleEnabled: StateFlow<Boolean> = localStore.isOverlayBubbleEnabled
    val createdAccounts: StateFlow<List<CreatedAccountRecord>> = localStore.createdAccounts
    val deviceApiKey: StateFlow<String> = localStore.deviceApiKey
    val isAppActivated: StateFlow<Boolean> = localStore.isAppActivated
    val approvedKeys: StateFlow<List<ApprovedKeyEntry>> = localStore.approvedKeys

    fun tryUnlockWithPassword(password: String): Boolean {
        return localStore.tryUnlockWithPassword(password)
    }

    fun tryUnlockWithApprovalCode(code: String): Boolean {
        return localStore.tryUnlockWithApprovalCode(code)
    }

    fun approveUserKey(rawKey: String, note: String = ""): ApprovedKeyEntry? {
        return localStore.approveUserKey(rawKey, note)
    }

    private val _selectedPanel = MutableStateFlow(0) // 0 = Source 1, 1 = Source 2, 2 = Source 3
    val selectedPanel: StateFlow<Int> = _selectedPanel.asStateFlow()
    private var lastSelectedRangePanel: Int = 0

    fun selectPanel(panel: Int) {
        _selectedPanel.value = panel.coerceIn(0, 2)
    }

    private val _autoCreateOnRangeSelect = MutableStateFlow(true)
    val autoCreateOnRangeSelect: StateFlow<Boolean> = _autoCreateOnRangeSelect.asStateFlow()

    fun setAutoCreateOnRangeSelect(enabled: Boolean) {
        _autoCreateOnRangeSelect.value = enabled
    }

    fun setBatchAccountCount(count: Int) {
        localStore.setBatchAccountCount(sanitizeAccountCount(count))
    }

    fun setOverlayBubbleEnabled(enabled: Boolean) {
        localStore.setOverlayBubbleEnabled(enabled)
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

    private val _historyState = MutableStateFlow(
        HistoryUiState(entries = localStore.numberHistory.value)
    )
    val historyState: StateFlow<HistoryUiState> = _historyState.asStateFlow()

    private val _autoCreateState = MutableStateFlow(AutoCreateSessionState())
    val autoCreateState: StateFlow<AutoCreateSessionState> = _autoCreateState.asStateFlow()

    private val _accountSlots = MutableStateFlow<List<AccountSlotState>>(emptyList())
    val accountSlots: StateFlow<List<AccountSlotState>> = _accountSlots.asStateFlow()

    private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<EliteAiMessage>>(emptyList())
    val aiMessages: StateFlow<List<EliteAiMessage>> = _aiMessages.asStateFlow()

    private val _isAiThinking = MutableStateFlow(false)
    val isAiThinking: StateFlow<Boolean> = _isAiThinking.asStateFlow()

    private val _hasUnreadAiMessage = MutableStateFlow(false)
    val hasUnreadAiMessage: StateFlow<Boolean> = _hasUnreadAiMessage.asStateFlow()

    private val _topThreeRanges = MutableStateFlow<List<TopRangeInsight>>(emptyList())
    val topThreeRanges: StateFlow<List<TopRangeInsight>> = _topThreeRanges.asStateFlow()

    private var consoleLogSeq = 0L
    private var aiMsgSeq = 1L
    private var startupBriefingDone = false
    @Volatile
    private var isAiSheetOpen: Boolean = false
    private var aiChatJob: Job? = null
    private var otpPollingJob: Job? = null
    private val slotOtpJobs = mutableMapOf<Int, Job>()
    private var consolePollingJob: Job? = null
    private var smsLyticConsolePollingJob: Job? = null
    private var cloud2009ConsolePollingJob: Job? = null
    private val lastAutoSwapMsBySlot = mutableMapOf<Int, Long>()
    private val lastSwappedNoPlusBySlot = mutableMapOf<Int, String>()
    private val checkLoopActiveBySlot = mutableMapOf<Int, Boolean>()
    private val seenOtpKeys = mutableSetOf<String>()
    private var resendRequestedAtSec: Long = 0L
    @Volatile
    private var batchAllocationComplete: Boolean = false

    private var activeSlotOtpCallback: ((slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit)? = null
    var onAutoStoppedAfterCreation: ((createdCount: Int, reason: String) -> Unit)? = null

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
        localStore.loadActiveSelectedRange()?.let { (savedPanel, savedItem) ->
            val cleanPanel = savedPanel.coerceIn(0, 2)
            lastSelectedRangePanel = cleanPanel
            _selectedPanel.value = cleanPanel
            when (cleanPanel) {
                1 -> _smsLyticRangesState.update { it.copy(selectedRange = savedItem) }
                2 -> _cloud2009RangesState.update { it.copy(selectedRange = savedItem) }
                else -> _rangesState.update { it.copy(selectedRange = savedItem) }
            }
        }
        viewModelScope.launch(vmExceptionHandler) {
            runCatching {
                OtpWatchService.liveOtpEvents.collect { evt ->
                    handleIncomingOtpEvent(evt.noPlusNumber, evt.otp, evt.message, evt.status)
                }
            }
        }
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
        val slots = _accountSlots.value
        val matchedSlots = slots.filter {
            it.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus
        }

        if (otp.isNotBlank()) {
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
                    if (saveCompletedSlotToIdVault(slot, otpOverride = otp, statusOverride = "Created • OTP Ready")) {
                        accepted = true
                    }
                }
            } else if (savedRec != null) {
                accepted = localStore.updateCreatedAccountOtp(cleanNoPlus, otp, "Created • OTP Ready")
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
                title = "OTP Received & Auto-Copied: $otp",
                detail = "Account verified on ${firstMatched?.number?.fullNumber ?: "+$cleanNoPlus"}",
                level = ConsoleLogLevel.SUCCESS
            )
            if (matchedSlots.isNotEmpty()) {
                _accountSlots.update { currentList ->
                    currentList.map { slot ->
                        if (slot.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus) {
                            val updatedNum = slot.number.copy(
                                status = status.ifBlank { "success" },
                                otp = otp,
                                message = message
                            )
                            recordToHistory(updatedNum, sourcePanel = slot.sourcePanel, otp = otp, message = message)
                            slot.copy(
                                number = updatedNum,
                                otpCode = otp,
                                fullSmsMessage = message,
                                isPollingOtp = false,
                                isCheckingFresh = false,
                                otpScreenReached = true,
                                statusText = "OTP Ready & Copied: $otp"
                            )
                        } else slot
                    }
                }
                matchedSlots.forEach { slot ->
                    val updatedNum = slot.number?.copy(
                        status = status.ifBlank { "success" },
                        otp = otp,
                        message = message
                    ) ?: return@forEach
                    activeSlotOtpCallback?.invoke(slot.slotIndex, otp, message, updatedNum)
                }
            }

            val curNum = _autoCreateState.value.currentNumber
            if (curNum != null && curNum.noPlusNumber.filter { c -> c.isDigit() } == cleanNoPlus) {
                val updated = curNum.copy(
                    status = status.ifBlank { "success" },
                    otp = otp,
                    message = message
                )
                recordToHistory(updated, sourcePanel = _autoCreateState.value.sourcePanel, otp = otp, message = message)
                _autoCreateState.update {
                    it.copy(
                        currentNumber = updated,
                        otpCode = otp,
                        fullSmsMessage = message,
                        isPollingOtp = false,
                        isCheckingFresh = false,
                        isAutoLoopActive = false,
                        statusText = "OTP Ready & Copied: $otp"
                    )
                }
                if (matchedSlots.isEmpty()) {
                    activeSlotOtpCallback?.invoke(0, otp, message, updated)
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
                    status = status.ifBlank { "success" },
                    otp = otp,
                    message = message,
                    range = activeSelectedRange()?.range.orEmpty(),
                    createdAt = savedRec.timestampSec,
                    expiresAt = savedRec.expiresAtSec.takeIf { it > 0L } ?: (nowSec + 1200L)
                )
                recordToHistory(fallbackNum, sourcePanel = savedRec.sourcePanel, otp = otp, message = message)
                activeSlotOtpCallback?.invoke(((savedRec.slotNumber) - 1).coerceIn(0, 5), otp, message, fallbackNum)
            }
            checkBatchAutoStopCondition()
        } else if (status.isNotBlank()) {
            localStore.markCreatedAccountExpired(cleanNoPlus, status.replaceFirstChar { it.uppercase() })
            val firstMatched = matchedSlots.firstOrNull()
            appendConsoleLog(
                slotIndex = firstMatched?.slotIndex ?: 0,
                number = firstMatched?.number?.fullNumber ?: "+$cleanNoPlus",
                flagEmoji = firstMatched?.flagEmoji ?: "⚠️",
                title = "Number Status: $status",
                detail = message.ifBlank { "Number stopped or expired ($status)" },
                level = ConsoleLogLevel.ERROR
            )
            _accountSlots.update { currentList ->
                currentList.map { slot ->
                    if (slot.number?.noPlusNumber?.filter { c -> c.isDigit() } == cleanNoPlus) {
                        slot.copy(isPollingOtp = false, isCheckingFresh = false, statusText = "Number $status", error = "Expired ($status)")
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
        lastSelectedRangePanel = cleanPanel
        _selectedPanel.value = cleanPanel
        when (cleanPanel) {
            1 -> _smsLyticRangesState.update { it.copy(selectedRange = rangeItem) }
            2 -> _cloud2009RangesState.update { it.copy(selectedRange = rangeItem) }
            else -> _rangesState.update { it.copy(selectedRange = rangeItem) }
        }
        localStore.saveActiveSelectedRange(cleanPanel, rangeItem)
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

    private fun activeSelectedPanelAndRange(): Pair<Int, FacebookRangeItem>? {
        val preferred = lastSelectedRangePanel.coerceIn(0, 2)
        val mem = when (preferred) {
            1 -> _smsLyticRangesState.value.selectedRange
            2 -> _cloud2009RangesState.value.selectedRange
            else -> _rangesState.value.selectedRange
        }
        if (mem != null) return preferred to mem
        val saved = localStore.loadActiveSelectedRange() ?: return null
        return saved.first.coerceIn(0, 2) to saved.second
    }

    fun activeSelectedRange(): FacebookRangeItem? {
        return activeSelectedPanelAndRange()?.second
    }

    var onCreatedNumberCopied: ((String) -> Unit)? = null
    private var activeBatchTargetCount: Int = 0

    private fun copyCreatedNumberToClipboard(fullNumber: String) {
        val clean = fullNumber.trim()
        if (clean.isBlank()) return
        appContext?.let { ctx ->
            runCatching {
                val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cb.setPrimaryClip(ClipData.newPlainText("Created Account Number", clean))
            }
        }
        onCreatedNumberCopied?.invoke(clean)
    }

    private fun sortRangesFreshFirst(list: List<FacebookRangeItem>): List<FacebookRangeItem> {
        val nowSec = System.currentTimeMillis() / 1000L
        return list.sortedWith(
            compareByDescending<FacebookRangeItem> { ArzenSmsApi.rangeRecencyTier(it.lastAt, nowSec) }
                .thenByDescending { if (ArzenSmsApi.rangeRecencyTier(it.lastAt, nowSec) >= 1) it.lastAt else 0L }
                .thenByDescending { it.isHot }
                .thenByDescending { it.count }
                .thenByDescending { it.lastAt }
        )
    }

    private fun mergeLiveConsoleHitsIntoRanges(sourcePanel: Int, hits: List<LiveConsoleHit>) {
        if (hits.isEmpty()) return
        val latestByRange = LinkedHashMap<String, LiveConsoleHit>()
        hits.sortedByDescending { it.ts }.forEach { hit ->
            val key = hit.range.trim()
            if (key.isNotBlank() && !latestByRange.containsKey(key)) {
                latestByRange[key] = hit
            }
        }
        if (latestByRange.isEmpty()) return

        fun applyMerge(stateFlow: MutableStateFlow<RangesUiState>) {
            stateFlow.update { st ->
                val byKey = LinkedHashMap<String, FacebookRangeItem>()
                st.ranges.forEach { byKey[it.range.trim()] = it }
                latestByRange.forEach { (key, hit) ->
                    val existing = byKey[key]
                    val resolvedCountry = CountryFlagHelper.countryNameFor(hit.country, hit.dialCode.ifBlank { key })
                    val resolvedDial = hit.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(resolvedCountry, key) }
                    val resolvedFlag = CountryFlagHelper.flagFor(resolvedCountry, resolvedDial.ifBlank { key })
                    if (existing != null) {
                        val newestTs = maxOf(existing.lastAt, hit.ts)
                        byKey[key] = existing.copy(
                            lastAt = newestTs,
                            count = maxOf(existing.count, hit.hitCount),
                            isHot = true,
                            flagEmoji = existing.flagEmoji.ifBlank { resolvedFlag }
                        )
                    } else {
                        byKey[key] = FacebookRangeItem(
                            range = key,
                            prefix = key.replace("X", "", ignoreCase = true),
                            country = resolvedCountry,
                            dial = resolvedDial,
                            count = hit.hitCount.coerceAtLeast(1),
                            lastAt = hit.ts,
                            bulk = false,
                            isHot = true,
                            flagEmoji = resolvedFlag
                        )
                    }
                }
                st.copy(ranges = sortRangesFreshFirst(byKey.values.toList()))
            }
        }

        when (sourcePanel) {
            1 -> applyMerge(_smsLyticRangesState)
            2 -> applyMerge(_cloud2009RangesState)
            else -> applyMerge(_rangesState)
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
                otp = otp.trim(),
                message = message.trim(),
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
                        error = "ARZEN_SMS_API_KEY not set in Secrets panel"
                    )
                }
                return@launch
            }
            _rangesState.update { it.copy(isLoading = true, error = null, isApiKeyMissing = false) }
            val result = arzenApi.fetchFacebookRanges()
            result.onSuccess { list ->
                _rangesState.update {
                    it.copy(isLoading = false, ranges = sortRangesFreshFirst(list), error = null)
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
                val mapped = sortRangesFreshFirst(
                    smsList.map { sl ->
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
                    }
                )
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
                val mapped = sortRangesFreshFirst(
                    list.map { sl ->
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
                    }
                )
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
                            error = "ARZEN_SMS_API_KEY not set in Secrets panel"
                        )
                    }
                    break
                }
                _consoleState.update { it.copy(isLoading = it.hits.isEmpty()) }
                val res = arzenApi.fetchFacebookConsole(afterId = 0L)
                res.onSuccess { snapshot ->
                    val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                    _consoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = sortedHits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    mergeLiveConsoleHitsIntoRanges(0, sortedHits)
                }.onFailure { err ->
                    _consoleState.update {
                        it.copy(isLoading = false, error = err.message ?: "Console fetch failed")
                    }
                }
                delay(1500L)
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
            arzenApi.fetchFacebookConsole(afterId = 0L).onSuccess { snapshot ->
                val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                _consoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = sortedHits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                mergeLiveConsoleHitsIntoRanges(0, sortedHits)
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
                    val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                    _smsLyticConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = sortedHits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    mergeLiveConsoleHitsIntoRanges(1, sortedHits)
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
                val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                _smsLyticConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = sortedHits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                mergeLiveConsoleHitsIntoRanges(1, sortedHits)
            }.onFailure { err ->
                _smsLyticConsoleState.update {
                    it.copy(isLoading = false, error = err.message ?: "Source 2 refresh failed")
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
                    val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                    _cloud2009ConsoleState.update {
                        it.copy(
                            isLoading = false,
                            hits = sortedHits,
                            perMin = snapshot.perMin,
                            totalHits = snapshot.total,
                            error = null
                        )
                    }
                    mergeLiveConsoleHitsIntoRanges(2, sortedHits)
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
                val sortedHits = snapshot.hits.sortedByDescending { it.ts }
                _cloud2009ConsoleState.update {
                    it.copy(
                        isLoading = false,
                        hits = sortedHits,
                        perMin = snapshot.perMin,
                        totalHits = snapshot.total,
                        error = null
                    )
                }
                mergeLiveConsoleHitsIntoRanges(2, sortedHits)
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

    fun startSingleFromFloatingBubble(
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val chosenPair = activeSelectedPanelAndRange()
        if (chosenPair == null) {
            onFallbackError("Please select a Country Range first!")
            return
        }
        val (chosenPanel, chosen) = chosenPair
        if (chosenPanel == 0 && !arzenApi.isApiKeyConfigured()) {
            onFallbackError("ARZEN_SMS_API_KEY missing in Secrets panel")
            return
        }
        startMultiAccountBatch(
            rangeItem = chosen,
            sourcePanel = chosenPanel,
            runAutomation = true,
            batchCountOverride = sanitizeAccountCount(localStore.batchAccountCount.value),
            onSlotSessionReady = onSlotSessionReady,
            onSlotOtpReceived = onSlotOtpReceived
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
        val shouldRunAuto = (checkLoopActiveBySlot[slotIndex] == true) || _autoCreateState.value.isAutoLoopActive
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
                    statusText = if (current.isAutoLoopActive || (checkLoopActiveBySlot[slotIndex] == true)) {
                        "Opening limited.facebook.com/reg/ (duplicate guard active)..."
                    } else {
                        "Manual mode • ${current.currentNumber?.fullNumber.orEmpty()}"
                    }
                )
            }
        }
    }

    fun beginManualFreshCheck(slotIndex: Int = 0) {
        checkLoopActiveBySlot[slotIndex] = true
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
            copyCreatedNumberToClipboard(slotNum.fullNumber)
        }
        appendConsoleLog(
            slotIndex = slotIndex,
            number = slotNum?.fullNumber.orEmpty(),
            flagEmoji = slotObj?.flagEmoji ?: "📲",
            title = "Account Created • Number Copied",
            detail = "OTP confirmation reached & copied ${slotNum?.fullNumber ?: "Slot #${slotIndex + 1}"}",
            level = ConsoleLogLevel.SUCCESS
        )
        _accountSlots.update { list ->
            list.map { s ->
                if (s.slotIndex == slotIndex) {
                    s.copy(
                        isCheckingFresh = false,
                        otpScreenReached = true,
                        statusText = if (s.otpCode.isNotBlank()) "OTP Ready: ${s.otpCode}" else "Created • Copied & Waiting OTP"
                    )
                } else s
            }
        }
        if (slotIndex == 0 || slotObj?.number?.noPlusNumber == _autoCreateState.value.currentNumber?.noPlusNumber) {
            _autoCreateState.update { current ->
                if (!current.isActive) current
                else current.copy(
                    isCheckingFresh = false,
                    statusText = if (current.otpCode.isNotBlank()) "OTP Ready: ${current.otpCode}" else "Created • Copied & Waiting OTP"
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

        val targetBatchCount = if (activeBatchTargetCount > 0) {
            activeBatchTargetCount
        } else {
            sanitizeAccountCount(localStore.batchAccountCount.value)
        }
        if (createdDoneCount >= targetBatchCount || (batchAllocationComplete && allFinished)) {
            completeAndAutoStopCreation(createdDoneCount)
        }
    }

    private fun completeAndAutoStopCreation(createdCount: Int) {
        otpPollingJob?.cancel()
        otpPollingJob = null
        checkLoopActiveBySlot.clear()
        lastSwappedNoPlusBySlot.clear()
        lastAutoSwapMsBySlot.clear()
        activeBatchTargetCount = 0
        appContext?.let { OtpWatchService.finishCreationKeepWatchers(it) }

        val summary = if (createdCount > 0) {
            "$createdCount Account(s) Created • Stopped (Waiting OTPs)"
        } else {
            "Stopped • No account created"
        }
        appendConsoleLog(
            slotIndex = 0,
            flagEmoji = if (createdCount > 0) "✅" else "⏹️",
            title = summary,
            detail = if (createdCount > 0) {
                "OTP monitoring stays active for created accounts even after Stop or app exit"
            } else {
                "Check range or connection and try again"
            },
            level = if (createdCount > 0) ConsoleLogLevel.SUCCESS else ConsoleLogLevel.WARNING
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
                statusText = summary
            )
        }
        onAutoStoppedAfterCreation?.invoke(createdCount, summary)
    }

    fun startOneTapAutoCreate(
        runAutomation: Boolean = true,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit,
        onFallbackError: (String) -> Unit
    ) {
        activeSlotOtpCallback = onSlotOtpReceived
        val chosenPair = activeSelectedPanelAndRange()
        if (chosenPair == null) {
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
        val (chosenPanel, chosen) = chosenPair

        when (chosenPanel) {
            1 -> startSmsLyticAutoCreateWithRange(chosen, runAutomation, onSlotSessionReady, onSlotOtpReceived)
            2 -> startCloud2009AutoCreateWithRange(chosen, runAutomation, onSlotSessionReady, onSlotOtpReceived)
            else -> {
                if (!arzenApi.isApiKeyConfigured()) {
                    onFallbackError("ARZEN_SMS_API_KEY missing in Secrets panel")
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
        localStore.saveActiveSelectedRange(0, rangeItem)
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
        localStore.saveActiveSelectedRange(1, rangeItem)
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
        localStore.saveActiveSelectedRange(2, rangeItem)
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
        val item = _rangesState.value.ranges.firstOrNull { it.range == cleanRange }
            ?: FacebookRangeItem(
                range = cleanRange,
                prefix = cleanRange.replace("X", "", ignoreCase = true),
                country = resolvedCountry,
                dial = CountryFlagHelper.dialCodeFor(resolvedCountry, cleanRange),
                count = 1,
                lastAt = System.currentTimeMillis() / 1000L,
                bulk = false,
                isHot = true,
                flagEmoji = CountryFlagHelper.flagFor(resolvedCountry, cleanRange)
            )
        startAutoCreateWithRange(item, runAutomation, onSlotSessionReady, onSlotOtpReceived)
    }

    private fun startMultiAccountBatch(
        rangeItem: FacebookRangeItem,
        sourcePanel: Int,
        runAutomation: Boolean,
        batchCountOverride: Int? = null,
        onSlotSessionReady: (slotIndex: Int, ArzenNumberData, VirtualIdentity, String, Boolean, Boolean) -> Unit,
        onSlotOtpReceived: (slotIndex: Int, otp: String, fullMsg: String, number: ArzenNumberData) -> Unit
    ) {
        otpPollingJob?.cancel()
        batchAllocationComplete = false
        seenOtpKeys.clear()
        resendRequestedAtSec = 0L
        lastAutoSwapMsBySlot.clear()
        lastSwappedNoPlusBySlot.clear()
        checkLoopActiveBySlot.clear()
        lastSelectedRangePanel = sourcePanel.coerceIn(0, 2)
        _selectedPanel.value = sourcePanel.coerceIn(0, 2)
        localStore.saveActiveSelectedRange(sourcePanel.coerceIn(0, 2), rangeItem)
        activeSlotOtpCallback = onSlotOtpReceived

        val batchCount = sanitizeAccountCount(batchCountOverride ?: localStore.batchAccountCount.value)
        activeBatchTargetCount = batchCount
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
                "Creating $batchCount accounts simultaneously • ${rangeItem.flagEmoji} ${rangeItem.range}..."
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
            title = "Start ${batchCount}x Simultaneous Create",
            detail = "Range: ${rangeItem.range} ($resolvedCountry)",
            level = ConsoleLogLevel.INFO
        )

        otpPollingJob = viewModelScope.launch(vmExceptionHandler) {
            try {
                val batchMutex = Mutex()
                val usedBatchNumbers = mutableSetOf<String>()
                val shouldCheckFresh = false

                coroutineScope {
                    (0 until batchCount).map { slotIdx ->
                        async {
                            if (!isActive) return@async
                            if (slotIdx > 0) {
                                delay(slotIdx * 30L)
                            }
                            val slotIdentity = identities[slotIdx]
                            var allocated: ArzenNumberData? = null
                            var lastErr: Throwable? = null
                            var cleanDigits = ""

                            for (dedupAttempt in 0 until 3) {
                                val excludedSnapshot = batchMutex.withLock { usedBatchNumbers.toSet() }
                                val allocResult = allocateDistinctNumberForSlot(
                                    rangeItem = rangeItem,
                                    sourcePanel = sourcePanel,
                                    excludedNumbers = excludedSnapshot,
                                    onAttemptStatus = { status ->
                                        _accountSlots.update { list ->
                                            list.map { s -> if (s.slotIndex == slotIdx) s.copy(statusText = status) else s }
                                        }
                                    }
                                )
                                val candidate = allocResult.getOrNull()
                                lastErr = allocResult.exceptionOrNull()
                                val candidateDigits = candidate?.noPlusNumber?.filter { it.isDigit() }.orEmpty()
                                if (candidate != null && candidateDigits.isNotBlank()) {
                                    val claimed = batchMutex.withLock {
                                        if (candidateDigits !in usedBatchNumbers) {
                                            usedBatchNumbers.add(candidateDigits)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    if (claimed) {
                                        allocated = candidate
                                        cleanDigits = candidateDigits
                                        break
                                    }
                                } else {
                                    break
                                }
                            }

                            if (allocated == null || cleanDigits.isBlank()) {
                                val errMsg = lastErr?.message ?: "Number allocation failed"
                                appendConsoleLog(
                                    slotIndex = slotIdx,
                                    flagEmoji = resolvedFlag,
                                    title = "Account #${slotIdx + 1} Failed • No Number",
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
                                            statusText = "Slot #1 failed to get number",
                                            error = errMsg
                                        )
                                    }
                                }
                                return@async
                            }

                            recordToHistory(allocated, sourcePanel = sourcePanel)

                            val slotCountry = CountryFlagHelper.countryNameFor(
                                allocated.country.ifBlank { rangeItem.country },
                                allocated.noPlusNumber.ifBlank { rangeItem.range }
                            )
                            val slotDial = allocated.dial.takeIf { it.isNotBlank() }?.let {
                                if (it.startsWith("+")) it else "+$it"
                            } ?: CountryFlagHelper.dialCodeFor(slotCountry, allocated.noPlusNumber.ifBlank { rangeItem.range })
                            val slotFlag = CountryFlagHelper.flagFor(slotCountry, slotDial.ifBlank { allocated.noPlusNumber })

                            appendConsoleLog(
                                slotIndex = slotIdx,
                                number = allocated.fullNumber,
                                flagEmoji = slotFlag,
                                title = "Creating Account #${slotIdx + 1} on ${allocated.fullNumber}",
                                detail = "${slotIdentity.fullName} ($slotCountry) • Simultaneous pane #${slotIdx + 1}",
                                level = ConsoleLogLevel.INFO
                            )

                            val effectiveAuto = runAutomation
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
                                            statusText = if (effectiveAuto) "Auto creating..." else "Ready • Manual",
                                            error = null
                                        )
                                    } else s
                                }
                            }

                            if (slotIdx == 0 || _autoCreateState.value.currentNumber == null) {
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
                                        statusText = if (batchCount > 1) {
                                            "Running $batchCount accounts simultaneously..."
                                        } else if (effectiveAuto) {
                                            "Auto-filling ${slotIdentity.fullName}..."
                                        } else {
                                            "Manual mode • ${allocated.fullNumber}"
                                        },
                                        isPollingOtp = true,
                                        error = null
                                    )
                                }
                            }

                            // Immediately launch this slot's WebView & OTP watcher in parallel
                            onSlotSessionReady(slotIdx, allocated, slotIdentity, password, effectiveAuto, shouldCheckFresh)
                            startSlotOtpWatcher(
                                slotIndex = slotIdx,
                                allocated = allocated,
                                sourcePanel = sourcePanel,
                                keepExisting = true,
                                onSlotOtpReceived = onSlotOtpReceived
                            )
                        }
                    }.awaitAll()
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

        for (retryIdx in 0 until 8) {
            when (sourcePanel) {
                1 -> {
                    val res = smsLyticApi.requestNumber(rangeItem.range)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        delay(50L + (retryIdx * 40L).coerceAtMost(200L))
                        continue
                    }
                    val slNum = res.getOrNull() ?: continue
                    val cleanNoPlus = slNum.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 6) {
                        onAttemptStatus("Retrying distinct number (${retryIdx + 1})...")
                        delay(30L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 5) {
                        onAttemptStatus("Skipping used ${slNum.fullNumber}...")
                        delay(30L)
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
                    val res = cloud2009Api.requestNumber(rangeItem.range)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        delay(50L + (retryIdx * 40L).coerceAtMost(200L))
                        continue
                    }
                    val slNum = res.getOrNull() ?: continue
                    val cleanNoPlus = slNum.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 6) {
                        onAttemptStatus("Retrying distinct number (${retryIdx + 1})...")
                        delay(30L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 5) {
                        onAttemptStatus("Skipping used ${slNum.fullNumber}...")
                        delay(30L)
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
                    val res = arzenApi.requestFacebookNumber(rangeItem.range)
                    if (res.isFailure) {
                        lastError = res.exceptionOrNull()
                        delay(50L + (retryIdx * 40L).coerceAtMost(200L))
                        continue
                    }
                    val cand = res.getOrNull() ?: continue
                    val cleanNoPlus = cand.noPlusNumber.filter { it.isDigit() }
                    if (cleanNoPlus in excludedNumbers && retryIdx < 6) {
                        onAttemptStatus("Retrying distinct number (${retryIdx + 1})...")
                        arzenApi.cancelNumber(cand.id)
                        delay(30L)
                        continue
                    }
                    if (freshCheckEnabled && localStore.isNumberKnownUsed(cleanNoPlus) && retryIdx < 5) {
                        onAttemptStatus("Skipping used ${cand.fullNumber}...")
                        arzenApi.cancelNumber(cand.id)
                        delay(30L)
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
            val prevSlotNoPlus = lastSwappedNoPlusBySlot[slotIndex].orEmpty()
            val prevSlotSwapMs = lastAutoSwapMsBySlot[slotIndex] ?: 0L
            if (previousNumber != null &&
                previousNumber.noPlusNumber.isNotBlank() &&
                previousNumber.noPlusNumber == prevSlotNoPlus &&
                now - prevSlotSwapMs < 5000L
            ) {
                return
            }
            val attemptNum = currentSlot?.attemptNumber ?: currentState.attemptNumber
            if (attemptNum >= 15) {
                checkLoopActiveBySlot[slotIndex] = false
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
            lastAutoSwapMsBySlot[slotIndex] = now
            lastSwappedNoPlusBySlot[slotIndex] = previousNumber?.noPlusNumber.orEmpty()
            checkLoopActiveBySlot[slotIndex] = true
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
                    arzenApi.cancelNumber(previousNumber.id)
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
                val shouldCheckFresh = localStore.freshNumberCheckEnabled.value || (checkLoopActiveBySlot[slotIndex] == true)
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

    private fun slotIdxOrDefault(idx: Int): Int = idx.coerceIn(0, 5)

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
                val updated = arzenApi.pollNumberOtp(numberId = allocated.id, waitSeconds = 12).getOrNull()
                if (updated != null) {
                    val extractedOtp = updated.otp.ifBlank {
                        Regex("""\b(\d{4,8})\b""").find(updated.message)?.groupValues?.getOrNull(1).orEmpty()
                    }
                    if (extractedOtp.isNotBlank()) {
                        if (System.currentTimeMillis() >= expMs) break
                        handleIncomingOtpEvent(allocated.noPlusNumber, extractedOtp, updated.message, updated.status)
                        return
                    } else if (updated.status != "pending" && updated.status != "success") {
                        handleIncomingOtpEvent(allocated.noPlusNumber, "", updated.message, updated.status)
                        return
                    }
                }
                delay(150L)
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
                if (updatedSl != null && updatedSl.otp.isNotBlank()) {
                    if (System.currentTimeMillis() >= expMs) break
                    handleIncomingOtpEvent(allocated.noPlusNumber, updatedSl.otp, updatedSl.message, updatedSl.status)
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
        batchAllocationComplete = false
        // Keep OtpWatchService & fallback OTP pollers alive for accounts already created so arriving OTPs still show in ID
        appContext?.let { OtpWatchService.finishCreationKeepWatchers(it) }
        checkLoopActiveBySlot.clear()
        lastSwappedNoPlusBySlot.clear()
        lastAutoSwapMsBySlot.clear()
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

    // =========================================================================
    // E lite AI Assistant & Startup Top-3 Live Console Country Aggregator
    // =========================================================================

    fun setAiSheetOpen(open: Boolean) {
        isAiSheetOpen = open
        if (open) {
            _hasUnreadAiMessage.value = false
        }
    }

    fun markAiChatOpened() {
        isAiSheetOpen = true
        _hasUnreadAiMessage.value = false
    }

    fun runStartupTopRangesBriefingIfNeeded(forceRefresh: Boolean = false) {
        if (!forceRefresh && startupBriefingDone) return
        if (!localStore.isAppActivated.value) return
        startupBriefingDone = true

        viewModelScope.launch(vmExceptionHandler) {
            val s1RangesDeferred = async {
                if (arzenApi.isApiKeyConfigured()) {
                    arzenApi.fetchFacebookRanges().getOrElse { emptyList() }
                } else {
                    emptyList()
                }
            }
            val s2RangesDeferred = async { smsLyticApi.fetchActiveRanges().getOrElse { emptyList() } }
            val s3RangesDeferred = async { cloud2009Api.fetchActiveRanges().getOrElse { emptyList() } }

            val s1ConsoleDeferred = async {
                if (arzenApi.isApiKeyConfigured()) {
                    arzenApi.fetchFacebookConsole(0L).getOrNull()?.hits.orEmpty()
                } else {
                    emptyList()
                }
            }
            val s2ConsoleDeferred = async { smsLyticApi.fetchLiveConsole().getOrNull()?.hits.orEmpty() }
            val s3ConsoleDeferred = async { cloud2009Api.fetchLiveConsole().getOrNull()?.hits.orEmpty() }

            val s1 = s1RangesDeferred.await()
            val s2 = s2RangesDeferred.await()
            val s3 = s3RangesDeferred.await()
            val liveHits = s1ConsoleDeferred.await() + s2ConsoleDeferred.await() + s3ConsoleDeferred.await()

            if (s1.isNotEmpty()) {
                _rangesState.update { it.copy(ranges = sortRangesFreshFirst(s1), isLoading = false, error = null) }
            }
            if (s2.isNotEmpty()) {
                val mappedS2 = sortRangesFreshFirst(
                    s2.map { sl ->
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
                    }
                )
                _smsLyticRangesState.update { it.copy(ranges = mappedS2, isLoading = false, error = null) }
            }
            if (s3.isNotEmpty()) {
                val mappedS3 = sortRangesFreshFirst(
                    s3.map { sl ->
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
                    }
                )
                _cloud2009RangesState.update { it.copy(ranges = mappedS3, isLoading = false, error = null) }
            }
            mergeLiveConsoleHitsIntoRanges(0, liveHits.filter { it.sourcePanel == 0 })
            mergeLiveConsoleHitsIntoRanges(1, liveHits.filter { it.sourcePanel == 1 })
            mergeLiveConsoleHitsIntoRanges(2, liveHits.filter { it.sourcePanel == 2 })

            val top3 = buildTop3LiveRangeInsights(
                liveHits = liveHits,
                s1Ranges = s1,
                s2Ranges = s2,
                s3Ranges = s3
            )

            if (top3.isNotEmpty()) {
                _topThreeRanges.value = top3
                aiRepository.updateTopRangesContext(top3)
                appContext?.let { EliteReminderHelper.showTopRangesNotification(it, top3) }

                val lines = top3.joinToString("\n\n") { r ->
                    "🔹 Top Range for ${r.panelLabel}:\n   • ${r.flagEmoji} ${r.country} (${r.dialCode})\n   • Range: ${r.range}\n   • Code: ${r.codeDigitLabel}"
                }

                val autoMsg = buildString {
                    append("স্বাগতম E lite-এ! Live Console অনুযায়ী Top Range for Source 1, Source 2, Source 3:\n\n")
                    append(lines)
                    append("\n\nযেকোনো রেঞ্জ কার্ডে ট্যাপ করলেই সরাসরি সেই Source ও Range সিলেক্ট হয়ে যাবে, অথবা টুলস সম্পর্কে যেকোনো বিষয় আমাকে প্রশ্ন করতে পারেন।")
                }

                aiMsgSeq += 1L
                val briefingMsg = EliteAiMessage(
                    id = aiMsgSeq,
                    isUser = false,
                    text = autoMsg,
                    isAutoBriefing = true
                )
                _aiMessages.update { current ->
                    if (!forceRefresh && current.any { it.isAutoBriefing }) {
                        current
                    } else if (forceRefresh) {
                        current.filterNot { it.isAutoBriefing } + briefingMsg
                    } else {
                        current + briefingMsg
                    }
                }
                if (!isAiSheetOpen) {
                    _hasUnreadAiMessage.value = true
                }
                aiRepository.seedBriefingToHistory(autoMsg)
            } else if (_aiMessages.value.isEmpty() || forceRefresh) {
                aiMsgSeq += 1L
                val welcomeMsg = EliteAiMessage(
                    id = aiMsgSeq,
                    isUser = false,
                    text = "স্বাগতম E lite AI-এ! এই মুহূর্তে Live Console ট্রাফিক লোড করা যায়নি, তবে আপনি Range বাটন থেকে দেশ সিলেক্ট করতে পারবেন এবং E lite-এর যেকোনো টুলস সম্পর্কে আমাকে প্রশ্ন করতে পারেন।",
                    isAutoBriefing = true
                )
                _aiMessages.update { current ->
                    if (!forceRefresh && current.any { it.isAutoBriefing }) current else current + welcomeMsg
                }
                if (!isAiSheetOpen) {
                    _hasUnreadAiMessage.value = true
                }
            }
        }
    }

    fun sendAiMessage(rawPrompt: String) {
        val cleanPrompt = rawPrompt.trim()
        if (cleanPrompt.isBlank() || _isAiThinking.value) return

        aiChatJob?.cancel()
        aiMsgSeq += 1L
        val userId = aiMsgSeq
        aiMsgSeq += 1L
        val assistantId = aiMsgSeq

        // Strict Privacy Guard: Never answer or disclose anything about activation keys, key approval, or passwords
        if (isRestrictedKeyOrPasswordPrompt(cleanPrompt)) {
            _aiMessages.update { current ->
                current + EliteAiMessage(id = userId, isUser = true, text = cleanPrompt) +
                    EliteAiMessage(
                        id = assistantId,
                        isUser = false,
                        text = KEY_PRIVACY_REFUSAL_MSG,
                        isStreaming = false
                    )
            }
            if (!isAiSheetOpen) {
                _hasUnreadAiMessage.value = true
            }
            return
        }

        _isAiThinking.value = true
        _aiMessages.update { current ->
            current + EliteAiMessage(id = userId, isUser = true, text = cleanPrompt) +
                EliteAiMessage(id = assistantId, isUser = false, text = "", isStreaming = true)
        }

        aiChatJob = viewModelScope.launch(vmExceptionHandler) {
            val acc = StringBuilder()
            aiRepository.streamReply(cleanPrompt)
                .catch { err ->
                    val errText = err.message ?: "E lite AI এই মুহূর্তে উত্তর দিতে পারেনি। অনুগ্রহ করে ইন্টারনেট চেক করে আবার চেষ্টা করুন।"
                    _aiMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantId) {
                                msg.copy(
                                    text = if (acc.isNotEmpty()) acc.toString() else errText,
                                    isStreaming = false,
                                    isError = acc.isEmpty()
                                )
                            } else msg
                        }
                    }
                    _isAiThinking.value = false
                    if (!isAiSheetOpen) {
                        _hasUnreadAiMessage.value = true
                    }
                }
                .collect { chunk ->
                    acc.append(chunk)
                    val snapshot = acc.toString()
                    _aiMessages.update { list ->
                        list.map { msg ->
                            if (msg.id == assistantId) {
                                msg.copy(text = snapshot, isStreaming = true)
                            } else msg
                        }
                    }
                }

            _aiMessages.update { list ->
                list.map { msg ->
                    if (msg.id == assistantId) msg.copy(isStreaming = false) else msg
                }
            }
            _isAiThinking.value = false
            if (!isAiSheetOpen && acc.isNotEmpty()) {
                _hasUnreadAiMessage.value = true
            }
        }
    }

    fun clearAiChat() {
        aiChatJob?.cancel()
        aiRepository.clearHistory()
        _isAiThinking.value = false
        _hasUnreadAiMessage.value = false
        _aiMessages.value = emptyList()
    }

    fun useTopRangeInsight(insight: TopRangeInsight) {
        val item = FacebookRangeItem(
            range = insight.range,
            prefix = insight.range.replace("X", "", ignoreCase = true),
            country = insight.country,
            dial = insight.dialCode,
            count = insight.hitCount,
            lastAt = System.currentTimeMillis() / 1000L,
            bulk = false,
            isHot = insight.isHot,
            flagEmoji = insight.flagEmoji
        )
        selectFacebookRange(insight.sourcePanel, item)
    }

    companion object {
        const val KEY_PRIVACY_REFUSAL_MSG =
            "দুঃখিত, সিকিউরিটি কারণে অ্যাপের Key, Approval বা Password সম্পর্কে কোনো তথ্য AI থেকে শেয়ার করা হয় না। E lite-এর অন্যান্য টুলস (যেমন Range, Live Console, Multi-Account, ID Vault) সম্পর্কে জিজ্ঞেস করুন!"

        private val KEY_PASSWORD_QUERY_REGEX = Regex(
            """(?i)\b(api\s*key|key|keys|approve|approved|approval|password|passwd|passcode|pass|snshakib72327|snshakib|unlock|activation|activate|5\s*-?\s*tap|secret)\b|(?:কী|কি\s*এপ্রুভ|এপ্রুভ|পাসওয়ার্ড|পাসওয়ার্ড|পাসওর্য়াড|লক\s*খুল|চাবি)"""
        )

        private val OTP_CONTEXT_CODE_REGEX = Regex(
            """(?i)(?:FB-|code\s*(?:is|:)?\s*|otp\s*(?:is|:)?\s*|confirm(?:ation)?\s*(?:code)?\s*(?:is|:)?\s*|কোড\s*[:\-]?\s*)(\d{4,8})\b"""
        )
        private val STANDALONE_OTP_REGEX = Regex("""(?<!\+)\b(\d{4,8})\b""")

        fun isRestrictedKeyOrPasswordPrompt(prompt: String): Boolean {
            return KEY_PASSWORD_QUERY_REGEX.containsMatchIn(prompt.trim())
        }

        fun extractOtpCodeLengthFromSms(message: String): Int? {
            if (message.isBlank()) return null
            val contextMatch = OTP_CONTEXT_CODE_REGEX.find(message)?.groupValues?.getOrNull(1)
            if (contextMatch != null && contextMatch.length in 4..8) {
                return contextMatch.length
            }
            val candidate = STANDALONE_OTP_REGEX.findAll(message)
                .map { it.groupValues[1] }
                .firstOrNull { token ->
                    val asInt = token.toIntOrNull() ?: 0
                    token.length in 4..8 && !(token.length == 4 && asInt in 1990..2035)
                }
            return candidate?.length
        }

        fun formatCodeDigitLabel(lengths: Collection<Int>): String {
            val valid = lengths.filter { it in 4..8 }.distinct().sorted()
            if (valid.isEmpty()) return "5-6 digit"
            if (valid.size == 1) return "${valid.first()} digit"
            val minD = valid.first()
            val maxD = valid.last()
            return if (maxD - minD <= 2) {
                "$minD-$maxD digit"
            } else {
                val freq = lengths.filter { it in 4..8 }.groupingBy { it }.eachCount()
                    .entries.sortedByDescending { it.value }.take(2).map { it.key }.sorted()
                if (freq.size == 1) "${freq.first()} digit" else "${freq.first()}-${freq.last()} digit"
            }
        }

        fun buildTop3LiveRangeInsights(
            liveHits: List<LiveConsoleHit>,
            s1Ranges: List<FacebookRangeItem>,
            s2Ranges: List<SmsLyticRangeItem>,
            s3Ranges: List<SmsLyticRangeItem>
        ): List<TopRangeInsight> {
            val results = mutableListOf<TopRangeInsight>()
            val usedCountryKeys = mutableSetOf<String>()

            // 1. For each of the 3 panels (0 = Panel 1, 1 = Panel 2, 2 = Panel 3), pick its best active range & code digit
            for (panelIdx in 0..2) {
                val panelHits = liveHits.filter { it.sourcePanel == panelIdx }
                val panelRangeCandidates = when (panelIdx) {
                    0 -> s1Ranges.map { r ->
                        val hint = r.dial.ifBlank { r.prefix.ifBlank { r.range } }
                        val c = CountryFlagHelper.countryNameFor(r.country, hint)
                        val d = r.dial.ifBlank { CountryFlagHelper.dialCodeFor(c, hint) }
                        Triple(r.range, c, d) to r.count
                    }
                    1 -> s2Ranges.map { r ->
                        val hint = r.dialCode.ifBlank { r.range }
                        val c = CountryFlagHelper.countryNameFor(r.country, hint)
                        val d = r.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, hint) }
                        Triple(r.range, c, d) to r.hits
                    }
                    else -> s3Ranges.map { r ->
                        val hint = r.dialCode.ifBlank { r.range }
                        val c = CountryFlagHelper.countryNameFor(r.country, hint)
                        val d = r.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(c, hint) }
                        Triple(r.range, c, d) to r.hits
                    }
                }

                val panelHitAggs = mutableListOf<TopRangeInsight>()
                if (panelHits.isNotEmpty()) {
                    val hitGroups = panelHits.groupBy {
                        val hint = it.dialCode.ifBlank { it.range }
                        CountryFlagHelper.countryNameFor(it.country, hint).lowercase()
                    }
                    hitGroups.forEach { (countryKey, hits) ->
                        if (countryKey.isBlank()) return@forEach
                        val first = hits.first()
                        val hint = first.dialCode.ifBlank { first.range }
                        val country = CountryFlagHelper.countryNameFor(first.country, hint)
                        val dial = first.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(country, hint) }
                        val flag = CountryFlagHelper.flagFor(country, dial.ifBlank { first.range })
                        val topHitRange = hits
                            .filter { it.range.isNotBlank() }
                            .groupingBy { it.range }
                            .eachCount()
                            .maxByOrNull { it.value }
                            ?.key
                            ?: first.range
                        val totalCount = hits.sumOf { it.hitCount.coerceAtLeast(1) }
                        val codeDigits = hits.mapNotNull { extractOtpCodeLengthFromSms(it.message) }
                        panelHitAggs.add(
                            TopRangeInsight(
                                range = topHitRange,
                                country = country,
                                dialCode = dial,
                                flagEmoji = flag,
                                codeDigitLabel = formatCodeDigitLabel(codeDigits),
                                sourcePanel = panelIdx,
                                hitCount = totalCount,
                                isHot = totalCount >= 2,
                                panelLabel = panelLabelFor(panelIdx)
                            )
                        )
                    }
                }

                val bestHit = panelHitAggs
                    .sortedWith(
                        compareByDescending<TopRangeInsight> { it.hitCount }
                            .thenByDescending { it.isHot }
                            .thenByDescending { it.codeDigitLabel != "5-6 digit" }
                    )
                    .firstOrNull { it.country.lowercase() !in usedCountryKeys }
                    ?: panelHitAggs.firstOrNull()

                if (bestHit != null) {
                    results.add(bestHit)
                    usedCountryKeys.add(bestHit.country.lowercase())
                } else if (panelRangeCandidates.isNotEmpty()) {
                    val sortedRanges = panelRangeCandidates.sortedByDescending { it.second }
                    val chosen = sortedRanges.firstOrNull { it.first.second.lowercase() !in usedCountryKeys }
                        ?: sortedRanges.first()
                    val (range, country, dial) = chosen.first
                    val flag = CountryFlagHelper.flagFor(country, dial.ifBlank { range })
                    val insight = TopRangeInsight(
                        range = range,
                        country = country,
                        dialCode = dial,
                        flagEmoji = flag,
                        codeDigitLabel = "5-6 digit",
                        sourcePanel = panelIdx,
                        hitCount = chosen.second.coerceAtLeast(1),
                        isHot = chosen.second >= 2,
                        panelLabel = panelLabelFor(panelIdx)
                    )
                    results.add(insight)
                    usedCountryKeys.add(country.lowercase())
                }
            }

            // 2. If fewer than 3 panels had available data, fill remaining slots from other active hits/ranges
            if (results.size < 3) {
                val fallbackCandidates = mutableListOf<TopRangeInsight>()
                liveHits.forEach { hit ->
                    val hint = hit.dialCode.ifBlank { hit.range }
                    val country = CountryFlagHelper.countryNameFor(hit.country, hint)
                    val dial = hit.dialCode.ifBlank { CountryFlagHelper.dialCodeFor(country, hint) }
                    val flag = CountryFlagHelper.flagFor(country, dial.ifBlank { hit.range })
                    val digitLengths = listOfNotNull(extractOtpCodeLengthFromSms(hit.message))
                    fallbackCandidates.add(
                        TopRangeInsight(
                            range = hit.range,
                            country = country,
                            dialCode = dial,
                            flagEmoji = flag,
                            codeDigitLabel = formatCodeDigitLabel(digitLengths),
                            sourcePanel = hit.sourcePanel,
                            hitCount = hit.hitCount.coerceAtLeast(1),
                            isHot = hit.hitCount >= 2,
                            panelLabel = panelLabelFor(hit.sourcePanel)
                        )
                    )
                }
                fallbackCandidates
                    .sortedWith(
                        compareByDescending<TopRangeInsight> { it.hitCount }
                            .thenByDescending { it.isHot }
                    )
                    .forEach { cand ->
                        if (results.size < 3 && cand.country.lowercase() !in usedCountryKeys) {
                            results.add(cand)
                            usedCountryKeys.add(cand.country.lowercase())
                        }
                    }
            }

            return results.take(3)
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiChatJob?.cancel()
        otpPollingJob?.cancel()
        slotOtpJobs.values.forEach { it.cancel() }
        consolePollingJob?.cancel()
        smsLyticConsolePollingJob?.cancel()
        cloud2009ConsolePollingJob?.cancel()
    }
}
