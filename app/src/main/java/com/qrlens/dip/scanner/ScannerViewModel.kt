package com.qrlens.dip.scanner

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.camera.CameraDiagnosticsSnapshot
import com.qrlens.dip.camera.ScannerFeedbackManager
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.navigation.AppDestination
import com.qrlens.dip.navigation.MultiScanCodeArg
import com.qrlens.dip.settings.ClipboardPrivacyModeOption
import com.qrlens.dip.settings.ScannerScanMode
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.UserPreferences
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BatchScanItem(
    val id: String,
    val rawValue: String,
    val format: BarcodeFormatType,
    val contentType: ContentType,
    val displayTitle: String,
    val detectedAtMillis: Long,
    val selected: Boolean = true,
    val note: String = "",
    val scanAngleDeg: Int = 0,
    val confidenceScore: Float = 1.0f,
    val scanLatencyMs: Long = 0L
)

data class ContinuousScanEntry(
    val recordId: Long,
    val rawValue: String,
    val format: BarcodeFormatType,
    val displayTitle: String,
    val timestampMillis: Long,
    val latencyMs: Long
)

data class ScannerUiState(
    val isScanningActive: Boolean = true,
    val isPausedByResult: Boolean = false,
    val torchEnabled: Boolean = false,
    val autoFlashActive: Boolean = false,
    val lowLightSuggestionVisible: Boolean = false,
    val useFrontCamera: Boolean = false,
    val hasFlash: Boolean = true,
    val hasCameraSwitch: Boolean = true,
    val zoomRatio: Float = 1.0f,
    val minZoom: Float = 1.0f,
    val maxZoom: Float = 5.0f,
    val opticalZoomMax: Float = 1.0f,
    val zoomDialExpanded: Boolean = false,
    val precisionZoomActive: Boolean = false,
    val exposureIndex: Int = 0,
    val minExposure: Int = 0,
    val maxExposure: Int = 0,
    val showControlsTray: Boolean = false,
    val lastScanLatencyMs: Long? = null,
    val statusMessage: String = "Point camera at a QR or barcode",
    val cameraError: String? = null,
    val diagnostics: CameraDiagnosticsSnapshot = CameraDiagnosticsSnapshot(),
    val distanceHint: DistanceGuidanceHint = DistanceGuidanceHint.NONE,
    val confirmationProgress: Float = 0f,
    val detectedHighlights: List<DetectedBarcode> = emptyList(),
    val lockingHighlight: DetectedBarcode? = null,
    val continuousRecentScans: List<ContinuousScanEntry> = emptyList(),
    val lastContinuousBanner: String? = null,
    val batchModeEnabled: Boolean = false,
    val activeBatchSessionName: String = "",
    val activeBatchSessionNotes: String = "",
    val batchItems: List<BatchScanItem> = emptyList(),
    val imageScanLoading: Boolean = false,
    val imageScanUri: Uri? = null,
    val imagePreviewBitmap: Bitmap? = null,
    val imageCropPreset: ImageCropPreset = ImageCropPreset.FULL,
    val imageRotationDegrees: Int = 0,
    val imageDetectedCodes: List<DetectedBarcode> = emptyList(),
    val imageScanError: String? = null,
    val pendingSharedUris: List<Uri> = emptyList()
)

sealed interface ScannerEvent {
    data class OpenScanResult(
        val recordId: Long,
        val rawValue: String,
        val formatName: String,
        val timestampMillis: Long,
        val multiCodesJson: String = "",
        val scanLatencyMs: Long = 0L
    ) : ScannerEvent
}

