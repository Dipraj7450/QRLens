package com.qrlens.dip.settings

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.QRLensApplication
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.data.StorageStats
import com.qrlens.dip.generator.GeneratedCodeRepository
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.history.BackupRestoreSummary
import com.qrlens.dip.history.HistoryBackupManager
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.navigation.PrimaryDockTab
import com.qrlens.dip.search.SearchEngineEntity
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.security.BatchCheckpointStore
import com.qrlens.dip.security.DiagnosticsReportBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.FileOutputStream

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val searchEngineRepository: SearchEngineRepository,
    private val historyRepository: HistoryRepository,
    private val generatedCodeRepository: GeneratedCodeRepository? = null,
    private val sqliteHelper: QRLensSqliteHelper? = null,
    private val historyBackupManager: HistoryBackupManager? = null,
    private val appContext: Context? = null
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = settingsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = settingsRepository.currentSnapshot
    )

    val searchEngines: StateFlow<List<SearchEngineEntity>> = searchEngineRepository.searchEngines.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _hasDefaultLogo = MutableStateFlow(settingsRepository.hasDefaultLogoFile())
    val hasDefaultLogo: StateFlow<Boolean> = _hasDefaultLogo.asStateFlow()

    init {
        refreshStorageStats()
    }

    private fun resolveContainer(context: Context? = appContext) =
        (context?.applicationContext as? QRLensApplication)?.container

    fun refreshStorageStats() = viewModelScope.launch {
        _storageStats.value = historyRepository.measureStorageStats()
        _hasDefaultLogo.value = settingsRepository.hasDefaultLogoFile()
    }

    fun clearTempCacheAndOptimize(onDone: (Long) -> Unit = {}) = viewModelScope.launch {
        val cleared = historyRepository.clearTempCacheAndCompact()
        _storageStats.value = historyRepository.measureStorageStats()
        onDone(cleared)
    }

    // Core setters
    fun toggleFormat(format: BarcodeFormatType, enabled: Boolean) = viewModelScope.launch {
        settingsRepository.toggleFormat(format, enabled)
    }
    fun setAllFormatsEnabled(enabled: Boolean) = viewModelScope.launch {
        settingsRepository.setAllFormatsEnabled(enabled)
    }
    fun setWelcomeCompleted(completed: Boolean) = viewModelScope.launch { settingsRepository.setWelcomeCompleted(completed) }
    fun setReducedMotion(value: Boolean) = viewModelScope.launch { settingsRepository.setReducedMotion(value) }
    fun setScannerAnimationEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setScannerAnimationEnabled(value) }
    fun setAutoScan(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoScan(value) }
    fun setDuplicateCooldown(seconds: Int) = viewModelScope.launch { settingsRepository.setDuplicateCooldown(seconds) }
    fun setDefaultFlashlight(value: Boolean) = viewModelScope.launch { settingsRepository.setDefaultFlashlight(value) }
    fun setVibrateOnScan(value: Boolean) = viewModelScope.launch { settingsRepository.setVibrateOnScan(value) }
    fun setHapticIntensity(intensity: HapticIntensityOption) = viewModelScope.launch { settingsRepository.setHapticIntensity(intensity) }
    fun setBeepOnScan(value: Boolean) = viewModelScope.launch { settingsRepository.setBeepOnScan(value) }
    fun setDefaultZoom(zoom: Float) = viewModelScope.launch { settingsRepository.setDefaultZoom(zoom) }
    fun setThemeMode(mode: ThemeModeOption) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setTextScale(scale: TextScaleOption) = viewModelScope.launch { settingsRepository.setTextScale(scale) }
    fun setSaveHistory(value: Boolean) = viewModelScope.launch { settingsRepository.setSaveHistory(value) }
    fun setDefaultSortOrder(order: HistorySortOrder) = viewModelScope.launch { settingsRepository.setDefaultSortOrder(order) }
    fun setConfirmBeforeDelete(value: Boolean) = viewModelScope.launch { settingsRepository.setConfirmBeforeDelete(value) }
    fun setCsvIncludeInventory(value: Boolean) = viewModelScope.launch { settingsRepository.setCsvIncludeInventory(value) }
    fun setCsvIncludeBom(value: Boolean) = viewModelScope.launch { settingsRepository.setCsvIncludeBom(value) }
    fun setAppLanguage(lang: AppLanguageOption) = viewModelScope.launch { settingsRepository.setAppLanguage(lang) }

    // Group A Setters
    fun setScanSensitivity(option: ScanSensitivityOption) = viewModelScope.launch { settingsRepository.setScanSensitivity(option) }
    fun setMinBarcodeSizePercent(percent: Int) = viewModelScope.launch { settingsRepository.setMinBarcodeSizePercent(percent) }
    fun setScanAreaMode(mode: ScanAreaModeOption) = viewModelScope.launch { settingsRepository.setScanAreaMode(mode) }
    fun setScanRegionGeometry(scale: Float, offsetX: Float, offsetY: Float) = viewModelScope.launch {
        settingsRepository.setScanRegionGeometry(scale, offsetX, offsetY)
    }
    fun setCenterOnlyScanning(value: Boolean) = viewModelScope.launch { settingsRepository.setCenterOnlyScanning(value) }
    fun setScanDistanceGuidance(value: Boolean) = viewModelScope.launch { settingsRepository.setScanDistanceGuidance(value) }
    fun setAutoZoomThresholdPercent(percent: Int) = viewModelScope.launch { settingsRepository.setAutoZoomThresholdPercent(percent) }
    fun setMaxAutoZoom(zoom: Float) = viewModelScope.launch { settingsRepository.setMaxAutoZoom(zoom) }
    fun setScanStabilization(value: Boolean) = viewModelScope.launch { settingsRepository.setScanStabilization(value) }
    fun setDetectionDelayMs(delayMs: Int) = viewModelScope.launch { settingsRepository.setDetectionDelayMs(delayMs) }

    // Group B Setters
    fun setScannerFrameStyle(style: ScannerFrameStyleOption) = viewModelScope.launch { settingsRepository.setScannerFrameStyle(style) }
    fun setScannerFrameColor(color: ScannerFrameColorOption) = viewModelScope.launch { settingsRepository.setScannerFrameColor(color) }
    fun setScannerFrameOpacity(opacity: Float) = viewModelScope.launch { settingsRepository.setScannerFrameOpacity(opacity) }
    fun setScanLineStyle(style: ScanLineStyleOption) = viewModelScope.launch { settingsRepository.setScanLineStyle(style) }
    fun setScanLineSpeed(speed: ScanLineSpeedOption) = viewModelScope.launch { settingsRepository.setScanLineSpeed(speed) }
    fun setScannerDimmingAlpha(alpha: Float) = viewModelScope.launch { settingsRepository.setScannerDimmingAlpha(alpha) }
    fun setShowScannerInstructions(value: Boolean) = viewModelScope.launch { settingsRepository.setShowScannerInstructions(value) }
    fun setScannerControlPlacement(placement: ScannerControlPlacementOption) = viewModelScope.launch {
        settingsRepository.setScannerControlPlacement(placement)
    }
    fun setScannerPreviewRatio(ratio: ScannerPreviewRatioOption) = viewModelScope.launch { settingsRepository.setScannerPreviewRatio(ratio) }
    fun setScannerScreenTimeout(timeout: ScannerScreenTimeoutOption) = viewModelScope.launch { settingsRepository.setScannerScreenTimeout(timeout) }

    // Group C Setters
    fun setDefaultExposureIndex(index: Int) = viewModelScope.launch { settingsRepository.setDefaultExposureIndex(index) }
    fun setFocusLockEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setFocusLockEnabled(value) }
    fun setExposureLockEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setExposureLockEnabled(value) }
    fun setCameraResolution(res: CameraResolutionOption) = viewModelScope.launch { settingsRepository.setCameraResolution(res) }
    fun setFrameProcessingFps(fps: Int) = viewModelScope.launch { settingsRepository.setFrameProcessingFps(fps) }
    fun setRememberLastCameraSide(value: Boolean) = viewModelScope.launch { settingsRepository.setRememberLastCameraSide(value) }
    fun setStartWithControlsOpen(value: Boolean) = viewModelScope.launch { settingsRepository.setStartWithControlsOpen(value) }
    fun setCameraStabilizationEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setCameraStabilizationEnabled(value) }
    fun setLowLightThreshold(threshold: Int) = viewModelScope.launch { settingsRepository.setLowLightThreshold(threshold) }
    fun setAutoFlashlightMode(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoFlashlightMode(value) }

    // Group D Setters
    fun setDefaultQrErrorCorrection(ec: QrErrorCorrection) = viewModelScope.launch { settingsRepository.setDefaultQrErrorCorrection(ec) }
    fun setDefaultExportSizePx(sizePx: Int) = viewModelScope.launch { settingsRepository.setDefaultExportSizePx(sizePx) }
    fun setDefaultExportFormat(fmt: QrExportFormatOption) = viewModelScope.launch { settingsRepository.setDefaultExportFormat(fmt) }
    fun setDefaultQrColors(fgArgb: Int, bgArgb: Int) = viewModelScope.launch { settingsRepository.setDefaultQrColors(fgArgb, bgArgb) }
    fun setDefaultLogoEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setDefaultLogoEnabled(value) }
    fun setDefaultLogoSizePercent(percent: Int) = viewModelScope.launch { settingsRepository.setDefaultLogoSizePercent(percent) }
    fun setDefaultQuietZoneModules(modules: Int) = viewModelScope.launch { settingsRepository.setDefaultQuietZoneModules(modules) }
    fun setShowContentLengthWarning(value: Boolean) = viewModelScope.launch { settingsRepository.setShowContentLengthWarning(value) }
    fun setShowContrastWarning(value: Boolean) = viewModelScope.launch { settingsRepository.setShowContrastWarning(value) }
    fun setPrintLayoutOptions(scalePercent: Int, copiesPerPage: Int, includeCaption: Boolean) = viewModelScope.launch {
        settingsRepository.setPrintLayoutOptions(scalePercent, copiesPerPage, includeCaption)
    }

    fun saveDefaultLogoFromUri(context: Context, uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: error("Invalid image")
                val maxSide = 320
                val scale = minOf(maxSide.toFloat() / decoded.width.coerceAtLeast(1), maxSide.toFloat() / decoded.height.coerceAtLeast(1), 1f)
                val target = if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true)
                } else decoded
                FileOutputStream(settingsRepository.defaultLogoFile).use { out ->
                    target.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
                if (target !== decoded) target.recycle()
                decoded.recycle()
            }.isSuccess
        }
        if (ok) {
            settingsRepository.setDefaultLogoEnabled(true)
            _hasDefaultLogo.value = true
        }
        onDone(ok)
    }

    fun clearDefaultLogo() = viewModelScope.launch {
        withContext(Dispatchers.IO) { settingsRepository.deleteDefaultLogoFile() }
        settingsRepository.setDefaultLogoEnabled(false)
        _hasDefaultLogo.value = false
    }

    // Group E Setters
    fun setBatchDeduplicate(value: Boolean) = viewModelScope.launch { settingsRepository.setBatchDeduplicate(value) }
    fun setBatchDefaultPrefix(prefix: String) = viewModelScope.launch { settingsRepository.setBatchDefaultPrefix(prefix) }
    fun setBatchExportFormat(fmt: QrExportFormatOption) = viewModelScope.launch { settingsRepository.setBatchExportFormat(fmt) }
    fun setBatchExportSizePx(sizePx: Int) = viewModelScope.launch { settingsRepository.setBatchExportSizePx(sizePx) }
    fun clearBatchCheckpoint(context: Context) {
        val store = resolveContainer(context)?.batchCheckpointStore ?: BatchCheckpointStore(context)
        store.clearCheckpoint()
    }

    // Group F Setters
    fun setHistoryRetentionDays(days: Int) = viewModelScope.launch {
        settingsRepository.setHistoryRetentionDays(days)
        historyRepository.enforceRetentionAndLimit(days, preferences.value.historyMaxItems)
        refreshStorageStats()
    }
    fun setHistoryMaxItems(maxItems: Int) = viewModelScope.launch {
        settingsRepository.setHistoryMaxItems(maxItems)
        historyRepository.enforceRetentionAndLimit(preferences.value.historyRetentionDays, maxItems)
        refreshStorageStats()
    }
    fun setHistoryGrouping(grouping: HistoryGroupingOption) = viewModelScope.launch { settingsRepository.setHistoryGrouping(grouping) }
    fun setHistoryDensity(density: HistoryDensityOption) = viewModelScope.launch { settingsRepository.setHistoryDensity(density) }
    fun setDefaultHistoryExportFormat(fmt: HistoryExportFormatOption) = viewModelScope.launch { settingsRepository.setDefaultHistoryExportFormat(fmt) }
    fun toggleExcludedSensitiveType(type: ContentType, excluded: Boolean) = viewModelScope.launch {
        settingsRepository.toggleExcludedSensitiveType(type, excluded)
    }
    fun setDeletionProtectionThreshold(threshold: Int) = viewModelScope.launch { settingsRepository.setDeletionProtectionThreshold(threshold) }

    fun exportFullBackup(context: Context, uri: Uri, onDone: (Result<Int>) -> Unit) = viewModelScope.launch {
        val mgr = historyBackupManager ?: resolveContainer(context)?.historyBackupManager
        if (mgr == null) {
            onDone(Result.failure(IllegalStateException("Backup manager unavailable")))
            return@launch
        }
        onDone(mgr.writeBackupToUri(context, uri))
    }

    fun restoreOrMergeBackup(context: Context, uri: Uri, merge: Boolean, onDone: (Result<BackupRestoreSummary>) -> Unit) = viewModelScope.launch {
        val mgr = historyBackupManager ?: resolveContainer(context)?.historyBackupManager
        if (mgr == null) {
            onDone(Result.failure(IllegalStateException("Backup manager unavailable")))
            return@launch
        }
        val jsonRes = mgr.readJsonFromUri(context, uri)
        val result = jsonRes.fold(
            onSuccess = { json -> if (merge) mgr.mergeImportBackup(json) else mgr.restoreFullBackup(json) },
            onFailure = { Result.failure(it) }
        )
        refreshStorageStats()
        onDone(result)
    }

    // Group G Setters
    fun setNormalizeScannedUrls(value: Boolean) = viewModelScope.launch { settingsRepository.setNormalizeScannedUrls(value) }
    fun setShowUrlPreviewCard(value: Boolean) = viewModelScope.launch { settingsRepository.setShowUrlPreviewCard(value) }
    fun toggleResultAction(action: ResultActionType, enabled: Boolean) = viewModelScope.launch { settingsRepository.toggleResultAction(action, enabled) }
    fun setDefaultResultAction(action: DefaultResultActionOption) = viewModelScope.launch { settingsRepository.setDefaultResultAction(action) }
    fun setCopyFormat(format: CopyFormatOption) = viewModelScope.launch { settingsRepository.setCopyFormat(format) }
    fun setAutoLabelResults(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoLabelResults(value) }
    fun setCompactStructuredResultText(value: Boolean) = viewModelScope.launch { settingsRepository.setCompactStructuredResultText(value) }
    fun toggleContactField(field: ContactFieldOption, enabled: Boolean) = viewModelScope.launch { settingsRepository.toggleContactField(field, enabled) }
    fun setShowWifiDetailsBeforeConnect(value: Boolean) = viewModelScope.launch { settingsRepository.setShowWifiDetailsBeforeConnect(value) }
    fun setEnableProductLookup(value: Boolean) = viewModelScope.launch { settingsRepository.setEnableProductLookup(value) }

    // Group H Setters
    fun setLinkOpeningMode(mode: LinkOpeningModeOption) = viewModelScope.launch { settingsRepository.setLinkOpeningMode(mode) }
    fun setConfirmSuspiciousLinks(value: Boolean) = viewModelScope.launch { settingsRepository.setConfirmSuspiciousLinks(value) }
    fun setClipboardPrivacyMode(mode: ClipboardPrivacyModeOption) = viewModelScope.launch { settingsRepository.setClipboardPrivacyMode(mode) }
    fun setClipboardAutoClearSeconds(seconds: Int) = viewModelScope.launch { settingsRepository.setClipboardAutoClearSeconds(seconds) }
    fun setPrivateScanningMode(value: Boolean) = viewModelScope.launch { settingsRepository.setPrivateScanningMode(value) }
    fun setAppLockEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setAppLockEnabled(value) }
    fun setMaskSensitiveResults(value: Boolean) = viewModelScope.launch { settingsRepository.setMaskSensitiveResults(value) }
    fun setExportPrivacyWarning(value: Boolean) = viewModelScope.launch { settingsRepository.setExportPrivacyWarning(value) }

    fun clearGranularData(
        context: Context,
        clearScans: Boolean = false,
        clearGenerated: Boolean = false,
        clearBatchSessions: Boolean = false,
        clearTempCache: Boolean = false,
        onDone: (String) -> Unit
    ) = viewModelScope.launch {
        val db = sqliteHelper ?: resolveContainer(context)?.sqliteHelper
        val genRepo = generatedCodeRepository ?: resolveContainer(context)?.generatedCodeRepository
        withContext(Dispatchers.IO) {
            if (clearScans) db?.deleteAllScans()
            if (clearGenerated) db?.deleteAllGeneratedCodes()
            if (clearBatchSessions) db?.deleteAllBatchSessions()
            if (clearTempCache) db?.clearTempCacheFiles()
        }
        if (clearScans) historyRepository.refreshFromDb()
        if (clearGenerated) genRepo?.refreshFromDb()
        _storageStats.value = historyRepository.measureStorageStats()
        onDone("Selected local data cleared")
    }

    // Group I Setters
    fun setAccentColor(color: AccentColorOption) = viewModelScope.launch { settingsRepository.setAccentColor(color) }
    fun setAppIconVariant(context: Context, variant: AppIconVariantOption) = viewModelScope.launch {
        settingsRepository.setAppIconVariant(variant)
        AppIconManager.applyIconVariant(context, variant)
    }
    fun setDockTabOrder(order: DockTabOrderOption) = viewModelScope.launch { settingsRepository.setDockTabOrder(order) }
    fun setDefaultStartupTab(tab: PrimaryDockTab) = viewModelScope.launch { settingsRepository.setDefaultStartupTab(tab) }
    fun setNavigationLayoutMode(mode: NavigationLayoutModeOption) = viewModelScope.launch { settingsRepository.setNavigationLayoutMode(mode) }
    fun setFontStyle(style: AppFontStyleOption) = viewModelScope.launch { settingsRepository.setFontStyle(style) }
    fun setButtonSize(size: ButtonSizeOption) = viewModelScope.launch { settingsRepository.setButtonSize(size) }
    fun setHapticPattern(pattern: HapticPatternOption) = viewModelScope.launch { settingsRepository.setHapticPattern(pattern) }
    fun setAnimationIntensity(intensity: AnimationIntensityOption) = viewModelScope.launch { settingsRepository.setAnimationIntensity(intensity) }
    fun setHighContrastMode(value: Boolean) = viewModelScope.launch { settingsRepository.setHighContrastMode(value) }

    // Group J Setters
    fun applyPerformanceProfile(profile: PerformanceProfileOption) = viewModelScope.launch { settingsRepository.applyPerformanceProfile(profile) }
    fun setDecoderMode(mode: DecoderModeOption) = viewModelScope.launch { settingsRepository.setDecoderMode(mode) }
    fun setDecoderFallbackEnabled(value: Boolean) = viewModelScope.launch { settingsRepository.setDecoderFallbackEnabled(value) }
    fun setOfflineOnlyMode(value: Boolean) = viewModelScope.launch { settingsRepository.setOfflineOnlyMode(value) }
    fun setNetworkLookupPolicy(policy: NetworkLookupPolicyOption) = viewModelScope.launch { settingsRepository.setNetworkLookupPolicy(policy) }
    fun setAutoClearTempCacheOnExit(value: Boolean) = viewModelScope.launch { settingsRepository.setAutoClearTempCacheOnExit(value) }

    // v1.2-dev Setters
    fun setScanMode(mode: ScannerScanMode) = viewModelScope.launch { settingsRepository.setScanMode(mode) }
    fun setContinuousScanMode(value: Boolean) = viewModelScope.launch { settingsRepository.setContinuousScanMode(value) }
    fun setEnhanced360Mode(value: Boolean) = viewModelScope.launch { settingsRepository.setEnhanced360Mode(value) }
    fun setLowLightTorchSuggestion(value: Boolean) = viewModelScope.launch { settingsRepository.setLowLightTorchSuggestion(value) }
    fun setPrecisionZoomDefault(value: Boolean) = viewModelScope.launch { settingsRepository.setPrecisionZoomDefault(value) }
    fun setZoomDialExpandedDefault(value: Boolean) = viewModelScope.launch { settingsRepository.setZoomDialExpandedDefault(value) }

    fun buildSanitizedDiagnosticsReport(context: Context): String {
        val db = sqliteHelper ?: resolveContainer(context)?.sqliteHelper ?: QRLensSqliteHelper(context)
        return DiagnosticsReportBuilder.buildSanitizedReport(
            context = context,
            prefs = preferences.value,
            sqliteHelper = db
        )
    }

    fun exportSettingsOnlyToUri(context: Context, uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val json = settingsRepository.exportToJson().toString(2)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                    out.flush()
                } ?: error("Cannot write settings")
            }.isSuccess
        }
        onDone(ok)
    }

    fun importSettingsOnlyFromUri(context: Context, uri: Uri, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        val ok = withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    it.bufferedReader(Charsets.UTF_8).readText()
                } ?: error("Cannot read settings")
                settingsRepository.importFromJson(JSONObject(raw))
            }.isSuccess
        }
        onDone(ok)
    }

    fun resetAllSettings(alsoClearHistory: Boolean, context: Context, onDone: () -> Unit) = viewModelScope.launch {
        settingsRepository.resetAllToDefaults(preserveWelcome = true)
        withContext(Dispatchers.IO) {
            settingsRepository.deleteDefaultLogoFile()
        }
        _hasDefaultLogo.value = false
        AppIconManager.applyIconVariant(context, AppIconVariantOption.CLASSIC)
        if (alsoClearHistory) {
            val db = sqliteHelper ?: resolveContainer(context)?.sqliteHelper
            withContext(Dispatchers.IO) { db?.deleteAllScans() }
            historyRepository.refreshFromDb()
            _storageStats.value = historyRepository.measureStorageStats()
        }
        onDone()
    }

    // Custom Search Engines
    fun saveSearchEngine(engine: SearchEngineEntity) = viewModelScope.launch {
        searchEngineRepository.addOrUpdate(engine)
    }
    fun setDefaultSearchEngine(id: Long) = viewModelScope.launch {
        searchEngineRepository.setDefault(id)
    }
    fun deleteSearchEngine(engine: SearchEngineEntity) = viewModelScope.launch {
        searchEngineRepository.delete(engine)
    }

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val searchEngineRepository: SearchEngineRepository,
        private val historyRepository: HistoryRepository,
        private val generatedCodeRepository: GeneratedCodeRepository? = null,
        private val sqliteHelper: QRLensSqliteHelper? = null,
        private val historyBackupManager: HistoryBackupManager? = null,
        private val appContext: Context? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                settingsRepository = settingsRepository,
                searchEngineRepository = searchEngineRepository,
                historyRepository = historyRepository,
                generatedCodeRepository = generatedCodeRepository,
                sqliteHelper = sqliteHelper,
                historyBackupManager = historyBackupManager,
                appContext = appContext
            ) as T
    }
}
