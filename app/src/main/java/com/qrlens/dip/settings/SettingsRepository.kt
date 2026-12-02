package com.qrlens.dip.settings

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.navigation.PrimaryDockTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SettingsRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _preferences = MutableStateFlow(readSnapshot())
    val preferences: Flow<UserPreferences> = _preferences.asStateFlow()

    val currentSnapshot: UserPreferences
        get() = _preferences.value

    val defaultLogoFile: File
        get() = File(appContext.filesDir, DEFAULT_LOGO_FILENAME)

    fun hasDefaultLogoFile(): Boolean = defaultLogoFile.exists() && defaultLogoFile.length() > 0L

    suspend fun deleteDefaultLogoFile() = withContext(Dispatchers.IO) {
        if (defaultLogoFile.exists()) {
            defaultLogoFile.delete()
        }
        setDefaultLogoEnabled(false)
    }

    private fun readSnapshot(): UserPreferences {
        val rawFormats = prefs.getStringSet(KEY_ENABLED_FORMATS, null)
        val parsedFormats = if (rawFormats.isNullOrEmpty()) {
            BarcodeFormatType.selectableFormats.toSet()
        } else {
            rawFormats.mapNotNull { name ->
                BarcodeFormatType.entries.firstOrNull { it.name == name && it != BarcodeFormatType.UNKNOWN }
            }.toSet().ifEmpty { BarcodeFormatType.selectableFormats.toSet() }
        }

        val recentRaw = prefs.getString(KEY_RECENT_GEN_TYPES, "").orEmpty()
        val recentList = recentRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.take(5)

        val vibrateEnabled = prefs.getBoolean(KEY_VIBRATE_ON_SCAN, true)
        val haptic = enumOrDefault(prefs.getString(KEY_HAPTIC_INTENSITY, null), if (vibrateEnabled) HapticIntensityOption.MEDIUM else HapticIntensityOption.OFF)

        val excludedTypes = prefs.getStringSet(KEY_EXCLUDED_SENSITIVE_TYPES, emptySet())
            ?.mapNotNull { name -> ContentType.entries.firstOrNull { it.name == name } }
            ?.toSet()
            ?: emptySet()

        val enabledActionsRaw = prefs.getStringSet(KEY_ENABLED_RESULT_ACTIONS, null)
        val enabledActions = if (enabledActionsRaw.isNullOrEmpty()) {
            ResultActionType.entries.toSet()
        } else {
            enabledActionsRaw.mapNotNull { name -> ResultActionType.entries.firstOrNull { it.name == name } }
                .toSet()
                .ifEmpty { setOf(ResultActionType.COPY) }
        }

        val enabledContactRaw = prefs.getStringSet(KEY_ENABLED_CONTACT_FIELDS, null)
        val enabledContactFields = if (enabledContactRaw.isNullOrEmpty()) {
            ContactFieldOption.entries.toSet()
        } else {
            enabledContactRaw.mapNotNull { name -> ContactFieldOption.entries.firstOrNull { it.name == name } }
                .toSet()
                .ifEmpty { setOf(ContactFieldOption.NAME, ContactFieldOption.PHONE) }
        }

        val animIntensity = enumOrDefault(
            prefs.getString(KEY_ANIMATION_INTENSITY, null),
            if (prefs.getBoolean(KEY_REDUCED_MOTION, false)) AnimationIntensityOption.REDUCED else AnimationIntensityOption.FULL
        )

        return UserPreferences(
            hasCompletedWelcome = prefs.getBoolean(KEY_HAS_COMPLETED_WELCOME, false),
            reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false) || animIntensity != AnimationIntensityOption.FULL,
            scannerAnimationEnabled = prefs.getBoolean(KEY_SCANNER_ANIMATION, true),
            enabledFormats = parsedFormats,
            autoScan = prefs.getBoolean(KEY_AUTO_SCAN, true),
            duplicateCooldownSeconds = prefs.getInt(KEY_DUPLICATE_COOLDOWN_SEC, 3).coerceIn(0, 15),
            defaultFlashlightOn = prefs.getBoolean(KEY_DEFAULT_FLASHLIGHT, false),
            vibrateOnScan = vibrateEnabled && haptic != HapticIntensityOption.OFF,
            hapticIntensity = haptic,
            beepOnScan = prefs.getBoolean(KEY_BEEP_ON_SCAN, false),
            defaultZoomRatio = prefs.getFloat(KEY_DEFAULT_ZOOM, 1.0f).coerceIn(1.0f, 5.0f),
            themeMode = enumOrDefault(prefs.getString(KEY_THEME_MODE, null), ThemeModeOption.DARK),
            textScale = enumOrDefault(prefs.getString(KEY_TEXT_SCALE, null), TextScaleOption.DEFAULT),
            saveScanHistory = prefs.getBoolean(KEY_SAVE_HISTORY, true),
            defaultSortOrder = enumOrDefault(prefs.getString(KEY_DEFAULT_SORT, null), HistorySortOrder.NEWEST_FIRST),
            confirmBeforeDelete = prefs.getBoolean(KEY_CONFIRM_DELETE, true),
            csvIncludeInventoryColumns = prefs.getBoolean(KEY_CSV_INVENTORY, true),
            csvIncludeUtf8Bom = prefs.getBoolean(KEY_CSV_BOM, true),
            appLanguage = enumOrDefault(prefs.getString(KEY_APP_LANGUAGE, null), AppLanguageOption.SYSTEM),
            myContactProfile = MyContactProfile(
                fullName = prefs.getString(KEY_MY_NAME, "").orEmpty(),
                organization = prefs.getString(KEY_MY_ORG, "").orEmpty(),
                phone = prefs.getString(KEY_MY_PHONE, "").orEmpty(),
                email = prefs.getString(KEY_MY_EMAIL, "").orEmpty(),
                address = prefs.getString(KEY_MY_ADDRESS, "").orEmpty(),
                website = prefs.getString(KEY_MY_WEBSITE, "").orEmpty()
            ),
            recentGeneratorTypes = recentList,

            // Group A
            scanSensitivity = enumOrDefault(prefs.getString(KEY_SCAN_SENSITIVITY, null), ScanSensitivityOption.NORMAL),
            minBarcodeSizePercent = prefs.getInt(KEY_MIN_BARCODE_SIZE, 0).coerceIn(0, 40),
            scanAreaMode = enumOrDefault(prefs.getString(KEY_SCAN_AREA_MODE, null), ScanAreaModeOption.FULL_FRAME),
            scanRegionScale = prefs.getFloat(KEY_SCAN_REGION_SCALE, 0.64f).coerceIn(0.40f, 0.90f),
            scanRegionOffsetX = prefs.getFloat(KEY_SCAN_REGION_OFFSET_X, 0f).coerceIn(-0.22f, 0.22f),
            scanRegionOffsetY = prefs.getFloat(KEY_SCAN_REGION_OFFSET_Y, 0f).coerceIn(-0.22f, 0.22f),
            centerOnlyScanning = prefs.getBoolean(KEY_CENTER_ONLY_SCANNING, false),
            scanDistanceGuidance = prefs.getBoolean(KEY_SCAN_DISTANCE_GUIDANCE, true),
            autoZoomThresholdPercent = prefs.getInt(KEY_AUTO_ZOOM_THRESHOLD, 14).coerceIn(0, 30),
            maxAutoZoom = prefs.getFloat(KEY_MAX_AUTO_ZOOM, 3.0f).coerceIn(1.5f, 5.0f),
            scanStabilization = prefs.getBoolean(KEY_SCAN_STABILIZATION, false),
            detectionDelayMs = prefs.getInt(KEY_DETECTION_DELAY_MS, 0).coerceIn(0, 1000),

            // Group B
            scannerFrameStyle = enumOrDefault(prefs.getString(KEY_SCANNER_FRAME_STYLE, null), ScannerFrameStyleOption.CORNERS_ONLY),
            scannerFrameColor = enumOrDefault(prefs.getString(KEY_SCANNER_FRAME_COLOR, null), ScannerFrameColorOption.ACCENT_SYNC),
            scannerFrameOpacity = prefs.getFloat(KEY_SCANNER_FRAME_OPACITY, 1.0f).coerceIn(0.3f, 1.0f),
            scanLineStyle = enumOrDefault(prefs.getString(KEY_SCAN_LINE_STYLE, null), ScanLineStyleOption.GRADIENT),
            scanLineSpeed = enumOrDefault(prefs.getString(KEY_SCAN_LINE_SPEED, null), ScanLineSpeedOption.NORMAL),
            scannerDimmingAlpha = prefs.getFloat(KEY_SCANNER_DIMMING_ALPHA, 0.53f).coerceIn(0.0f, 0.85f),
            showScannerInstructions = prefs.getBoolean(KEY_SHOW_SCANNER_INSTRUCTIONS, true),
            scannerControlPlacement = enumOrDefault(prefs.getString(KEY_SCANNER_CONTROL_PLACEMENT, null), ScannerControlPlacementOption.SPLIT),
            scannerPreviewRatio = enumOrDefault(prefs.getString(KEY_SCANNER_PREVIEW_RATIO, null), ScannerPreviewRatioOption.FULL_FIT),
            scannerScreenTimeout = enumOrDefault(prefs.getString(KEY_SCANNER_SCREEN_TIMEOUT, null), ScannerScreenTimeoutOption.KEEP_ON),

            // Group C
            defaultExposureIndex = prefs.getInt(KEY_DEFAULT_EXPOSURE, 0).coerceIn(-4, 4),
            focusLockEnabled = prefs.getBoolean(KEY_FOCUS_LOCK, false),
            exposureLockEnabled = prefs.getBoolean(KEY_EXPOSURE_LOCK, false),
            cameraResolution = enumOrDefault(prefs.getString(KEY_CAMERA_RESOLUTION, null), CameraResolutionOption.BALANCED_720P),
            frameProcessingFps = prefs.getInt(KEY_FRAME_FPS, 10).coerceIn(5, 20),
            rememberLastCameraSide = prefs.getBoolean(KEY_REMEMBER_CAMERA_SIDE, false),
            lastUsedFrontCamera = prefs.getBoolean(KEY_LAST_FRONT_CAMERA, false),
            startWithControlsOpen = prefs.getBoolean(KEY_START_CONTROLS_OPEN, false),
            cameraStabilizationEnabled = prefs.getBoolean(KEY_CAMERA_STABILIZATION, true),
            lowLightThreshold = prefs.getInt(KEY_LOW_LIGHT_THRESHOLD, 42).coerceIn(20, 90),
            autoFlashlightMode = prefs.getBoolean(KEY_AUTO_FLASHLIGHT, false),

            // Group D
            defaultQrErrorCorrection = enumOrDefault(prefs.getString(KEY_DEFAULT_EC, null), QrErrorCorrection.MEDIUM),
            defaultExportSizePx = prefs.getInt(KEY_DEFAULT_EXPORT_SIZE, 1024).coerceIn(512, 2048),
            defaultExportFormat = enumOrDefault(prefs.getString(KEY_DEFAULT_EXPORT_FORMAT, null), QrExportFormatOption.PNG),
            defaultQrForegroundArgb = prefs.getInt(KEY_DEFAULT_QR_FG, Color.BLACK),
            defaultQrBackgroundArgb = prefs.getInt(KEY_DEFAULT_QR_BG, Color.WHITE),
            defaultLogoEnabled = prefs.getBoolean(KEY_DEFAULT_LOGO_ENABLED, false),
            defaultLogoSizePercent = prefs.getInt(KEY_DEFAULT_LOGO_SIZE, 21).coerceIn(14, 28),
            defaultQuietZoneModules = prefs.getInt(KEY_DEFAULT_QUIET_ZONE, 2).coerceIn(1, 6),
            showContentLengthWarning = prefs.getBoolean(KEY_SHOW_LENGTH_WARNING, true),
            showContrastWarning = prefs.getBoolean(KEY_SHOW_CONTRAST_WARNING, true),
            printScalePercent = prefs.getInt(KEY_PRINT_SCALE, 65).coerceIn(40, 90),
            printCopiesPerPage = prefs.getInt(KEY_PRINT_COPIES, 1).let { if (it in listOf(1, 2, 4)) it else 1 },
            printIncludeCaption = prefs.getBoolean(KEY_PRINT_CAPTION, true),

            // Group E
            batchDeduplicate = prefs.getBoolean(KEY_BATCH_DEDUPLICATE, true),
            batchDefaultPrefix = prefs.getString(KEY_BATCH_PREFIX, "qr").orEmpty().ifBlank { "qr" },
            batchExportFormat = enumOrDefault(prefs.getString(KEY_BATCH_EXPORT_FORMAT, null), QrExportFormatOption.PNG),
            batchExportSizePx = prefs.getInt(KEY_BATCH_EXPORT_SIZE, 1024).coerceIn(512, 2048),

            // Group F
            historyRetentionDays = prefs.getInt(KEY_HISTORY_RETENTION_DAYS, 0).coerceAtLeast(0),
            historyMaxItems = prefs.getInt(KEY_HISTORY_MAX_ITEMS, 0).coerceAtLeast(0),
            historyGrouping = enumOrDefault(prefs.getString(KEY_HISTORY_GROUPING, null), HistoryGroupingOption.NONE),
            historyDensity = enumOrDefault(prefs.getString(KEY_HISTORY_DENSITY, null), HistoryDensityOption.COMFORTABLE),
            defaultHistoryExportFormat = enumOrDefault(prefs.getString(KEY_HISTORY_EXPORT_FORMAT, null), HistoryExportFormatOption.CSV),
            excludedSensitiveTypes = excludedTypes,
            deletionProtectionThreshold = prefs.getInt(KEY_DELETION_THRESHOLD, 5).coerceIn(1, 20),

            // Group G
            normalizeScannedUrls = prefs.getBoolean(KEY_NORMALIZE_URLS, true),
            showUrlPreviewCard = prefs.getBoolean(KEY_SHOW_URL_PREVIEW, true),
            enabledResultActions = enabledActions,
            defaultResultAction = enumOrDefault(prefs.getString(KEY_DEFAULT_RESULT_ACTION, null), DefaultResultActionOption.SMART_PRIMARY),
            copyFormat = enumOrDefault(prefs.getString(KEY_COPY_FORMAT, null), CopyFormatOption.RAW),
            autoLabelResults = prefs.getBoolean(KEY_AUTO_LABEL_RESULTS, true),
            compactStructuredResultText = prefs.getBoolean(KEY_COMPACT_STRUCTURED_TEXT, false),
            enabledContactFields = enabledContactFields,
            showWifiDetailsBeforeConnect = prefs.getBoolean(KEY_WIFI_PREVIEW_BEFORE_CONNECT, true),
            enableProductLookup = prefs.getBoolean(KEY_ENABLE_PRODUCT_LOOKUP, true),

            // Group H
            linkOpeningMode = enumOrDefault(prefs.getString(KEY_LINK_OPENING_MODE, null), LinkOpeningModeOption.CONFIRM_DIALOG),
            confirmSuspiciousLinks = prefs.getBoolean(KEY_CONFIRM_SUSPICIOUS_LINKS, true),
            clipboardPrivacyMode = enumOrDefault(prefs.getString(KEY_CLIPBOARD_PRIVACY_MODE, null), ClipboardPrivacyModeOption.MANUAL_ONLY),
            clipboardAutoClearSeconds = prefs.getInt(KEY_CLIPBOARD_AUTO_CLEAR_SEC, 0).coerceIn(0, 120),
            privateScanningMode = prefs.getBoolean(KEY_PRIVATE_SCANNING, false),
            appLockEnabled = prefs.getBoolean(KEY_APP_LOCK_ENABLED, false),
            maskSensitiveResults = prefs.getBoolean(KEY_MASK_SENSITIVE_RESULTS, false),
            exportPrivacyWarning = prefs.getBoolean(KEY_EXPORT_PRIVACY_WARNING, true),

            // Group I
            accentColor = enumOrDefault(prefs.getString(KEY_ACCENT_COLOR, null), AccentColorOption.ELECTRIC_YELLOW),
            appIconVariant = enumOrDefault(prefs.getString(KEY_APP_ICON, null), AppIconVariantOption.CLASSIC),
            dockTabOrder = enumOrDefault(prefs.getString(KEY_DOCK_TAB_ORDER, null), DockTabOrderOption.CREATE_SCAN_HISTORY),
            defaultStartupTab = enumOrDefault(prefs.getString(KEY_DEFAULT_STARTUP_TAB, null), PrimaryDockTab.SCAN),
            navigationLayoutMode = enumOrDefault(prefs.getString(KEY_NAV_LAYOUT_MODE, null), NavigationLayoutModeOption.AUTO_ADAPTIVE),
            fontStyle = enumOrDefault(prefs.getString(KEY_FONT_STYLE, null), AppFontStyleOption.SYSTEM_SANS),
            buttonSize = enumOrDefault(prefs.getString(KEY_BUTTON_SIZE, null), ButtonSizeOption.COMFORTABLE),
            hapticPattern = enumOrDefault(prefs.getString(KEY_HAPTIC_PATTERN, null), HapticPatternOption.SINGLE_TAP),
            animationIntensity = animIntensity,
            highContrastMode = prefs.getBoolean(KEY_HIGH_CONTRAST, false),

            // Group J
            performanceProfile = enumOrDefault(prefs.getString(KEY_PERFORMANCE_PROFILE, null), PerformanceProfileOption.BALANCED),
            decoderMode = enumOrDefault(prefs.getString(KEY_DECODER_MODE, null), DecoderModeOption.HYBRID),
            decoderFallbackEnabled = prefs.getBoolean(KEY_DECODER_FALLBACK, true),
            offlineOnlyMode = prefs.getBoolean(KEY_OFFLINE_ONLY, false),
            networkLookupPolicy = enumOrDefault(prefs.getString(KEY_NETWORK_POLICY, null), NetworkLookupPolicyOption.ANY_NETWORK),
            autoClearTempCacheOnExit = prefs.getBoolean(KEY_AUTO_CLEAR_CACHE_EXIT, false),
            scanMode = enumOrDefault(prefs.getString(KEY_SCAN_MODE, null), ScannerScanMode.ALL_FORMATS),
            continuousScanMode = prefs.getBoolean(KEY_CONTINUOUS_SCAN_MODE, false),
            enhanced360Mode = prefs.getBoolean(KEY_ENHANCED_360_MODE, false),
            lowLightTorchSuggestion = prefs.getBoolean(KEY_LOW_LIGHT_SUGGESTION, true),
            precisionZoomDefault = prefs.getBoolean(KEY_PRECISION_ZOOM_DEFAULT, false),
            zoomDialExpandedDefault = prefs.getBoolean(KEY_ZOOM_DIAL_EXPANDED_DEFAULT, false)
        )
    }

    // Core setters
    suspend fun toggleFormat(format: BarcodeFormatType, enabled: Boolean) = edit { editor ->
        val current = (prefs.getStringSet(KEY_ENABLED_FORMATS, null)?.toMutableSet()
            ?: BarcodeFormatType.selectableFormats.map { it.name }.toMutableSet())
        if (enabled) current.add(format.name) else if (current.size > 1) current.remove(format.name)
        editor.putStringSet(KEY_ENABLED_FORMATS, current)
    }

    suspend fun setAllFormatsEnabled(enabled: Boolean) = edit { editor ->
        val next = if (enabled) BarcodeFormatType.selectableFormats.map { it.name }.toSet() else setOf(BarcodeFormatType.QR_CODE.name)
        editor.putStringSet(KEY_ENABLED_FORMATS, next)
    }

    suspend fun setWelcomeCompleted(completed: Boolean) = edit { it.putBoolean(KEY_HAS_COMPLETED_WELCOME, completed) }
    suspend fun setReducedMotion(value: Boolean) = edit {
        it.putBoolean(KEY_REDUCED_MOTION, value)
        it.putString(KEY_ANIMATION_INTENSITY, if (value) AnimationIntensityOption.REDUCED.name else AnimationIntensityOption.FULL.name)
    }
    suspend fun setScannerAnimationEnabled(value: Boolean) = edit { it.putBoolean(KEY_SCANNER_ANIMATION, value) }
    suspend fun setAutoScan(value: Boolean) = edit { it.putBoolean(KEY_AUTO_SCAN, value) }
    suspend fun setDuplicateCooldown(seconds: Int) = edit { it.putInt(KEY_DUPLICATE_COOLDOWN_SEC, seconds.coerceIn(0, 15)) }
    suspend fun setDefaultFlashlight(value: Boolean) = edit { it.putBoolean(KEY_DEFAULT_FLASHLIGHT, value) }
    suspend fun setVibrateOnScan(value: Boolean) = edit { editor ->
        editor.putBoolean(KEY_VIBRATE_ON_SCAN, value)
        if (!value) editor.putString(KEY_HAPTIC_INTENSITY, HapticIntensityOption.OFF.name)
        else if (currentSnapshot.hapticIntensity == HapticIntensityOption.OFF) editor.putString(KEY_HAPTIC_INTENSITY, HapticIntensityOption.MEDIUM.name)
    }
    suspend fun setHapticIntensity(intensity: HapticIntensityOption) = edit { editor ->
        editor.putString(KEY_HAPTIC_INTENSITY, intensity.name)
        editor.putBoolean(KEY_VIBRATE_ON_SCAN, intensity != HapticIntensityOption.OFF)
    }
    suspend fun setBeepOnScan(value: Boolean) = edit { it.putBoolean(KEY_BEEP_ON_SCAN, value) }
    suspend fun setDefaultZoom(zoom: Float) = edit { it.putFloat(KEY_DEFAULT_ZOOM, zoom.coerceIn(1.0f, 5.0f)) }
    suspend fun setThemeMode(mode: ThemeModeOption) = edit { it.putString(KEY_THEME_MODE, mode.name) }
    suspend fun setTextScale(scale: TextScaleOption) = edit { it.putString(KEY_TEXT_SCALE, scale.name) }
    suspend fun setSaveHistory(value: Boolean) = edit { it.putBoolean(KEY_SAVE_HISTORY, value) }
    suspend fun setDefaultSortOrder(order: HistorySortOrder) = edit { it.putString(KEY_DEFAULT_SORT, order.name) }
    suspend fun setConfirmBeforeDelete(value: Boolean) = edit { it.putBoolean(KEY_CONFIRM_DELETE, value) }
    suspend fun setCsvIncludeInventory(value: Boolean) = edit { it.putBoolean(KEY_CSV_INVENTORY, value) }
    suspend fun setCsvIncludeBom(value: Boolean) = edit { it.putBoolean(KEY_CSV_BOM, value) }
    suspend fun setAppLanguage(lang: AppLanguageOption) = edit { it.putString(KEY_APP_LANGUAGE, lang.name) }
    suspend fun recordRecentGeneratorType(typeName: String) = edit { editor ->
        val updated = (listOf(typeName) + currentSnapshot.recentGeneratorTypes.filterNot { it == typeName }).take(5)
        editor.putString(KEY_RECENT_GEN_TYPES, updated.joinToString(","))
    }
    suspend fun saveMyContactProfile(profile: MyContactProfile) = edit { editor ->
        editor.putString(KEY_MY_NAME, profile.fullName.trim())
        editor.putString(KEY_MY_ORG, profile.organization.trim())
        editor.putString(KEY_MY_PHONE, profile.phone.trim())
        editor.putString(KEY_MY_EMAIL, profile.email.trim())
        editor.putString(KEY_MY_ADDRESS, profile.address.trim())
        editor.putString(KEY_MY_WEBSITE, profile.website.trim())
    }

    // Group A Setters
    suspend fun setScanSensitivity(value: ScanSensitivityOption) = edit {
        it.putString(KEY_SCAN_SENSITIVITY, value.name)
        it.putString(KEY_PERFORMANCE_PROFILE, PerformanceProfileOption.CUSTOM.name)
    }
    suspend fun setMinBarcodeSizePercent(percent: Int) = edit { it.putInt(KEY_MIN_BARCODE_SIZE, percent.coerceIn(0, 40)) }
    suspend fun setScanAreaMode(mode: ScanAreaModeOption) = edit { it.putString(KEY_SCAN_AREA_MODE, mode.name) }
    suspend fun setScanRegionGeometry(scale: Float, offsetX: Float, offsetY: Float) = edit {
        it.putFloat(KEY_SCAN_REGION_SCALE, scale.coerceIn(0.40f, 0.90f))
        it.putFloat(KEY_SCAN_REGION_OFFSET_X, offsetX.coerceIn(-0.22f, 0.22f))
        it.putFloat(KEY_SCAN_REGION_OFFSET_Y, offsetY.coerceIn(-0.22f, 0.22f))
    }
    suspend fun setCenterOnlyScanning(value: Boolean) = edit { it.putBoolean(KEY_CENTER_ONLY_SCANNING, value) }
    suspend fun setScanDistanceGuidance(value: Boolean) = edit { it.putBoolean(KEY_SCAN_DISTANCE_GUIDANCE, value) }
    suspend fun setAutoZoomThresholdPercent(percent: Int) = edit {
        it.putInt(KEY_AUTO_ZOOM_THRESHOLD, percent.coerceIn(0, 30))
        it.putString(KEY_PERFORMANCE_PROFILE, PerformanceProfileOption.CUSTOM.name)
    }
    suspend fun setMaxAutoZoom(zoom: Float) = edit { it.putFloat(KEY_MAX_AUTO_ZOOM, zoom.coerceIn(1.5f, 5.0f)) }
    suspend fun setScanStabilization(value: Boolean) = edit { it.putBoolean(KEY_SCAN_STABILIZATION, value) }
    suspend fun setDetectionDelayMs(delayMs: Int) = edit { it.putInt(KEY_DETECTION_DELAY_MS, delayMs.coerceIn(0, 1000)) }

    // Group B Setters
    suspend fun setScannerFrameStyle(style: ScannerFrameStyleOption) = edit { it.putString(KEY_SCANNER_FRAME_STYLE, style.name) }
    suspend fun setScannerFrameColor(color: ScannerFrameColorOption) = edit { it.putString(KEY_SCANNER_FRAME_COLOR, color.name) }
    suspend fun setScannerFrameOpacity(opacity: Float) = edit { it.putFloat(KEY_SCANNER_FRAME_OPACITY, opacity.coerceIn(0.3f, 1.0f)) }
    suspend fun setScanLineStyle(style: ScanLineStyleOption) = edit { it.putString(KEY_SCAN_LINE_STYLE, style.name) }
    suspend fun setScanLineSpeed(speed: ScanLineSpeedOption) = edit { it.putString(KEY_SCAN_LINE_SPEED, speed.name) }
    suspend fun setScannerDimmingAlpha(alpha: Float) = edit { it.putFloat(KEY_SCANNER_DIMMING_ALPHA, alpha.coerceIn(0.0f, 0.85f)) }
    suspend fun setShowScannerInstructions(value: Boolean) = edit { it.putBoolean(KEY_SHOW_SCANNER_INSTRUCTIONS, value) }
    suspend fun setScannerControlPlacement(placement: ScannerControlPlacementOption) = edit { it.putString(KEY_SCANNER_CONTROL_PLACEMENT, placement.name) }
    suspend fun setScannerPreviewRatio(ratio: ScannerPreviewRatioOption) = edit { it.putString(KEY_SCANNER_PREVIEW_RATIO, ratio.name) }
    suspend fun setScannerScreenTimeout(timeout: ScannerScreenTimeoutOption) = edit { it.putString(KEY_SCANNER_SCREEN_TIMEOUT, timeout.name) }

    // Group C Setters
    suspend fun setDefaultExposureIndex(index: Int) = edit { it.putInt(KEY_DEFAULT_EXPOSURE, index.coerceIn(-4, 4)) }
    suspend fun setFocusLockEnabled(value: Boolean) = edit { it.putBoolean(KEY_FOCUS_LOCK, value) }
    suspend fun setExposureLockEnabled(value: Boolean) = edit { it.putBoolean(KEY_EXPOSURE_LOCK, value) }
    suspend fun setCameraResolution(res: CameraResolutionOption) = edit {
        it.putString(KEY_CAMERA_RESOLUTION, res.name)
        it.putString(KEY_PERFORMANCE_PROFILE, PerformanceProfileOption.CUSTOM.name)
    }
    suspend fun setFrameProcessingFps(fps: Int) = edit {
        it.putInt(KEY_FRAME_FPS, fps.coerceIn(5, 20))
        it.putString(KEY_PERFORMANCE_PROFILE, PerformanceProfileOption.CUSTOM.name)
    }
    suspend fun setRememberLastCameraSide(value: Boolean) = edit { it.putBoolean(KEY_REMEMBER_CAMERA_SIDE, value) }
    suspend fun setLastUsedFrontCamera(isFront: Boolean) = edit { it.putBoolean(KEY_LAST_FRONT_CAMERA, isFront) }
    suspend fun setStartWithControlsOpen(value: Boolean) = edit { it.putBoolean(KEY_START_CONTROLS_OPEN, value) }
    suspend fun setCameraStabilizationEnabled(value: Boolean) = edit { it.putBoolean(KEY_CAMERA_STABILIZATION, value) }
    suspend fun setLowLightThreshold(threshold: Int) = edit { it.putInt(KEY_LOW_LIGHT_THRESHOLD, threshold.coerceIn(20, 90)) }
    suspend fun setAutoFlashlightMode(value: Boolean) = edit { it.putBoolean(KEY_AUTO_FLASHLIGHT, value) }

    // Group D Setters
    suspend fun setDefaultQrErrorCorrection(ec: QrErrorCorrection) = edit { it.putString(KEY_DEFAULT_EC, ec.name) }
    suspend fun setDefaultExportSizePx(sizePx: Int) = edit { it.putInt(KEY_DEFAULT_EXPORT_SIZE, sizePx.coerceIn(512, 2048)) }
    suspend fun setDefaultExportFormat(fmt: QrExportFormatOption) = edit { it.putString(KEY_DEFAULT_EXPORT_FORMAT, fmt.name) }
    suspend fun setDefaultQrColors(fgArgb: Int, bgArgb: Int) = edit {
        it.putInt(KEY_DEFAULT_QR_FG, fgArgb)
        it.putInt(KEY_DEFAULT_QR_BG, bgArgb)
    }
    suspend fun setDefaultLogoEnabled(value: Boolean) = edit { it.putBoolean(KEY_DEFAULT_LOGO_ENABLED, value) }
    suspend fun setDefaultLogoSizePercent(percent: Int) = edit { it.putInt(KEY_DEFAULT_LOGO_SIZE, percent.coerceIn(14, 28)) }
    suspend fun setDefaultQuietZoneModules(modules: Int) = edit { it.putInt(KEY_DEFAULT_QUIET_ZONE, modules.coerceIn(1, 6)) }
    suspend fun setShowContentLengthWarning(value: Boolean) = edit { it.putBoolean(KEY_SHOW_LENGTH_WARNING, value) }
    suspend fun setShowContrastWarning(value: Boolean) = edit { it.putBoolean(KEY_SHOW_CONTRAST_WARNING, value) }
    suspend fun setPrintLayoutOptions(scalePercent: Int, copiesPerPage: Int, includeCaption: Boolean) = edit {
        it.putInt(KEY_PRINT_SCALE, scalePercent.coerceIn(40, 90))
        it.putInt(KEY_PRINT_COPIES, if (copiesPerPage in listOf(1, 2, 4)) copiesPerPage else 1)
        it.putBoolean(KEY_PRINT_CAPTION, includeCaption)
    }

    // Group E Setters
    suspend fun setBatchDeduplicate(value: Boolean) = edit { it.putBoolean(KEY_BATCH_DEDUPLICATE, value) }
    suspend fun setBatchDefaultPrefix(prefix: String) = edit {
        val cleaned = prefix.replace(Regex("[^A-Za-z0-9_-]"), "").take(24).ifBlank { "qr" }
        it.putString(KEY_BATCH_PREFIX, cleaned)
    }
    suspend fun setBatchExportFormat(fmt: QrExportFormatOption) = edit {
        val safeFmt = if (fmt == QrExportFormatOption.WEBP) QrExportFormatOption.PNG else fmt
        it.putString(KEY_BATCH_EXPORT_FORMAT, safeFmt.name)
    }
    suspend fun setBatchExportSizePx(sizePx: Int) = edit { it.putInt(KEY_BATCH_EXPORT_SIZE, sizePx.coerceIn(512, 2048)) }

    // Group F Setters
    suspend fun setHistoryRetentionDays(days: Int) = edit { it.putInt(KEY_HISTORY_RETENTION_DAYS, days.coerceAtLeast(0)) }
    suspend fun setHistoryMaxItems(maxItems: Int) = edit { it.putInt(KEY_HISTORY_MAX_ITEMS, maxItems.coerceAtLeast(0)) }
    suspend fun setHistoryGrouping(grouping: HistoryGroupingOption) = edit { it.putString(KEY_HISTORY_GROUPING, grouping.name) }
    suspend fun setHistoryDensity(density: HistoryDensityOption) = edit { it.putString(KEY_HISTORY_DENSITY, density.name) }
    suspend fun setDefaultHistoryExportFormat(fmt: HistoryExportFormatOption) = edit { it.putString(KEY_HISTORY_EXPORT_FORMAT, fmt.name) }
    suspend fun toggleExcludedSensitiveType(type: ContentType, excluded: Boolean) = edit { editor ->
        val next = currentSnapshot.excludedSensitiveTypes.toMutableSet()
        if (excluded) next.add(type) else next.remove(type)
        editor.putStringSet(KEY_EXCLUDED_SENSITIVE_TYPES, next.map { it.name }.toSet())
    }
    suspend fun setDeletionProtectionThreshold(threshold: Int) = edit { it.putInt(KEY_DELETION_THRESHOLD, threshold.coerceIn(1, 20)) }

    // Group G Setters
    suspend fun setNormalizeScannedUrls(value: Boolean) = edit { it.putBoolean(KEY_NORMALIZE_URLS, value) }
    suspend fun setShowUrlPreviewCard(value: Boolean) = edit { it.putBoolean(KEY_SHOW_URL_PREVIEW, value) }
    suspend fun toggleResultAction(action: ResultActionType, enabled: Boolean) = edit { editor ->
        val next = currentSnapshot.enabledResultActions.toMutableSet()
        if (enabled) next.add(action) else if (next.size > 1) next.remove(action)
        editor.putStringSet(KEY_ENABLED_RESULT_ACTIONS, next.map { it.name }.toSet())
    }
    suspend fun setDefaultResultAction(action: DefaultResultActionOption) = edit { it.putString(KEY_DEFAULT_RESULT_ACTION, action.name) }
    suspend fun setCopyFormat(format: CopyFormatOption) = edit { it.putString(KEY_COPY_FORMAT, format.name) }
    suspend fun setAutoLabelResults(value: Boolean) = edit { it.putBoolean(KEY_AUTO_LABEL_RESULTS, value) }
    suspend fun setCompactStructuredResultText(value: Boolean) = edit { it.putBoolean(KEY_COMPACT_STRUCTURED_TEXT, value) }
    suspend fun toggleContactField(field: ContactFieldOption, enabled: Boolean) = edit { editor ->
        val next = currentSnapshot.enabledContactFields.toMutableSet()
        if (enabled) next.add(field) else if (next.size > 1) next.remove(field)
        editor.putStringSet(KEY_ENABLED_CONTACT_FIELDS, next.map { it.name }.toSet())
    }
    suspend fun setShowWifiDetailsBeforeConnect(value: Boolean) = edit { it.putBoolean(KEY_WIFI_PREVIEW_BEFORE_CONNECT, value) }
    suspend fun setEnableProductLookup(value: Boolean) = edit { it.putBoolean(KEY_ENABLE_PRODUCT_LOOKUP, value) }

    // Group H Setters
    suspend fun setLinkOpeningMode(mode: LinkOpeningModeOption) = edit { it.putString(KEY_LINK_OPENING_MODE, mode.name) }
    suspend fun setConfirmSuspiciousLinks(value: Boolean) = edit { it.putBoolean(KEY_CONFIRM_SUSPICIOUS_LINKS, value) }
    suspend fun setClipboardPrivacyMode(mode: ClipboardPrivacyModeOption) = edit { it.putString(KEY_CLIPBOARD_PRIVACY_MODE, mode.name) }
    suspend fun setClipboardAutoClearSeconds(seconds: Int) = edit { it.putInt(KEY_CLIPBOARD_AUTO_CLEAR_SEC, seconds.coerceIn(0, 120)) }
    suspend fun setPrivateScanningMode(value: Boolean) = edit { it.putBoolean(KEY_PRIVATE_SCANNING, value) }
    suspend fun setAppLockEnabled(value: Boolean) = edit { it.putBoolean(KEY_APP_LOCK_ENABLED, value) }
    suspend fun setMaskSensitiveResults(value: Boolean) = edit { it.putBoolean(KEY_MASK_SENSITIVE_RESULTS, value) }
    suspend fun setExportPrivacyWarning(value: Boolean) = edit { it.putBoolean(KEY_EXPORT_PRIVACY_WARNING, value) }

    // Group I Setters
    suspend fun setAccentColor(color: AccentColorOption) = edit { it.putString(KEY_ACCENT_COLOR, color.name) }
    suspend fun setAppIconVariant(variant: AppIconVariantOption) = edit { it.putString(KEY_APP_ICON, variant.name) }
    suspend fun setDockTabOrder(order: DockTabOrderOption) = edit { it.putString(KEY_DOCK_TAB_ORDER, order.name) }
    suspend fun setDefaultStartupTab(tab: PrimaryDockTab) = edit { it.putString(KEY_DEFAULT_STARTUP_TAB, tab.name) }
    suspend fun setNavigationLayoutMode(mode: NavigationLayoutModeOption) = edit { it.putString(KEY_NAV_LAYOUT_MODE, mode.name) }
    suspend fun setFontStyle(style: AppFontStyleOption) = edit { it.putString(KEY_FONT_STYLE, style.name) }
    suspend fun setButtonSize(size: ButtonSizeOption) = edit { it.putString(KEY_BUTTON_SIZE, size.name) }
    suspend fun setHapticPattern(pattern: HapticPatternOption) = edit { it.putString(KEY_HAPTIC_PATTERN, pattern.name) }
    suspend fun setAnimationIntensity(intensity: AnimationIntensityOption) = edit {
        it.putString(KEY_ANIMATION_INTENSITY, intensity.name)
        it.putBoolean(KEY_REDUCED_MOTION, intensity != AnimationIntensityOption.FULL)
        if (intensity == AnimationIntensityOption.MINIMAL) {
            it.putBoolean(KEY_SCANNER_ANIMATION, false)
        }
    }
    suspend fun setHighContrastMode(value: Boolean) = edit { it.putBoolean(KEY_HIGH_CONTRAST, value) }

    // Group J Setters
    suspend fun applyPerformanceProfile(profile: PerformanceProfileOption) = edit { editor ->
        editor.putString(KEY_PERFORMANCE_PROFILE, profile.name)
        when (profile) {
            PerformanceProfileOption.BALANCED -> {
                editor.putString(KEY_CAMERA_RESOLUTION, CameraResolutionOption.BALANCED_720P.name)
                editor.putInt(KEY_FRAME_FPS, 10)
                editor.putString(KEY_SCAN_SENSITIVITY, ScanSensitivityOption.NORMAL.name)
                editor.putInt(KEY_AUTO_ZOOM_THRESHOLD, 14)
                editor.putString(KEY_DECODER_MODE, DecoderModeOption.HYBRID.name)
                editor.putBoolean(KEY_DECODER_FALLBACK, true)
                editor.putString(KEY_ANIMATION_INTENSITY, AnimationIntensityOption.FULL.name)
                editor.putBoolean(KEY_REDUCED_MOTION, false)
            }
            PerformanceProfileOption.BATTERY_SAVER -> {
                editor.putString(KEY_CAMERA_RESOLUTION, CameraResolutionOption.BATTERY_480P.name)
                editor.putInt(KEY_FRAME_FPS, 5)
                editor.putString(KEY_SCAN_SENSITIVITY, ScanSensitivityOption.LOW.name)
                editor.putInt(KEY_AUTO_ZOOM_THRESHOLD, 0)
                editor.putBoolean(KEY_SCANNER_ANIMATION, false)
                editor.putString(KEY_ANIMATION_INTENSITY, AnimationIntensityOption.REDUCED.name)
                editor.putBoolean(KEY_REDUCED_MOTION, true)
            }
            PerformanceProfileOption.HIGH_PERFORMANCE -> {
                editor.putString(KEY_CAMERA_RESOLUTION, CameraResolutionOption.HIGH_1080P.name)
                editor.putInt(KEY_FRAME_FPS, 20)
                editor.putString(KEY_SCAN_SENSITIVITY, ScanSensitivityOption.HIGH.name)
                editor.putInt(KEY_AUTO_ZOOM_THRESHOLD, 18)
                editor.putString(KEY_DECODER_MODE, DecoderModeOption.HYBRID.name)
                editor.putBoolean(KEY_DECODER_FALLBACK, true)
            }
            PerformanceProfileOption.COMPATIBILITY -> {
                editor.putString(KEY_CAMERA_RESOLUTION, CameraResolutionOption.BALANCED_720P.name)
                editor.putInt(KEY_FRAME_FPS, 10)
                editor.putString(KEY_DECODER_MODE, DecoderModeOption.ZXING_ONLY.name)
                editor.putBoolean(KEY_DECODER_FALLBACK, true)
                editor.putBoolean(KEY_CAMERA_STABILIZATION, false)
                editor.putBoolean(KEY_FOCUS_LOCK, false)
                editor.putBoolean(KEY_EXPOSURE_LOCK, false)
            }
            PerformanceProfileOption.CUSTOM -> Unit
        }
    }

    suspend fun setDecoderMode(mode: DecoderModeOption) = edit {
        it.putString(KEY_DECODER_MODE, mode.name)
        it.putString(KEY_PERFORMANCE_PROFILE, PerformanceProfileOption.CUSTOM.name)
    }
    suspend fun setDecoderFallbackEnabled(value: Boolean) = edit { it.putBoolean(KEY_DECODER_FALLBACK, value) }
    suspend fun setOfflineOnlyMode(value: Boolean) = edit { it.putBoolean(KEY_OFFLINE_ONLY, value) }
    suspend fun setNetworkLookupPolicy(policy: NetworkLookupPolicyOption) = edit { it.putString(KEY_NETWORK_POLICY, policy.name) }
    suspend fun setAutoClearTempCacheOnExit(value: Boolean) = edit { it.putBoolean(KEY_AUTO_CLEAR_CACHE_EXIT, value) }

    // v1.2-dev Setters
    suspend fun setScanMode(mode: ScannerScanMode) = edit { it.putString(KEY_SCAN_MODE, mode.name) }
    suspend fun setContinuousScanMode(value: Boolean) = edit { it.putBoolean(KEY_CONTINUOUS_SCAN_MODE, value) }
    suspend fun setEnhanced360Mode(value: Boolean) = edit { it.putBoolean(KEY_ENHANCED_360_MODE, value) }
    suspend fun setLowLightTorchSuggestion(value: Boolean) = edit { it.putBoolean(KEY_LOW_LIGHT_SUGGESTION, value) }
    suspend fun setPrecisionZoomDefault(value: Boolean) = edit { it.putBoolean(KEY_PRECISION_ZOOM_DEFAULT, value) }
    suspend fun setZoomDialExpandedDefault(value: Boolean) = edit { it.putBoolean(KEY_ZOOM_DIAL_EXPANDED_DEFAULT, value) }

    suspend fun resetAllToDefaults(preserveWelcome: Boolean = true) = edit { editor ->
        val wasWelcome = currentSnapshot.hasCompletedWelcome
        editor.clear()
        if (preserveWelcome && wasWelcome) {
            editor.putBoolean(KEY_HAS_COMPLETED_WELCOME, true)
        }
    }

    fun exportToJson(): JSONObject {
        val snap = currentSnapshot
        return JSONObject().apply {
            put("schemaVersion", 4)
            put("reducedMotion", snap.reducedMotion)
            put("scannerAnimationEnabled", snap.scannerAnimationEnabled)
            put("enabledFormats", JSONArray(snap.enabledFormats.map { it.name }))
            put("autoScan", snap.autoScan)
            put("duplicateCooldownSeconds", snap.duplicateCooldownSeconds)
            put("defaultFlashlightOn", snap.defaultFlashlightOn)
            put("hapticIntensity", snap.hapticIntensity.name)
            put("beepOnScan", snap.beepOnScan)
            put("defaultZoomRatio", snap.defaultZoomRatio.toDouble())
            put("themeMode", snap.themeMode.name)
            put("textScale", snap.textScale.name)
            put("saveScanHistory", snap.saveScanHistory)
            put("defaultSortOrder", snap.defaultSortOrder.name)
            put("confirmBeforeDelete", snap.confirmBeforeDelete)
            put("csvIncludeInventoryColumns", snap.csvIncludeInventoryColumns)
            put("csvIncludeUtf8Bom", snap.csvIncludeUtf8Bom)
            put("appLanguage", snap.appLanguage.name)
            put("scanSensitivity", snap.scanSensitivity.name)
            put("minBarcodeSizePercent", snap.minBarcodeSizePercent)
            put("scanAreaMode", snap.scanAreaMode.name)
            put("scanRegionScale", snap.scanRegionScale.toDouble())
            put("scanRegionOffsetX", snap.scanRegionOffsetX.toDouble())
            put("scanRegionOffsetY", snap.scanRegionOffsetY.toDouble())
            put("centerOnlyScanning", snap.centerOnlyScanning)
            put("scanDistanceGuidance", snap.scanDistanceGuidance)
            put("autoZoomThresholdPercent", snap.autoZoomThresholdPercent)
            put("maxAutoZoom", snap.maxAutoZoom.toDouble())
            put("scanStabilization", snap.scanStabilization)
            put("detectionDelayMs", snap.detectionDelayMs)
            put("scannerFrameStyle", snap.scannerFrameStyle.name)
            put("scannerFrameColor", snap.scannerFrameColor.name)
            put("scannerFrameOpacity", snap.scannerFrameOpacity.toDouble())
            put("scanLineStyle", snap.scanLineStyle.name)
            put("scanLineSpeed", snap.scanLineSpeed.name)
            put("scannerDimmingAlpha", snap.scannerDimmingAlpha.toDouble())
            put("showScannerInstructions", snap.showScannerInstructions)
            put("scannerControlPlacement", snap.scannerControlPlacement.name)
            put("scannerPreviewRatio", snap.scannerPreviewRatio.name)
            put("scannerScreenTimeout", snap.scannerScreenTimeout.name)
            put("defaultExposureIndex", snap.defaultExposureIndex)
            put("focusLockEnabled", snap.focusLockEnabled)
            put("exposureLockEnabled", snap.exposureLockEnabled)
            put("cameraResolution", snap.cameraResolution.name)
            put("frameProcessingFps", snap.frameProcessingFps)
            put("rememberLastCameraSide", snap.rememberLastCameraSide)
            put("startWithControlsOpen", snap.startWithControlsOpen)
            put("cameraStabilizationEnabled", snap.cameraStabilizationEnabled)
            put("lowLightThreshold", snap.lowLightThreshold)
            put("autoFlashlightMode", snap.autoFlashlightMode)
            put("defaultQrErrorCorrection", snap.defaultQrErrorCorrection.name)
            put("defaultExportSizePx", snap.defaultExportSizePx)
            put("defaultExportFormat", snap.defaultExportFormat.name)
            put("defaultQrForegroundArgb", snap.defaultQrForegroundArgb)
            put("defaultQrBackgroundArgb", snap.defaultQrBackgroundArgb)
            put("defaultLogoSizePercent", snap.defaultLogoSizePercent)
            put("defaultQuietZoneModules", snap.defaultQuietZoneModules)
            put("showContentLengthWarning", snap.showContentLengthWarning)
            put("showContrastWarning", snap.showContrastWarning)
            put("printScalePercent", snap.printScalePercent)
            put("printCopiesPerPage", snap.printCopiesPerPage)
            put("printIncludeCaption", snap.printIncludeCaption)
            put("batchDeduplicate", snap.batchDeduplicate)
            put("batchDefaultPrefix", snap.batchDefaultPrefix)
            put("batchExportFormat", snap.batchExportFormat.name)
            put("batchExportSizePx", snap.batchExportSizePx)
            put("historyRetentionDays", snap.historyRetentionDays)
            put("historyMaxItems", snap.historyMaxItems)
            put("historyGrouping", snap.historyGrouping.name)
            put("historyDensity", snap.historyDensity.name)
            put("defaultHistoryExportFormat", snap.defaultHistoryExportFormat.name)
            put("excludedSensitiveTypes", JSONArray(snap.excludedSensitiveTypes.map { it.name }))
            put("deletionProtectionThreshold", snap.deletionProtectionThreshold)
            put("normalizeScannedUrls", snap.normalizeScannedUrls)
            put("showUrlPreviewCard", snap.showUrlPreviewCard)
            put("enabledResultActions", JSONArray(snap.enabledResultActions.map { it.name }))
            put("defaultResultAction", snap.defaultResultAction.name)
            put("copyFormat", snap.copyFormat.name)
            put("autoLabelResults", snap.autoLabelResults)
            put("compactStructuredResultText", snap.compactStructuredResultText)
            put("enabledContactFields", JSONArray(snap.enabledContactFields.map { it.name }))
            put("showWifiDetailsBeforeConnect", snap.showWifiDetailsBeforeConnect)
            put("enableProductLookup", snap.enableProductLookup)
            put("linkOpeningMode", snap.linkOpeningMode.name)
            put("confirmSuspiciousLinks", snap.confirmSuspiciousLinks)
            put("clipboardPrivacyMode", snap.clipboardPrivacyMode.name)
            put("clipboardAutoClearSeconds", snap.clipboardAutoClearSeconds)
            put("privateScanningMode", snap.privateScanningMode)
            put("appLockEnabled", snap.appLockEnabled)
            put("maskSensitiveResults", snap.maskSensitiveResults)
            put("exportPrivacyWarning", snap.exportPrivacyWarning)
            put("accentColor", snap.accentColor.name)
            put("dockTabOrder", snap.dockTabOrder.name)
            put("defaultStartupTab", snap.defaultStartupTab.name)
            put("navigationLayoutMode", snap.navigationLayoutMode.name)
            put("fontStyle", snap.fontStyle.name)
            put("buttonSize", snap.buttonSize.name)
            put("hapticPattern", snap.hapticPattern.name)
            put("animationIntensity", snap.animationIntensity.name)
            put("highContrastMode", snap.highContrastMode)
            put("performanceProfile", snap.performanceProfile.name)
            put("decoderMode", snap.decoderMode.name)
            put("decoderFallbackEnabled", snap.decoderFallbackEnabled)
            put("offlineOnlyMode", snap.offlineOnlyMode)
            put("networkLookupPolicy", snap.networkLookupPolicy.name)
            put("autoClearTempCacheOnExit", snap.autoClearTempCacheOnExit)
            put("scanMode", snap.scanMode.name)
            put("continuousScanMode", snap.continuousScanMode)
            put("enhanced360Mode", snap.enhanced360Mode)
            put("lowLightTorchSuggestion", snap.lowLightTorchSuggestion)
            put("precisionZoomDefault", snap.precisionZoomDefault)
            put("zoomDialExpandedDefault", snap.zoomDialExpandedDefault)
        }
    }

    suspend fun importFromJson(obj: JSONObject) = edit { editor ->
        if (obj.has("reducedMotion")) editor.putBoolean(KEY_REDUCED_MOTION, obj.optBoolean("reducedMotion"))
        if (obj.has("scannerAnimationEnabled")) editor.putBoolean(KEY_SCANNER_ANIMATION, obj.optBoolean("scannerAnimationEnabled"))
        obj.optJSONArray("enabledFormats")?.let { arr ->
            val valid = (0 until arr.length()).mapNotNull { i ->
                BarcodeFormatType.entries.firstOrNull { it.name == arr.optString(i) && it != BarcodeFormatType.UNKNOWN }?.name
            }.toSet()
            if (valid.isNotEmpty()) editor.putStringSet(KEY_ENABLED_FORMATS, valid)
        }
        if (obj.has("autoScan")) editor.putBoolean(KEY_AUTO_SCAN, obj.optBoolean("autoScan"))
        if (obj.has("duplicateCooldownSeconds")) editor.putInt(KEY_DUPLICATE_COOLDOWN_SEC, obj.optInt("duplicateCooldownSeconds").coerceIn(0, 15))
        if (obj.has("defaultFlashlightOn")) editor.putBoolean(KEY_DEFAULT_FLASHLIGHT, obj.optBoolean("defaultFlashlightOn"))
        obj.optString("hapticIntensity", "").takeIf { it.isNotEmpty() }?.let { raw ->
            HapticIntensityOption.entries.firstOrNull { it.name == raw }?.let {
                editor.putString(KEY_HAPTIC_INTENSITY, it.name)
                editor.putBoolean(KEY_VIBRATE_ON_SCAN, it != HapticIntensityOption.OFF)
            }
        }
        if (obj.has("beepOnScan")) editor.putBoolean(KEY_BEEP_ON_SCAN, obj.optBoolean("beepOnScan"))
        if (obj.has("defaultZoomRatio")) editor.putFloat(KEY_DEFAULT_ZOOM, obj.optDouble("defaultZoomRatio", 1.0).toFloat().coerceIn(1f, 5f))
        putEnumIfValid<ThemeModeOption>(obj, "themeMode", KEY_THEME_MODE, editor)
        putEnumIfValid<TextScaleOption>(obj, "textScale", KEY_TEXT_SCALE, editor)
        if (obj.has("saveScanHistory")) editor.putBoolean(KEY_SAVE_HISTORY, obj.optBoolean("saveScanHistory"))
        putEnumIfValid<HistorySortOrder>(obj, "defaultSortOrder", KEY_DEFAULT_SORT, editor)
        if (obj.has("confirmBeforeDelete")) editor.putBoolean(KEY_CONFIRM_DELETE, obj.optBoolean("confirmBeforeDelete"))
        if (obj.has("csvIncludeInventoryColumns")) editor.putBoolean(KEY_CSV_INVENTORY, obj.optBoolean("csvIncludeInventoryColumns"))
        if (obj.has("csvIncludeUtf8Bom")) editor.putBoolean(KEY_CSV_BOM, obj.optBoolean("csvIncludeUtf8Bom"))
        putEnumIfValid<AppLanguageOption>(obj, "appLanguage", KEY_APP_LANGUAGE, editor)
        putEnumIfValid<ScanSensitivityOption>(obj, "scanSensitivity", KEY_SCAN_SENSITIVITY, editor)
        if (obj.has("minBarcodeSizePercent")) editor.putInt(KEY_MIN_BARCODE_SIZE, obj.optInt("minBarcodeSizePercent").coerceIn(0, 40))
        putEnumIfValid<ScanAreaModeOption>(obj, "scanAreaMode", KEY_SCAN_AREA_MODE, editor)
        if (obj.has("scanRegionScale")) editor.putFloat(KEY_SCAN_REGION_SCALE, obj.optDouble("scanRegionScale", 0.64).toFloat().coerceIn(0.4f, 0.9f))
        if (obj.has("scanRegionOffsetX")) editor.putFloat(KEY_SCAN_REGION_OFFSET_X, obj.optDouble("scanRegionOffsetX", 0.0).toFloat().coerceIn(-0.22f, 0.22f))
        if (obj.has("scanRegionOffsetY")) editor.putFloat(KEY_SCAN_REGION_OFFSET_Y, obj.optDouble("scanRegionOffsetY", 0.0).toFloat().coerceIn(-0.22f, 0.22f))
        if (obj.has("centerOnlyScanning")) editor.putBoolean(KEY_CENTER_ONLY_SCANNING, obj.optBoolean("centerOnlyScanning"))
        if (obj.has("scanDistanceGuidance")) editor.putBoolean(KEY_SCAN_DISTANCE_GUIDANCE, obj.optBoolean("scanDistanceGuidance"))
        if (obj.has("autoZoomThresholdPercent")) editor.putInt(KEY_AUTO_ZOOM_THRESHOLD, obj.optInt("autoZoomThresholdPercent").coerceIn(0, 30))
        if (obj.has("maxAutoZoom")) editor.putFloat(KEY_MAX_AUTO_ZOOM, obj.optDouble("maxAutoZoom", 3.0).toFloat().coerceIn(1.5f, 5f))
        if (obj.has("scanStabilization")) editor.putBoolean(KEY_SCAN_STABILIZATION, obj.optBoolean("scanStabilization"))
        if (obj.has("detectionDelayMs")) editor.putInt(KEY_DETECTION_DELAY_MS, obj.optInt("detectionDelayMs").coerceIn(0, 1000))
        putEnumIfValid<ScannerFrameStyleOption>(obj, "scannerFrameStyle", KEY_SCANNER_FRAME_STYLE, editor)
        putEnumIfValid<ScannerFrameColorOption>(obj, "scannerFrameColor", KEY_SCANNER_FRAME_COLOR, editor)
        if (obj.has("scannerFrameOpacity")) editor.putFloat(KEY_SCANNER_FRAME_OPACITY, obj.optDouble("scannerFrameOpacity", 1.0).toFloat().coerceIn(0.3f, 1.0f))
        putEnumIfValid<ScanLineStyleOption>(obj, "scanLineStyle", KEY_SCAN_LINE_STYLE, editor)
        putEnumIfValid<ScanLineSpeedOption>(obj, "scanLineSpeed", KEY_SCAN_LINE_SPEED, editor)
        if (obj.has("scannerDimmingAlpha")) editor.putFloat(KEY_SCANNER_DIMMING_ALPHA, obj.optDouble("scannerDimmingAlpha", 0.53).toFloat().coerceIn(0f, 0.85f))
        if (obj.has("showScannerInstructions")) editor.putBoolean(KEY_SHOW_SCANNER_INSTRUCTIONS, obj.optBoolean("showScannerInstructions"))
        putEnumIfValid<ScannerControlPlacementOption>(obj, "scannerControlPlacement", KEY_SCANNER_CONTROL_PLACEMENT, editor)
        putEnumIfValid<ScannerPreviewRatioOption>(obj, "scannerPreviewRatio", KEY_SCANNER_PREVIEW_RATIO, editor)
        putEnumIfValid<ScannerScreenTimeoutOption>(obj, "scannerScreenTimeout", KEY_SCANNER_SCREEN_TIMEOUT, editor)
        if (obj.has("defaultExposureIndex")) editor.putInt(KEY_DEFAULT_EXPOSURE, obj.optInt("defaultExposureIndex").coerceIn(-4, 4))
        if (obj.has("focusLockEnabled")) editor.putBoolean(KEY_FOCUS_LOCK, obj.optBoolean("focusLockEnabled"))
        if (obj.has("exposureLockEnabled")) editor.putBoolean(KEY_EXPOSURE_LOCK, obj.optBoolean("exposureLockEnabled"))
        putEnumIfValid<CameraResolutionOption>(obj, "cameraResolution", KEY_CAMERA_RESOLUTION, editor)
        if (obj.has("frameProcessingFps")) editor.putInt(KEY_FRAME_FPS, obj.optInt("frameProcessingFps", 10).coerceIn(5, 20))
        if (obj.has("rememberLastCameraSide")) editor.putBoolean(KEY_REMEMBER_CAMERA_SIDE, obj.optBoolean("rememberLastCameraSide"))
        if (obj.has("startWithControlsOpen")) editor.putBoolean(KEY_START_CONTROLS_OPEN, obj.optBoolean("startWithControlsOpen"))
        if (obj.has("cameraStabilizationEnabled")) editor.putBoolean(KEY_CAMERA_STABILIZATION, obj.optBoolean("cameraStabilizationEnabled"))
        if (obj.has("lowLightThreshold")) editor.putInt(KEY_LOW_LIGHT_THRESHOLD, obj.optInt("lowLightThreshold", 42).coerceIn(20, 90))
        if (obj.has("autoFlashlightMode")) editor.putBoolean(KEY_AUTO_FLASHLIGHT, obj.optBoolean("autoFlashlightMode"))
        putEnumIfValid<QrErrorCorrection>(obj, "defaultQrErrorCorrection", KEY_DEFAULT_EC, editor)
        if (obj.has("defaultExportSizePx")) editor.putInt(KEY_DEFAULT_EXPORT_SIZE, obj.optInt("defaultExportSizePx", 1024).coerceIn(512, 2048))
        putEnumIfValid<QrExportFormatOption>(obj, "defaultExportFormat", KEY_DEFAULT_EXPORT_FORMAT, editor)
        if (obj.has("defaultQrForegroundArgb")) editor.putInt(KEY_DEFAULT_QR_FG, obj.optInt("defaultQrForegroundArgb"))
        if (obj.has("defaultQrBackgroundArgb")) editor.putInt(KEY_DEFAULT_QR_BG, obj.optInt("defaultQrBackgroundArgb"))
        if (obj.has("defaultLogoSizePercent")) editor.putInt(KEY_DEFAULT_LOGO_SIZE, obj.optInt("defaultLogoSizePercent", 21).coerceIn(14, 28))
        if (obj.has("defaultQuietZoneModules")) editor.putInt(KEY_DEFAULT_QUIET_ZONE, obj.optInt("defaultQuietZoneModules", 2).coerceIn(1, 6))
        if (obj.has("showContentLengthWarning")) editor.putBoolean(KEY_SHOW_LENGTH_WARNING, obj.optBoolean("showContentLengthWarning"))
        if (obj.has("showContrastWarning")) editor.putBoolean(KEY_SHOW_CONTRAST_WARNING, obj.optBoolean("showContrastWarning"))
        if (obj.has("printScalePercent")) editor.putInt(KEY_PRINT_SCALE, obj.optInt("printScalePercent", 65).coerceIn(40, 90))
        if (obj.has("printCopiesPerPage")) editor.putInt(KEY_PRINT_COPIES, obj.optInt("printCopiesPerPage", 1).let { if (it in listOf(1, 2, 4)) it else 1 })
        if (obj.has("printIncludeCaption")) editor.putBoolean(KEY_PRINT_CAPTION, obj.optBoolean("printIncludeCaption"))
        if (obj.has("batchDeduplicate")) editor.putBoolean(KEY_BATCH_DEDUPLICATE, obj.optBoolean("batchDeduplicate"))
        if (obj.has("batchDefaultPrefix")) editor.putString(KEY_BATCH_PREFIX, obj.optString("batchDefaultPrefix", "qr").ifBlank { "qr" })
        putEnumIfValid<QrExportFormatOption>(obj, "batchExportFormat", KEY_BATCH_EXPORT_FORMAT, editor)
        if (obj.has("batchExportSizePx")) editor.putInt(KEY_BATCH_EXPORT_SIZE, obj.optInt("batchExportSizePx", 1024).coerceIn(512, 2048))
        if (obj.has("historyRetentionDays")) editor.putInt(KEY_HISTORY_RETENTION_DAYS, obj.optInt("historyRetentionDays").coerceAtLeast(0))
        if (obj.has("historyMaxItems")) editor.putInt(KEY_HISTORY_MAX_ITEMS, obj.optInt("historyMaxItems").coerceAtLeast(0))
        putEnumIfValid<HistoryGroupingOption>(obj, "historyGrouping", KEY_HISTORY_GROUPING, editor)
        putEnumIfValid<HistoryDensityOption>(obj, "historyDensity", KEY_HISTORY_DENSITY, editor)
        putEnumIfValid<HistoryExportFormatOption>(obj, "defaultHistoryExportFormat", KEY_HISTORY_EXPORT_FORMAT, editor)
        obj.optJSONArray("excludedSensitiveTypes")?.let { arr ->
            val set = (0 until arr.length()).mapNotNull { i ->
                ContentType.entries.firstOrNull { it.name == arr.optString(i) }?.name
            }.toSet()
            editor.putStringSet(KEY_EXCLUDED_SENSITIVE_TYPES, set)
        }
        if (obj.has("deletionProtectionThreshold")) editor.putInt(KEY_DELETION_THRESHOLD, obj.optInt("deletionProtectionThreshold", 5).coerceIn(1, 20))
        if (obj.has("normalizeScannedUrls")) editor.putBoolean(KEY_NORMALIZE_URLS, obj.optBoolean("normalizeScannedUrls"))
        if (obj.has("showUrlPreviewCard")) editor.putBoolean(KEY_SHOW_URL_PREVIEW, obj.optBoolean("showUrlPreviewCard"))
        obj.optJSONArray("enabledResultActions")?.let { arr ->
            val set = (0 until arr.length()).mapNotNull { i ->
                ResultActionType.entries.firstOrNull { it.name == arr.optString(i) }?.name
            }.toSet()
            if (set.isNotEmpty()) editor.putStringSet(KEY_ENABLED_RESULT_ACTIONS, set)
        }
        putEnumIfValid<DefaultResultActionOption>(obj, "defaultResultAction", KEY_DEFAULT_RESULT_ACTION, editor)
        putEnumIfValid<CopyFormatOption>(obj, "copyFormat", KEY_COPY_FORMAT, editor)
        if (obj.has("autoLabelResults")) editor.putBoolean(KEY_AUTO_LABEL_RESULTS, obj.optBoolean("autoLabelResults"))
        if (obj.has("compactStructuredResultText")) editor.putBoolean(KEY_COMPACT_STRUCTURED_TEXT, obj.optBoolean("compactStructuredResultText"))
        obj.optJSONArray("enabledContactFields")?.let { arr ->
            val set = (0 until arr.length()).mapNotNull { i ->
                ContactFieldOption.entries.firstOrNull { it.name == arr.optString(i) }?.name
            }.toSet()
            if (set.isNotEmpty()) editor.putStringSet(KEY_ENABLED_CONTACT_FIELDS, set)
        }
        if (obj.has("showWifiDetailsBeforeConnect")) editor.putBoolean(KEY_WIFI_PREVIEW_BEFORE_CONNECT, obj.optBoolean("showWifiDetailsBeforeConnect"))
        if (obj.has("enableProductLookup")) editor.putBoolean(KEY_ENABLE_PRODUCT_LOOKUP, obj.optBoolean("enableProductLookup"))
        putEnumIfValid<LinkOpeningModeOption>(obj, "linkOpeningMode", KEY_LINK_OPENING_MODE, editor)
        if (obj.has("confirmSuspiciousLinks")) editor.putBoolean(KEY_CONFIRM_SUSPICIOUS_LINKS, obj.optBoolean("confirmSuspiciousLinks"))
        putEnumIfValid<ClipboardPrivacyModeOption>(obj, "clipboardPrivacyMode", KEY_CLIPBOARD_PRIVACY_MODE, editor)
        if (obj.has("clipboardAutoClearSeconds")) editor.putInt(KEY_CLIPBOARD_AUTO_CLEAR_SEC, obj.optInt("clipboardAutoClearSeconds").coerceIn(0, 120))
        if (obj.has("privateScanningMode")) editor.putBoolean(KEY_PRIVATE_SCANNING, obj.optBoolean("privateScanningMode"))
        if (obj.has("appLockEnabled")) editor.putBoolean(KEY_APP_LOCK_ENABLED, obj.optBoolean("appLockEnabled"))
        if (obj.has("maskSensitiveResults")) editor.putBoolean(KEY_MASK_SENSITIVE_RESULTS, obj.optBoolean("maskSensitiveResults"))
        if (obj.has("exportPrivacyWarning")) editor.putBoolean(KEY_EXPORT_PRIVACY_WARNING, obj.optBoolean("exportPrivacyWarning"))
        putEnumIfValid<AccentColorOption>(obj, "accentColor", KEY_ACCENT_COLOR, editor)
        putEnumIfValid<DockTabOrderOption>(obj, "dockTabOrder", KEY_DOCK_TAB_ORDER, editor)
        putEnumIfValid<PrimaryDockTab>(obj, "defaultStartupTab", KEY_DEFAULT_STARTUP_TAB, editor)
        putEnumIfValid<NavigationLayoutModeOption>(obj, "navigationLayoutMode", KEY_NAV_LAYOUT_MODE, editor)
        putEnumIfValid<AppFontStyleOption>(obj, "fontStyle", KEY_FONT_STYLE, editor)
        putEnumIfValid<ButtonSizeOption>(obj, "buttonSize", KEY_BUTTON_SIZE, editor)
        putEnumIfValid<HapticPatternOption>(obj, "hapticPattern", KEY_HAPTIC_PATTERN, editor)
        putEnumIfValid<AnimationIntensityOption>(obj, "animationIntensity", KEY_ANIMATION_INTENSITY, editor)
        if (obj.has("highContrastMode")) editor.putBoolean(KEY_HIGH_CONTRAST, obj.optBoolean("highContrastMode"))
        putEnumIfValid<PerformanceProfileOption>(obj, "performanceProfile", KEY_PERFORMANCE_PROFILE, editor)
        putEnumIfValid<DecoderModeOption>(obj, "decoderMode", KEY_DECODER_MODE, editor)
        if (obj.has("decoderFallbackEnabled")) editor.putBoolean(KEY_DECODER_FALLBACK, obj.optBoolean("decoderFallbackEnabled"))
        if (obj.has("offlineOnlyMode")) editor.putBoolean(KEY_OFFLINE_ONLY, obj.optBoolean("offlineOnlyMode"))
        putEnumIfValid<NetworkLookupPolicyOption>(obj, "networkLookupPolicy", KEY_NETWORK_POLICY, editor)
        if (obj.has("autoClearTempCacheOnExit")) editor.putBoolean(KEY_AUTO_CLEAR_CACHE_EXIT, obj.optBoolean("autoClearTempCacheOnExit"))
        putEnumIfValid<ScannerScanMode>(obj, "scanMode", KEY_SCAN_MODE, editor)
        if (obj.has("continuousScanMode")) editor.putBoolean(KEY_CONTINUOUS_SCAN_MODE, obj.optBoolean("continuousScanMode"))
        if (obj.has("enhanced360Mode")) editor.putBoolean(KEY_ENHANCED_360_MODE, obj.optBoolean("enhanced360Mode"))
        if (obj.has("lowLightTorchSuggestion")) editor.putBoolean(KEY_LOW_LIGHT_SUGGESTION, obj.optBoolean("lowLightTorchSuggestion"))
        if (obj.has("precisionZoomDefault")) editor.putBoolean(KEY_PRECISION_ZOOM_DEFAULT, obj.optBoolean("precisionZoomDefault"))
        if (obj.has("zoomDialExpandedDefault")) editor.putBoolean(KEY_ZOOM_DIAL_EXPANDED_DEFAULT, obj.optBoolean("zoomDialExpandedDefault"))
    }

    private inline fun <reified E : Enum<E>> putEnumIfValid(
        obj: JSONObject,
        jsonKey: String,
        prefKey: String,
        editor: SharedPreferences.Editor
    ) {
        val raw = obj.optString(jsonKey, "")
        if (raw.isNotEmpty()) {
            enumValues<E>().firstOrNull { it.name == raw }?.let {
                editor.putString(prefKey, it.name)
            }
        }
    }

    private inline fun <reified E : Enum<E>> enumOrDefault(raw: String?, default: E): E {
        if (raw.isNullOrBlank()) return default
        return enumValues<E>().firstOrNull { it.name == raw } ?: default
    }

    private suspend inline fun edit(crossinline block: (SharedPreferences.Editor) -> Unit) {
        withContext(Dispatchers.IO) {
            val editor = prefs.edit()
            block(editor)
            editor.commit()
            _preferences.value = readSnapshot()
        }
    }

    companion object {
        private const val PREFS_NAME = "qrlens_prefs"
        private const val DEFAULT_LOGO_FILENAME = "default_qr_logo.png"

        // Existing Keys
        private const val KEY_HAS_COMPLETED_WELCOME = "has_completed_welcome"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_SCANNER_ANIMATION = "scanner_animation_enabled"
        private const val KEY_ENABLED_FORMATS = "enabled_formats"
        private const val KEY_AUTO_SCAN = "auto_scan"
        private const val KEY_DUPLICATE_COOLDOWN_SEC = "duplicate_cooldown_sec"
        private const val KEY_DEFAULT_FLASHLIGHT = "default_flashlight"
        private const val KEY_VIBRATE_ON_SCAN = "vibrate_on_scan"
        private const val KEY_HAPTIC_INTENSITY = "haptic_intensity"
        private const val KEY_BEEP_ON_SCAN = "beep_on_scan"
        private const val KEY_DEFAULT_ZOOM = "default_zoom"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_SAVE_HISTORY = "save_history"
        private const val KEY_DEFAULT_SORT = "default_sort"
        private const val KEY_CONFIRM_DELETE = "confirm_delete"
        private const val KEY_CSV_INVENTORY = "csv_inventory"
        private const val KEY_CSV_BOM = "csv_bom"
        private const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_MY_NAME = "my_contact_name"
        private const val KEY_MY_ORG = "my_contact_org"
        private const val KEY_MY_PHONE = "my_contact_phone"
        private const val KEY_MY_EMAIL = "my_contact_email"
        private const val KEY_MY_ADDRESS = "my_contact_address"
        private const val KEY_MY_WEBSITE = "my_contact_website"
        private const val KEY_RECENT_GEN_TYPES = "recent_generator_types"

        // Group A
        private const val KEY_SCAN_SENSITIVITY = "scan_sensitivity"
        private const val KEY_MIN_BARCODE_SIZE = "min_barcode_size_pct"
        private const val KEY_SCAN_AREA_MODE = "scan_area_mode"
        private const val KEY_SCAN_REGION_SCALE = "scan_region_scale"
        private const val KEY_SCAN_REGION_OFFSET_X = "scan_region_offset_x"
        private const val KEY_SCAN_REGION_OFFSET_Y = "scan_region_offset_y"
        private const val KEY_CENTER_ONLY_SCANNING = "center_only_scanning"
        private const val KEY_SCAN_DISTANCE_GUIDANCE = "scan_distance_guidance"
        private const val KEY_AUTO_ZOOM_THRESHOLD = "auto_zoom_threshold"
        private const val KEY_MAX_AUTO_ZOOM = "max_auto_zoom"
        private const val KEY_SCAN_STABILIZATION = "scan_stabilization"
        private const val KEY_DETECTION_DELAY_MS = "detection_delay_ms"

        // Group B
        private const val KEY_SCANNER_FRAME_STYLE = "scanner_frame_style"
        private const val KEY_SCANNER_FRAME_COLOR = "scanner_frame_color"
        private const val KEY_SCANNER_FRAME_OPACITY = "scanner_frame_opacity"
        private const val KEY_SCAN_LINE_STYLE = "scan_line_style"
        private const val KEY_SCAN_LINE_SPEED = "scan_line_speed"
        private const val KEY_SCANNER_DIMMING_ALPHA = "scanner_dimming_alpha"
        private const val KEY_SHOW_SCANNER_INSTRUCTIONS = "show_scanner_instructions"
        private const val KEY_SCANNER_CONTROL_PLACEMENT = "scanner_control_placement"
        private const val KEY_SCANNER_PREVIEW_RATIO = "scanner_preview_ratio"
        private const val KEY_SCANNER_SCREEN_TIMEOUT = "scanner_screen_timeout"

        // Group C
        private const val KEY_DEFAULT_EXPOSURE = "default_exposure_idx"
        private const val KEY_FOCUS_LOCK = "focus_lock_enabled"
        private const val KEY_EXPOSURE_LOCK = "exposure_lock_enabled"
        private const val KEY_CAMERA_RESOLUTION = "camera_resolution"
        private const val KEY_FRAME_FPS = "frame_processing_fps"
        private const val KEY_REMEMBER_CAMERA_SIDE = "remember_camera_side"
        private const val KEY_LAST_FRONT_CAMERA = "last_used_front_camera"
        private const val KEY_START_CONTROLS_OPEN = "start_with_controls_open"
        private const val KEY_CAMERA_STABILIZATION = "camera_stabilization"
        private const val KEY_LOW_LIGHT_THRESHOLD = "low_light_threshold"
        private const val KEY_AUTO_FLASHLIGHT = "auto_flashlight_mode"

        // Group D
        private const val KEY_DEFAULT_EC = "default_qr_ec"
        private const val KEY_DEFAULT_EXPORT_SIZE = "default_export_size"
        private const val KEY_DEFAULT_EXPORT_FORMAT = "default_export_format"
        private const val KEY_DEFAULT_QR_FG = "default_qr_fg"
        private const val KEY_DEFAULT_QR_BG = "default_qr_bg"
        private const val KEY_DEFAULT_LOGO_ENABLED = "default_logo_enabled"
        private const val KEY_DEFAULT_LOGO_SIZE = "default_logo_size"
        private const val KEY_DEFAULT_QUIET_ZONE = "default_quiet_zone"
        private const val KEY_SHOW_LENGTH_WARNING = "show_length_warning"
        private const val KEY_SHOW_CONTRAST_WARNING = "show_contrast_warning"
        private const val KEY_PRINT_SCALE = "print_scale_pct"
        private const val KEY_PRINT_COPIES = "print_copies_page"
        private const val KEY_PRINT_CAPTION = "print_include_caption"

        // Group E
        private const val KEY_BATCH_DEDUPLICATE = "batch_deduplicate"
        private const val KEY_BATCH_PREFIX = "batch_default_prefix"
        private const val KEY_BATCH_EXPORT_FORMAT = "batch_export_format"
        private const val KEY_BATCH_EXPORT_SIZE = "batch_export_size"

        // Group F
        private const val KEY_HISTORY_RETENTION_DAYS = "history_retention_days"
        private const val KEY_HISTORY_MAX_ITEMS = "history_max_items"
        private const val KEY_HISTORY_GROUPING = "history_grouping"
        private const val KEY_HISTORY_DENSITY = "history_density"
        private const val KEY_HISTORY_EXPORT_FORMAT = "default_history_export_format"
        private const val KEY_EXCLUDED_SENSITIVE_TYPES = "excluded_sensitive_types"
        private const val KEY_DELETION_THRESHOLD = "deletion_protection_threshold"

        // Group G
        private const val KEY_NORMALIZE_URLS = "normalize_scanned_urls"
        private const val KEY_SHOW_URL_PREVIEW = "show_url_preview_card"
        private const val KEY_ENABLED_RESULT_ACTIONS = "enabled_result_actions"
        private const val KEY_DEFAULT_RESULT_ACTION = "default_result_action"
        private const val KEY_COPY_FORMAT = "copy_format"
        private const val KEY_AUTO_LABEL_RESULTS = "auto_label_results"
        private const val KEY_COMPACT_STRUCTURED_TEXT = "compact_structured_result_text"
        private const val KEY_ENABLED_CONTACT_FIELDS = "enabled_contact_fields"
        private const val KEY_WIFI_PREVIEW_BEFORE_CONNECT = "wifi_details_before_connect"
        private const val KEY_ENABLE_PRODUCT_LOOKUP = "enable_product_lookup"

        // Group H
        private const val KEY_LINK_OPENING_MODE = "link_opening_mode"
        private const val KEY_CONFIRM_SUSPICIOUS_LINKS = "confirm_suspicious_links"
        private const val KEY_CLIPBOARD_PRIVACY_MODE = "clipboard_privacy_mode"
        private const val KEY_CLIPBOARD_AUTO_CLEAR_SEC = "clipboard_auto_clear_sec"
        private const val KEY_PRIVATE_SCANNING = "private_scanning_mode"
        private const val KEY_APP_LOCK_ENABLED = "app_lock_enabled"
        private const val KEY_MASK_SENSITIVE_RESULTS = "mask_sensitive_results"
        private const val KEY_EXPORT_PRIVACY_WARNING = "export_privacy_warning"

        // Group I
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_APP_ICON = "app_icon_variant"
        private const val KEY_DOCK_TAB_ORDER = "dock_tab_order"
        private const val KEY_DEFAULT_STARTUP_TAB = "default_startup_tab"
        private const val KEY_NAV_LAYOUT_MODE = "navigation_layout_mode"
        private const val KEY_FONT_STYLE = "font_style"
        private const val KEY_BUTTON_SIZE = "button_size"
        private const val KEY_HAPTIC_PATTERN = "haptic_pattern"
        private const val KEY_ANIMATION_INTENSITY = "animation_intensity"
        private const val KEY_HIGH_CONTRAST = "high_contrast_mode"

        // Group J
        private const val KEY_PERFORMANCE_PROFILE = "performance_profile"
        private const val KEY_DECODER_MODE = "decoder_mode"
        private const val KEY_DECODER_FALLBACK = "decoder_fallback_enabled"
        private const val KEY_OFFLINE_ONLY = "offline_only_mode"
        private const val KEY_NETWORK_POLICY = "network_lookup_policy"
        private const val KEY_AUTO_CLEAR_CACHE_EXIT = "auto_clear_temp_cache_exit"

        // v1.2-dev
        private const val KEY_SCAN_MODE = "scanner_scan_mode"
        private const val KEY_CONTINUOUS_SCAN_MODE = "continuous_scan_mode"
        private const val KEY_ENHANCED_360_MODE = "enhanced_360_mode"
        private const val KEY_LOW_LIGHT_SUGGESTION = "low_light_torch_suggestion"
        private const val KEY_PRECISION_ZOOM_DEFAULT = "precision_zoom_default"
        private const val KEY_ZOOM_DIAL_EXPANDED_DEFAULT = "zoom_dial_expanded_default"
    }
}