class ScannerViewModel(
    private val scannerEngine: BarcodeScannerEngine,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val feedbackManager: ScannerFeedbackManager,
    private val appContext: Context? = null
) : ViewModel() {

    val scannerEngineRef: BarcodeScannerEngine
        get() = scannerEngine

    val preferences: StateFlow<UserPreferences> = settingsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsRepository.currentSnapshot
    )

    private val _uiState = MutableStateFlow(
        settingsRepository.currentSnapshot.let { prefs ->
            ScannerUiState(
                torchEnabled = prefs.defaultFlashlightOn,
                useFrontCamera = if (prefs.rememberLastCameraSide) prefs.lastUsedFrontCamera else false,
                zoomRatio = prefs.defaultZoomRatio,
                zoomDialExpanded = prefs.zoomDialExpandedDefault,
                precisionZoomActive = prefs.precisionZoomDefault,
                exposureIndex = prefs.defaultExposureIndex,
                showControlsTray = prefs.startWithControlsOpen,
                isScanningActive = prefs.autoScan
            )
        }
    )
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ScannerEvent>()
    val events = _events.asSharedFlow()

    private var lastDetectedValue: String? = null
    private var lastDetectedTimeMs: Long = 0L

    // Detection stabilization (#9) & confirmation dwell delay (#10)
    private var candidateKey: String? = null
    private var candidateHitCount: Int = 0
    private var candidateFirstSeenElapsedMs: Long = 0L
    private var candidateLastSeenElapsedMs: Long = 0L

    // Auto-zoom (#7-#8) & Auto-flashlight (#28-#29) + low-light torch suggestion tracking
    private var lastAutoZoomBumpElapsedMs: Long = 0L
    private var darkFramesCount: Int = 0
    private var brightFramesCount: Int = 0
    private var manualTorchOverride: Boolean = false
    private var lastNonEmptyHighlightMs: Long = 0L
    private var clipboardClearJob: Job? = null
    private var continuousBannerJob: Job? = null
    private var pendingLockSequenceJob: Job? = null

    fun onLiveFrameAnalyzed(result: FrameAnalysisResult, snapshot: CameraDiagnosticsSnapshot) {
        val prefs = preferences.value
        val state = _uiState.value

        var nextTorch = state.torchEnabled
        var nextAutoFlash = state.autoFlashActive
        var suggestLowLight = false

        val isDark = result.averageLuma < prefs.lowLightThreshold
        val isBright = result.averageLuma > prefs.lowLightThreshold + 28
        if (isDark) {
            darkFramesCount++
            brightFramesCount = 0
        } else if (isBright) {
            brightFramesCount++
            darkFramesCount = 0
        } else {
            darkFramesCount = 0
            brightFramesCount = 0
        }

        if (prefs.autoFlashlightMode && !manualTorchOverride && state.hasFlash && !state.useFrontCamera && state.isScanningActive) {
            if (darkFramesCount >= 3 && !state.torchEnabled) {
                nextTorch = true
                nextAutoFlash = true
            } else if (brightFramesCount >= 5 && state.autoFlashActive) {
                nextTorch = false
                nextAutoFlash = false
            }
        } else if (prefs.lowLightTorchSuggestion &&
            !prefs.autoFlashlightMode &&
            state.hasFlash &&
            !state.useFrontCamera &&
            !state.torchEnabled &&
            state.isScanningActive &&
            darkFramesCount >= 4
        ) {
            suggestLowLight = true
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        var nextZoom = state.zoomRatio
        val thresholdFraction = prefs.autoZoomThresholdPercent / 100f
        if (thresholdFraction > 0f &&
            result.maxCodeFillFraction > 0f &&
            result.maxCodeFillFraction < thresholdFraction &&
            (nowElapsed - lastAutoZoomBumpElapsedMs) > 480L
        ) {
            val targetMax = minOf(prefs.maxAutoZoom, state.maxZoom)
            if (state.zoomRatio < targetMax) {
                nextZoom = (state.zoomRatio + 0.45f).coerceAtMost(targetMax)
                lastAutoZoomBumpElapsedMs = nowElapsed
            }
        }

        val hint = if (prefs.scanDistanceGuidance) result.distanceHint else DistanceGuidanceHint.NONE
        val updatedHighlights = if (result.codes.isNotEmpty()) {
            lastNonEmptyHighlightMs = nowElapsed
            result.codes
        } else if (nowElapsed - lastNonEmptyHighlightMs > 320L && state.lockingHighlight == null) {
            emptyList()
        } else {
            state.detectedHighlights
        }

        _uiState.update {
            it.copy(
                diagnostics = snapshot,
                distanceHint = hint,
                torchEnabled = nextTorch,
                autoFlashActive = nextAutoFlash,
                lowLightSuggestionVisible = suggestLowLight,
                zoomRatio = nextZoom,
                detectedHighlights = updatedHighlights,
                confirmationProgress = if (result.codes.isEmpty()) 0f else it.confirmationProgress
            )
        }

        if (result.codes.isEmpty()) {
            if (nowElapsed - candidateLastSeenElapsedMs > 650L) {
                resetCandidate()
            }
            return
        }

        onLiveBarcodesDetected(result.codes)
    }

    fun onLiveBarcodesDetected(detected: List<DetectedBarcode>) {
        val state = _uiState.value
        val prefs = preferences.value
        if (!state.isScanningActive || state.isPausedByResult || detected.isEmpty()) return

        val primary = detected.first()
        val nowElapsed = SystemClock.elapsedRealtime()
        val key = "${primary.format.name}:${primary.rawValue}"

        if (candidateKey != key || (nowElapsed - candidateLastSeenElapsedMs) > 1200L) {
            candidateKey = key
            candidateHitCount = 1
            candidateFirstSeenElapsedMs = nowElapsed
            candidateLastSeenElapsedMs = nowElapsed
        } else {
            candidateHitCount++
            candidateLastSeenElapsedMs = nowElapsed
        }

        if (prefs.scanStabilization && candidateHitCount < 2) {
            _uiState.update { it.copy(confirmationProgress = 0.25f, detectedHighlights = detected) }
            return
        }

        if (prefs.detectionDelayMs > 0) {
            val elapsed = nowElapsed - candidateFirstSeenElapsedMs
            val progress = (elapsed.toFloat() / prefs.detectionDelayMs.toFloat()).coerceIn(0.1f, 1f)
            if (elapsed < prefs.detectionDelayMs) {
                _uiState.update { it.copy(confirmationProgress = progress, detectedHighlights = detected) }
                return
            }
        }

        resetCandidate()

        val now = System.currentTimeMillis()
        val cooldownMs = prefs.duplicateCooldownSeconds * 1000L
        if (primary.rawValue == lastDetectedValue && (now - lastDetectedTimeMs) < cooldownMs) {
            return
        }

        lastDetectedValue = primary.rawValue
        lastDetectedTimeMs = now

        feedbackManager.triggerFeedback(
            vibrate = prefs.vibrateOnScan,
            beep = prefs.beepOnScan,
            hapticIntensity = prefs.hapticIntensity,
            hapticPattern = prefs.hapticPattern
        )

        // Batch Scan Mode (#41-#45): queue and stay in camera
        if (state.batchModeEnabled) {
            val alreadyInBatch = state.batchItems.any {
                it.rawValue == primary.rawValue && it.format == primary.format
            }
            if (prefs.batchDeduplicate && alreadyInBatch) {
                _uiState.update {
                    it.copy(
                        lastScanLatencyMs = primary.latencyMs,
                        confirmationProgress = 0f,
                        detectedHighlights = detected,
                        statusMessage = "Already queued in batch (${it.batchItems.size})"
                    )
                }
                return
            }
            val newItem = BatchScanItem(
                id = "${now}_${primary.rawValue.hashCode()}",
                rawValue = primary.rawValue,
                format = primary.format,
                contentType = primary.contentType,
                displayTitle = primary.displayTitle,
                detectedAtMillis = now,
                scanAngleDeg = primary.orientationDegrees,
                confidenceScore = primary.confidenceScore,
                scanLatencyMs = primary.latencyMs
            )
            _uiState.update {
                val updated = listOf(newItem) + it.batchItems
                it.copy(
                    batchItems = updated,
                    lastScanLatencyMs = primary.latencyMs,
                    confirmationProgress = 0f,
                    detectedHighlights = detected,
                    statusMessage = "Queued ${primary.displayTitle} (${updated.size} total)"
                )
            }
            return
        }

        handleAutoClipboard(primary.rawValue, primary.contentType, prefs)

        // Continuous Scan Mode (v1.2-dev): record + show live toast strip + keep camera active
        if (prefs.continuousScanMode) {
            viewModelScope.launch {
                val shouldSave = !prefs.privateScanningMode &&
                    prefs.saveScanHistory &&
                    primary.contentType !in prefs.excludedSensitiveTypes
                val recordId = if (shouldSave) {
                    val id = historyRepository.recordScan(
                        rawValue = primary.rawValue,
                        format = primary.format,
                        timestampMillis = now,
                        scanAngleDeg = primary.orientationDegrees,
                        confidenceScore = primary.confidenceScore,
                        scanLatencyMs = primary.latencyMs
                    )
                    historyRepository.enforceRetentionAndLimit(prefs.historyRetentionDays, prefs.historyMaxItems)
                    id
                } else {
                    -1L
                }
                val entry = ContinuousScanEntry(
                    recordId = recordId,
                    rawValue = primary.rawValue,
                    format = primary.format,
                    displayTitle = primary.displayTitle,
                    timestampMillis = now,
                    latencyMs = primary.latencyMs
                )
                _uiState.update {
                    it.copy(
                        lastScanLatencyMs = primary.latencyMs,
                        confirmationProgress = 0f,
                        detectedHighlights = detected,
                        continuousRecentScans = (listOf(entry) + it.continuousRecentScans).take(12),
                        lastContinuousBanner = "${primary.displayTitle} (${primary.format.displayName}) • ${primary.latencyMs}ms",
                        statusMessage = "Continuous • ${it.continuousRecentScans.size + 1} captured"
                    )
                }
                continuousBannerJob?.cancel()
                continuousBannerJob = viewModelScope.launch {
                    delay(2600L)
                    _uiState.update { it.copy(lastContinuousBanner = null) }
                }
            }
            return
        }

        // Single-Result 5-Step Detection Sequence:
        // 1) Pause scanner & display target lock bounding-box highlight
        // 2) Record scan telemetry into SQLite
        // 3) Brief crisp lock-in confirmation (~150ms when animated)
        // 4) Navigate cleanly to ScanResultScreen
        val multiJson = if (detected.size > 1) {
            AppDestination.encodeMultiCodesJson(detected.map { MultiScanCodeArg(it.rawValue, it.format.name) })
        } else {
            ""
        }

        _uiState.update {
            it.copy(
                isScanningActive = false,
                isPausedByResult = true,
                lastScanLatencyMs = primary.latencyMs,
                confirmationProgress = 1f,
                detectedHighlights = detected,
                lockingHighlight = primary,
                statusMessage = "Locked ${primary.format.displayName} (${primary.latencyMs}ms)"
            )
        }

        pendingLockSequenceJob?.cancel()
        pendingLockSequenceJob = viewModelScope.launch {
            val shouldSave = !prefs.privateScanningMode &&
                prefs.saveScanHistory &&
                primary.contentType !in prefs.excludedSensitiveTypes
            val recordId = if (shouldSave) {
                val id = historyRepository.recordScan(
                    rawValue = primary.rawValue,
                    format = primary.format,
                    timestampMillis = now,
                    scanAngleDeg = primary.orientationDegrees,
                    confidenceScore = primary.confidenceScore,
                    scanLatencyMs = primary.latencyMs
                )
                historyRepository.enforceRetentionAndLimit(prefs.historyRetentionDays, prefs.historyMaxItems)
                id
            } else {
                -1L
            }

            if (!prefs.reducedMotion && prefs.scannerAnimationEnabled) {
                delay(150L)
            }

            _uiState.update {
                it.copy(
                    lockingHighlight = null,
                    confirmationProgress = 0f
                )
            }

            _events.emit(
                ScannerEvent.OpenScanResult(
                    recordId = recordId,
                    rawValue = primary.rawValue,
                    formatName = primary.format.name,
                    timestampMillis = now,
                    multiCodesJson = multiJson,
                    scanLatencyMs = primary.latencyMs
                )
            )
        }
    }

    fun openContinuousEntry(entry: ContinuousScanEntry) {
        pauseScanning()
        viewModelScope.launch {
            _events.emit(
                ScannerEvent.OpenScanResult(
                    recordId = entry.recordId,
                    rawValue = entry.rawValue,
                    formatName = entry.format.name,
                    timestampMillis = entry.timestampMillis,
                    multiCodesJson = "",
                    scanLatencyMs = entry.latencyMs
                )
            )
        }
    }

    fun setScanMode(mode: ScannerScanMode) {
        viewModelScope.launch {
            settingsRepository.setScanMode(mode)
        }
    }

    fun toggleContinuousScanMode() {
        val next = !preferences.value.continuousScanMode
        viewModelScope.launch {
            settingsRepository.setContinuousScanMode(next)
        }
    }

    fun toggleEnhanced360Mode() {
        val next = !preferences.value.enhanced360Mode
        viewModelScope.launch {
            settingsRepository.setEnhanced360Mode(next)
        }
    }

    fun setQuickFocusLock(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setFocusLockEnabled(enabled)
        }
    }

    fun setZoomDialExpanded(expanded: Boolean) {
        _uiState.update { it.copy(zoomDialExpanded = expanded) }
    }

    fun togglePrecisionZoom() {
        _uiState.update { it.copy(precisionZoomActive = !it.precisionZoomActive) }
    }

    fun updateOpticalZoomMax(opticalMax: Float) {
        _uiState.update {
            it.copy(opticalZoomMax = opticalMax.coerceIn(it.minZoom, it.maxZoom))
        }
    }

    private fun handleAutoClipboard(rawValue: String, contentType: ContentType, prefs: UserPreferences) {
        val ctx = appContext ?: return
        if (prefs.clipboardPrivacyMode == ClipboardPrivacyModeOption.MANUAL_ONLY) return
        val isSensitive = contentType in ScanRecordEntity.SENSITIVE_TYPES
        if (prefs.clipboardPrivacyMode == ClipboardPrivacyModeOption.AUTO_COPY_SAFE && isSensitive) return

        val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val clip = ClipData.newPlainText("QRLens Scan", rawValue).apply {
            if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)

        if (prefs.clipboardAutoClearSeconds > 0) {
            clipboardClearJob?.cancel()
            clipboardClearJob = viewModelScope.launch {
                delay(prefs.clipboardAutoClearSeconds * 1000L)
                runCatching {
                    val currentText = clipboard.primaryClip?.getItemAt(0)?.text?.toString()
                    if (currentText == rawValue) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            clipboard.clearPrimaryClip()
                        } else {
                            clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
                        }
                    }
                }
            }
        }
    }

    private fun resetCandidate() {
        candidateKey = null
        candidateHitCount = 0
        candidateFirstSeenElapsedMs = 0L
        candidateLastSeenElapsedMs = 0L
    }

    fun toggleScanningPauseResume() {
        val active = _uiState.value.isScanningActive
        if (active) pauseScanning() else resumeScanning()
    }

    fun resumeScanning() {
        pendingLockSequenceJob?.cancel()
        resetCandidate()
        _uiState.update {
            it.copy(
                isScanningActive = true,
                isPausedByResult = false,
                cameraError = null,
                confirmationProgress = 0f,
                lockingHighlight = null,
                detectedHighlights = emptyList(),
                statusMessage = when {
                    it.batchModeEnabled -> "Batch Mode active (${it.batchItems.size} queued)"
                    preferences.value.continuousScanMode -> "Continuous Scan active"
                    else -> "Point camera at a QR or barcode"
                }
            )
        }
    }

    fun onReturnToScanner() {
        pendingLockSequenceJob?.cancel()
        manualTorchOverride = false
        val prefs = preferences.value
        val auto = prefs.autoScan
        _uiState.update {
            it.copy(
                isScanningActive = auto,
                isPausedByResult = !auto,
                confirmationProgress = 0f,
                lockingHighlight = null,
                detectedHighlights = emptyList(),
                exposureIndex = if (it.exposureIndex == 0 && prefs.defaultExposureIndex != 0) {
                    prefs.defaultExposureIndex.coerceIn(it.minExposure, it.maxExposure)
                } else {
                    it.exposureIndex
                },
                statusMessage = when {
                    !auto -> "Scanner paused"
                    it.batchModeEnabled -> "Batch Mode active (${it.batchItems.size} queued)"
                    prefs.continuousScanMode -> "Continuous Scan active"
                    else -> "Point camera at a QR or barcode"
                }
            )
        }
    }

    fun pauseScanning() {
        pendingLockSequenceJob?.cancel()
        resetCandidate()
        _uiState.update {
            it.copy(
                isScanningActive = false,
                isPausedByResult = true,
                confirmationProgress = 0f,
                lockingHighlight = null,
                detectedHighlights = emptyList(),
                statusMessage = "Scanner paused"
            )
        }
    }

    fun toggleTorch() {
        manualTorchOverride = true
        _uiState.update {
            it.copy(
                torchEnabled = !it.torchEnabled,
                autoFlashActive = false,
                lowLightSuggestionVisible = false
            )
        }
    }

    fun toggleCamera() {
        manualTorchOverride = false
        val nextFront = !_uiState.value.useFrontCamera
        _uiState.update {
            it.copy(
                useFrontCamera = nextFront,
                torchEnabled = false,
                autoFlashActive = false,
                lowLightSuggestionVisible = false,
                exposureIndex = preferences.value.defaultExposureIndex
            )
        }
        if (preferences.value.rememberLastCameraSide) {
            viewModelScope.launch {
                settingsRepository.setLastUsedFrontCamera(nextFront)
            }
        }
    }

    fun setZoomRatio(zoom: Float) {
        _uiState.update {
            it.copy(zoomRatio = zoom.coerceIn(it.minZoom, it.maxZoom))
        }
    }

    fun setExposureIndex(index: Int) {
        _uiState.update {
            it.copy(exposureIndex = index.coerceIn(it.minExposure, it.maxExposure))
        }
    }

    fun toggleDoubleTapZoom() {
        val s = _uiState.value
        val oneX = 1.0f.coerceIn(s.minZoom, s.maxZoom)
        val target = if (s.zoomRatio > oneX + 0.3f) oneX else 2.0f.coerceAtMost(s.maxZoom)
        _uiState.update { it.copy(zoomRatio = target) }
    }

    fun setControlsTrayVisible(visible: Boolean) {
        _uiState.update { it.copy(showControlsTray = visible) }
    }

    fun updateScanRegion(scale: Float, offsetX: Float, offsetY: Float) {
        viewModelScope.launch {
            settingsRepository.setScanRegionGeometry(scale, offsetX, offsetY)
        }
    }

    fun toggleBatchMode() {
        _uiState.update { state ->
            val next = !state.batchModeEnabled
            state.copy(
                batchModeEnabled = next,
                statusMessage = if (next) {
                    "Batch Mode active (${state.batchItems.size} queued)"
                } else {
                    "Point camera at a QR or barcode"
                }
            )
        }
    }

    fun updateBatchSessionDetails(name: String, notes: String) {
        _uiState.update { it.copy(activeBatchSessionName = name, activeBatchSessionNotes = notes) }
    }

    fun setBatchDeduplicate(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setBatchDeduplicate(enabled) }
    }

    fun toggleBatchItemSelected(id: String) {
        _uiState.update { state ->
            state.copy(
                batchItems = state.batchItems.map { item ->
                    if (item.id == id) item.copy(selected = !item.selected) else item
                }
            )
        }
    }

    fun updateBatchItemNote(id: String, note: String) {
        _uiState.update { state ->
            state.copy(
                batchItems = state.batchItems.map { item ->
                    if (item.id == id) item.copy(note = note) else item
                }
            )
        }
    }

    fun removeBatchItem(id: String) {
        _uiState.update { state ->
            state.copy(batchItems = state.batchItems.filterNot { it.id == id })
        }
    }

    fun clearBatchItems() {
        _uiState.update { it.copy(batchItems = emptyList()) }
    }

    fun saveBatchToHistory() {
        val state = _uiState.value
        val prefs = preferences.value
        if (prefs.privateScanningMode) {
            _uiState.update { it.copy(statusMessage = "Private Mode active — batch not saved") }
            return
        }
        val selected = state.batchItems.filter { it.selected }
        if (selected.isEmpty()) return

        val sessionTitle = state.activeBatchSessionName.trim().ifBlank {
            "Batch ${java.text.SimpleDateFormat("MMM d HH:mm", java.util.Locale.US).format(java.util.Date())}"
        }
        val sessionNotes = state.activeBatchSessionNotes.trim()

        viewModelScope.launch {
            val sessionId = historyRepository.createBatchSession(sessionTitle, sessionNotes)
            var savedCount = 0
            for (item in selected) {
                if (item.contentType in prefs.excludedSensitiveTypes) continue
                historyRepository.recordScan(
                    rawValue = item.rawValue,
                    format = item.format,
                    timestampMillis = item.detectedAtMillis,
                    sessionId = sessionId,
                    sessionName = sessionTitle,
                    note = item.note,
                    scanAngleDeg = item.scanAngleDeg,
                    confidenceScore = item.confidenceScore,
                    scanLatencyMs = item.scanLatencyMs
                )
                savedCount++
            }
            historyRepository.enforceRetentionAndLimit(prefs.historyRetentionDays, prefs.historyMaxItems)
            _uiState.update {
                it.copy(
                    batchItems = it.batchItems.filterNot { item -> item.selected },
                    activeBatchSessionName = "",
                    activeBatchSessionNotes = "",
                    statusMessage = "Saved $savedCount item(s) to '$sessionTitle'"
                )
            }
        }
    }

    fun updateZoomRange(minZoom: Float, maxZoom: Float) {
        _uiState.update {
            it.copy(
                minZoom = minZoom,
                maxZoom = maxZoom,
                zoomRatio = it.zoomRatio.coerceIn(minZoom, maxZoom)
            )
        }
    }

    fun updateExposureRange(minExposure: Int, maxExposure: Int) {
        _uiState.update {
            val desired = if (it.exposureIndex == 0 && preferences.value.defaultExposureIndex != 0) {
                preferences.value.defaultExposureIndex
            } else {
                it.exposureIndex
            }
            it.copy(
                minExposure = minExposure,
                maxExposure = maxExposure,
                exposureIndex = desired.coerceIn(minExposure, maxExposure)
            )
        }
    }

    fun updateCapabilities(hasFlash: Boolean, hasCameraSwitch: Boolean) {
        _uiState.update {
            it.copy(hasFlash = hasFlash, hasCameraSwitch = hasCameraSwitch)
        }
    }

    fun setCameraError(message: String) {
        _uiState.update {
            it.copy(cameraError = message, isScanningActive = false)
        }
    }

    fun enqueueSharedImageUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update {
            it.copy(
                pendingSharedUris = uris,
                imageCropPreset = ImageCropPreset.FULL,
                imageRotationDegrees = 0
            )
        }
        scanSelectedImage(context, uris.first(), autoOpenSingle = false)
    }

    fun scanImageFromClipboard(context: Context) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            for (i in 0 until clip.itemCount) {
                val uri = clip.getItemAt(i).uri
                if (uri != null) {
                    scanSelectedImage(context, uri, autoOpenSingle = false)
                    return
                }
            }
        }
        _uiState.update {
            it.copy(
                imageScanError = "No image URI found in clipboard. Copy a photo/screenshot or share an image to QRLens."
            )
        }
    }

    fun rotateImage90(context: Context) {
        val uri = _uiState.value.imageScanUri ?: return
        val nextRot = (_uiState.value.imageRotationDegrees + 90) % 360
        _uiState.update { it.copy(imageRotationDegrees = nextRot) }
        scanSelectedImage(context, uri, autoOpenSingle = false)
    }

    fun setCropPreset(context: Context, preset: ImageCropPreset) {
        _uiState.update { it.copy(imageCropPreset = preset) }
        val uri = _uiState.value.imageScanUri ?: return
        scanSelectedImage(context, uri, autoOpenSingle = false)
    }

    fun scanSelectedImage(
        context: Context,
        uri: Uri,
        autoOpenSingle: Boolean = true
    ) {
        val state = _uiState.value
        val resetTransform = state.imageScanUri != uri
        val rotation = if (resetTransform) 0 else state.imageRotationDegrees
        val preset = if (resetTransform) ImageCropPreset.FULL else state.imageCropPreset

        _uiState.update {
            it.copy(
                imageScanLoading = true,
                imageScanUri = uri,
                imageCropPreset = preset,
                imageRotationDegrees = rotation,
                imageDetectedCodes = emptyList(),
                imageScanError = null
            )
        }
        viewModelScope.launch {
            val prefs = preferences.value
            val result = scannerEngine.scanImageUri(
                context = context,
                uri = uri,
                enabledFormats = prefs.enabledFormats,
                rotationDegrees = rotation,
                cropPreset = preset,
                decoderMode = prefs.decoderMode,
                decoderFallbackEnabled = prefs.decoderFallbackEnabled,
                sensitivity = prefs.scanSensitivity,
                scanMode = prefs.scanMode,
                enhanced360Mode = true
            )
            result.onSuccess { scanResult ->
                val codes = scanResult.codes
                _uiState.update {
                    it.copy(
                        imageScanLoading = false,
                        imagePreviewBitmap = scanResult.previewBitmap,
                        imageDetectedCodes = codes,
                        imageScanError = if (codes.isEmpty()) {
                            "No readable QR code or barcode was found. Try rotating 90° or switching the crop preset."
                        } else {
                            null
                        }
                    )
                }
                if (codes.size == 1 && autoOpenSingle) {
                    selectImageDetectedBarcode(codes.first())
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        imageScanLoading = false,
                        imageScanError = err.localizedMessage ?: "Could not read the selected image file."
                    )
                }
            }
        }
    }

    fun selectImageDetectedBarcode(barcode: DetectedBarcode) {
        val prefs = preferences.value
        feedbackManager.triggerFeedback(
            vibrate = prefs.vibrateOnScan,
            beep = prefs.beepOnScan,
            hapticIntensity = prefs.hapticIntensity,
            hapticPattern = prefs.hapticPattern
        )
        handleAutoClipboard(barcode.rawValue, barcode.contentType, prefs)

        val now = System.currentTimeMillis()
        val allCodes = _uiState.value.imageDetectedCodes
        val multiJson = if (allCodes.size > 1) {
            AppDestination.encodeMultiCodesJson(allCodes.map { MultiScanCodeArg(it.rawValue, it.format.name) })
        } else {
            ""
        }
        viewModelScope.launch {
            val shouldSave = !prefs.privateScanningMode &&
                prefs.saveScanHistory &&
                barcode.contentType !in prefs.excludedSensitiveTypes
            val recordId = if (shouldSave) {
                val id = historyRepository.recordScan(
                    rawValue = barcode.rawValue,
                    format = barcode.format,
                    timestampMillis = now,
                    scanAngleDeg = barcode.orientationDegrees,
                    confidenceScore = barcode.confidenceScore,
                    scanLatencyMs = barcode.latencyMs
                )
                historyRepository.enforceRetentionAndLimit(prefs.historyRetentionDays, prefs.historyMaxItems)
                id
            } else {
                -1L
            }
            _events.emit(
                ScannerEvent.OpenScanResult(
                    recordId = recordId,
                    rawValue = barcode.rawValue,
                    formatName = barcode.format.name,
                    timestampMillis = now,
                    multiCodesJson = multiJson,
                    scanLatencyMs = barcode.latencyMs
                )
            )
        }
    }

    fun clearImageScanState() {
        _uiState.update {
            it.copy(
                imageScanLoading = false,
                imageScanUri = null,
                imagePreviewBitmap = null,
                imageCropPreset = ImageCropPreset.FULL,
                imageRotationDegrees = 0,
                imageDetectedCodes = emptyList(),
                imageScanError = null,
                pendingSharedUris = emptyList()
            )
        }
    }

    class Factory(
        private val scannerEngine: BarcodeScannerEngine,
        private val historyRepository: HistoryRepository,
        private val settingsRepository: SettingsRepository,
        private val feedbackManager: ScannerFeedbackManager,
        private val appContext: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ScannerViewModel(scannerEngine, historyRepository, settingsRepository, feedbackManager, appContext) as T
    }
}
