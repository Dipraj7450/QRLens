package com.qrlens.dip.settings

import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.navigation.PrimaryDockTab

// Existing Core Enums
enum class ThemeModeOption(val label: String) {
    SYSTEM("System Default"),
    DARK("Charcoal Dark"),
    LIGHT("Minimal Light")
}

enum class HistorySortOrder(val label: String) {
    NEWEST_FIRST("Newest First"),
    OLDEST_FIRST("Oldest First"),
    TITLE_AZ("Title (A–Z)")
}

enum class AppLanguageOption(val label: String, val tag: String) {
    SYSTEM("System Default", "system"),
    ENGLISH("English", "en"),
    SPANISH("Español", "es"),
    GERMAN("Deutsch", "de"),
    JAPANESE("日本語", "ja")
}

enum class TextScaleOption(val label: String, val multiplier: Float) {
    COMPACT("Compact", 0.90f),
    DEFAULT("Default", 1.0f),
    LARGE("Large", 1.15f)
}

enum class HapticIntensityOption(val label: String, val durationMs: Long, val amplitude: Int) {
    OFF("Off", 0L, 0),
    LIGHT("Light", 28L, 80),
    MEDIUM("Medium", 55L, 160),
    STRONG("Strong", 90L, 255)
}

// Group A: Advanced Scanner Settings
enum class ScanSensitivityOption(val label: String, val zxingTryHarder: Boolean, val scaleFactor: Float) {
    LOW("Low (Fast)", false, 0.85f),
    NORMAL("Normal", true, 1.0f),
    HIGH("High (Small/Dense)", true, 1.35f)
}

enum class ScanAreaModeOption(val label: String) {
    FULL_FRAME("Full Frame"),
    SCAN_REGION("Scan Region Only")
}

enum class ScannerScanMode(val label: String, val shortLabel: String) {
    ALL_FORMATS("All Formats", "All"),
    QR_ONLY("QR Codes Only", "QR Only"),
    BARCODE_ONLY("1D Barcodes Only", "1D Barcodes"),
    SMART_AUTO("Smart Auto", "Smart Auto")
}

// Group B: Scanner Interface Customization
enum class ScannerFrameStyleOption(val label: String) {
    CORNERS_ONLY("Corners Only"),
    SQUARE("Sharp Square"),
    ROUNDED("Rounded Frame"),
    MINIMAL("Minimal Hairline")
}

enum class ScannerFrameColorOption(val label: String, val argb: Int?) {
    ACCENT_SYNC("Sync Accent", null),
    YELLOW("Electric Yellow", 0xFFFFC928.toInt()),
    WHITE("Pure White", 0xFFFFFFFF.toInt()),
    GREEN("Emerald Green", 0xFF2EAD6B.toInt()),
    CYAN("Sky Cyan", 0xFF29B6F6.toInt()),
    CORAL("Coral Orange", 0xFFFF7043.toInt())
}

enum class ScanLineStyleOption(val label: String) {
    SIMPLE("Simple Line"),
    GRADIENT("Gradient Sweep"),
    PULSE("Subtle Pulse"),
    NONE("Hidden")
}

enum class ScanLineSpeedOption(val label: String, val durationMs: Int) {
    SLOW("Slow", 3200),
    NORMAL("Normal", 2200),
    FAST("Fast", 1250)
}

enum class ScannerControlPlacementOption(val label: String) {
    SPLIT("Top & Bottom Split"),
    COMPACT_BOTTOM("Compact Bottom"),
    LEFT_HANDED("Left-Handed"),
    RIGHT_HANDED("Right-Handed")
}

enum class ScannerPreviewRatioOption(val label: String) {
    FULL_FIT("Full Viewport"),
    RATIO_16_9("16:9 Widescreen"),
    RATIO_4_3("4:3 Classic")
}

enum class ScannerScreenTimeoutOption(val label: String, val timeoutMs: Long) {
    KEEP_ON("Keep Always On", -1L),
    ONE_MIN("Dim After 1 Min", 60_000L),
    THREE_MIN("Dim After 3 Min", 180_000L),
    FIVE_MIN("Dim After 5 Min", 300_000L),
    SYSTEM_DEFAULT("Follow System", 0L)
}

// Group C: Pro Camera Controls
enum class CameraResolutionOption(val label: String, val targetWidth: Int, val targetHeight: Int) {
    BATTERY_480P("Battery Saver (480p)", 640, 480),
    BALANCED_720P("Balanced (720p)", 1280, 720),
    HIGH_1080P("High Detail (1080p)", 1920, 1080)
}

// Group D & E: Generator & Export Formats
enum class QrExportFormatOption(val label: String, val extension: String, val mimeType: String) {
    PNG("PNG (Lossless)", "png", "image/png"),
    JPEG("JPEG (Compact)", "jpg", "image/jpeg"),
    WEBP("WebP (Modern)", "webp", "image/webp"),
    SVG("SVG (Vector)", "svg", "image/svg+xml")
}

// Group F: History Management
enum class HistoryRetentionOption(val label: String, val days: Int) {
    NEVER("Keep Forever", 0),
    DAYS_7("7 Days", 7),
    DAYS_30("30 Days", 30),
    DAYS_90("90 Days", 90),
    DAYS_365("1 Year", 365)
}

enum class HistoryMaxItemsOption(val label: String, val maxCount: Int) {
    UNLIMITED("Unlimited", 0),
    LIMIT_100("100 Items", 100),
    LIMIT_500("500 Items", 500),
    LIMIT_1000("1,000 Items", 1000),
    LIMIT_5000("5,000 Items", 5000)
}

enum class HistoryGroupingOption(val label: String) {
    NONE("No Grouping"),
    DATE("By Date"),
    CONTENT_TYPE("By Content Type"),
    SESSION("By Batch Session")
}

enum class HistoryDensityOption(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact")
}

enum class HistoryExportFormatOption(val label: String, val extension: String) {
    CSV("CSV Spreadsheet", "csv"),
    JSON("JSON Archive", "json")
}

// Group G: Result Processing & Smart Actions
enum class ResultActionType(val label: String) {
    PRIMARY_INTENT("Open / Connect"),
    WEB_SEARCH("Web Search"),
    COPY("Copy Value"),
    SHARE("Share"),
    FAVORITE("Favorite"),
    NOTES("Notes & Inventory"),
    CREATE_QR("Recreate QR")
}

enum class DefaultResultActionOption(val label: String) {
    SMART_PRIMARY("Smart Type Action"),
    COPY_VALUE("Copy Content"),
    SHARE_VALUE("Share Content"),
    ASK_ALWAYS("Show All Equal")
}

enum class CopyFormatOption(val label: String) {
    RAW("Raw Value"),
    FORMATTED("Human-Formatted"),
    LABELED("Labeled Metadata")
}

enum class ContactFieldOption(val label: String) {
    NAME("Full Name"),
    ORGANIZATION("Organization"),
    PHONE("Phone"),
    EMAIL("Email"),
    ADDRESS("Address"),
    WEBSITE("Website")
}

// Group H: Security & Privacy
enum class LinkOpeningModeOption(val label: String) {
    CONFIRM_DIALOG("Ask Before Opening"),
    IN_APP_PREVIEW_SHEET("Inspect Sheet First"),
    DIRECT_CUSTOM_TAB("Direct Open (Safe Links)")
}

enum class ClipboardPrivacyModeOption(val label: String) {
    MANUAL_ONLY("Manual Copy Only"),
    AUTO_COPY_SAFE("Auto-Copy Non-Sensitive"),
    AUTO_COPY_ALL("Auto-Copy All Scans")
}

// Group I: Personalization, UI & Accessibility
enum class AccentColorOption(
    val label: String,
    val primaryArgb: Long,
    val onPrimaryArgb: Long,
    val lightPrimaryArgb: Long = primaryArgb
) {
    ELECTRIC_YELLOW("Electric Yellow", 0xFFFFC928L, 0xFF191919L, 0xFFE5AD00L),
    AMBER_GOLD("Amber Gold", 0xFFFFAB00L, 0xFF191919L, 0xFFD68900L),
    MINT_EMERALD("Mint Emerald", 0xFF2EAD6BL, 0xFF0A1F14L, 0xFF1E8E54L),
    SKY_CYAN("Sky Cyan", 0xFF29B6F6L, 0xFF071D2BL, 0xFF0288D1L),
    CORAL_ORANGE("Coral Orange", 0xFFFF7043L, 0xFF210C05L, 0xFFE64A19L),
    VIOLET_SPARK("Violet Spark", 0xFFB388FFL, 0xFF190F2BL, 0xFF7C4DFFL)
}

enum class AppIconVariantOption(
    val label: String,
    val aliasClassName: String
) {
    CLASSIC("Classic Charcoal", "com.qrlens.dip.LauncherClassic"),
    STEALTH("Stealth Dark", "com.qrlens.dip.LauncherStealth"),
    HIGH_CONTRAST("High-Contrast Gold", "com.qrlens.dip.LauncherContrast"),
    LIGHT("Minimal Light", "com.qrlens.dip.LauncherLight")
}

enum class DockTabOrderOption(val label: String, val tabs: List<PrimaryDockTab>) {
    CREATE_SCAN_HISTORY("Create • Scan • History", listOf(PrimaryDockTab.CREATE, PrimaryDockTab.SCAN, PrimaryDockTab.HISTORY)),
    HISTORY_SCAN_CREATE("History • Scan • Create", listOf(PrimaryDockTab.HISTORY, PrimaryDockTab.SCAN, PrimaryDockTab.CREATE)),
    SCAN_CREATE_HISTORY("Scan • Create • History", listOf(PrimaryDockTab.SCAN, PrimaryDockTab.CREATE, PrimaryDockTab.HISTORY))
}

enum class NavigationLayoutModeOption(val label: String) {
    AUTO_ADAPTIVE("Auto Adaptive"),
    HOLLOW_DOCK("Floating Hollow Dock"),
    COMPACT_RAIL("Compact Side Rail")
}

enum class AppFontStyleOption(val label: String) {
    SYSTEM_SANS("System Sans"),
    ROUNDED("Condensed Clean"),
    MONOSPACE("Monospace Tech"),
    SERIF("Editorial Serif")
}

enum class ButtonSizeOption(val label: String, val minHeightDp: Int, val verticalPadDp: Int) {
    COMFORTABLE("Comfortable", 48, 12),
    COMPACT("Compact", 48, 8)
}

enum class HapticPatternOption(val label: String) {
    SINGLE_TAP("Single Pulse"),
    DOUBLE_PULSE("Double Tap"),
    CRISP_TICK("Crisp Tick")
}

enum class AnimationIntensityOption(val label: String) {
    FULL("Full Motion"),
    REDUCED("Reduced"),
    MINIMAL("Minimal (Instant)")
}

// Group J: Performance, Engine & Network
enum class PerformanceProfileOption(val label: String, val summary: String) {
    BALANCED("Balanced", "720p • 10 FPS • Hybrid engine"),
    BATTERY_SAVER("Battery Saver", "480p • 5 FPS • Reduced motion • No auto-zoom"),
    HIGH_PERFORMANCE("High Performance", "1080p • 20 FPS • High sensitivity • Hybrid"),
    COMPATIBILITY("Compatibility", "720p • 10 FPS • ZXing Pure • Safe focus"),
    CUSTOM("Custom", "User-configured hardware settings")
}

enum class DecoderModeOption(val label: String) {
    HYBRID("Hybrid (ML Kit + ZXing)"),
    MLKIT_ONLY("ML Kit Fast Engine"),
    ZXING_ONLY("ZXing Pure Offline")
}

enum class NetworkLookupPolicyOption(val label: String) {
    ANY_NETWORK("Allow Any Connection"),
    WIFI_ONLY("Wi-Fi Only")
}

data class MyContactProfile(
    val fullName: String = "",
    val organization: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val website: String = ""
)

data class UserPreferences(
    // Existing Preferences
    val hasCompletedWelcome: Boolean = false,
    val reducedMotion: Boolean = false,
    val scannerAnimationEnabled: Boolean = true,
    val enabledFormats: Set<BarcodeFormatType> = BarcodeFormatType.selectableFormats.toSet(),
    val autoScan: Boolean = true,
    val duplicateCooldownSeconds: Int = 3,
    val defaultFlashlightOn: Boolean = false,
    val vibrateOnScan: Boolean = true,
    val hapticIntensity: HapticIntensityOption = HapticIntensityOption.MEDIUM,
    val beepOnScan: Boolean = false,
    val defaultZoomRatio: Float = 1.0f,
    val themeMode: ThemeModeOption = ThemeModeOption.DARK,
    val textScale: TextScaleOption = TextScaleOption.DEFAULT,
    val saveScanHistory: Boolean = true,
    val defaultSortOrder: HistorySortOrder = HistorySortOrder.NEWEST_FIRST,
    val confirmBeforeDelete: Boolean = true,
    val csvIncludeInventoryColumns: Boolean = true,
    val csvIncludeUtf8Bom: Boolean = true,
    val appLanguage: AppLanguageOption = AppLanguageOption.SYSTEM,
    val myContactProfile: MyContactProfile = MyContactProfile(),
    val recentGeneratorTypes: List<String> = emptyList(),

    // Group A: Advanced Scanner Settings (1-10)
    val scanSensitivity: ScanSensitivityOption = ScanSensitivityOption.NORMAL,
    val minBarcodeSizePercent: Int = 0,
    val scanAreaMode: ScanAreaModeOption = ScanAreaModeOption.FULL_FRAME,
    val scanRegionScale: Float = 0.64f,
    val scanRegionOffsetX: Float = 0f,
    val scanRegionOffsetY: Float = 0f,
    val centerOnlyScanning: Boolean = false,
    val scanDistanceGuidance: Boolean = true,
    val autoZoomThresholdPercent: Int = 14,
    val maxAutoZoom: Float = 3.0f,
    val scanStabilization: Boolean = false,
    val detectionDelayMs: Int = 0,

    // Group B: Scanner Interface Customization (11-20)
    val scannerFrameStyle: ScannerFrameStyleOption = ScannerFrameStyleOption.CORNERS_ONLY,
    val scannerFrameColor: ScannerFrameColorOption = ScannerFrameColorOption.ACCENT_SYNC,
    val scannerFrameOpacity: Float = 1.0f,
    val scanLineStyle: ScanLineStyleOption = ScanLineStyleOption.GRADIENT,
    val scanLineSpeed: ScanLineSpeedOption = ScanLineSpeedOption.NORMAL,
    val scannerDimmingAlpha: Float = 0.53f,
    val showScannerInstructions: Boolean = true,
    val scannerControlPlacement: ScannerControlPlacementOption = ScannerControlPlacementOption.SPLIT,
    val scannerPreviewRatio: ScannerPreviewRatioOption = ScannerPreviewRatioOption.FULL_FIT,
    val scannerScreenTimeout: ScannerScreenTimeoutOption = ScannerScreenTimeoutOption.KEEP_ON,

    // Group C: Pro Camera Controls (21-30)
    val defaultExposureIndex: Int = 0,
    val focusLockEnabled: Boolean = false,
    val exposureLockEnabled: Boolean = false,
    val cameraResolution: CameraResolutionOption = CameraResolutionOption.BALANCED_720P,
    val frameProcessingFps: Int = 10,
    val rememberLastCameraSide: Boolean = false,
    val lastUsedFrontCamera: Boolean = false,
    val startWithControlsOpen: Boolean = false,
    val cameraStabilizationEnabled: Boolean = true,
    val lowLightThreshold: Int = 42,
    val autoFlashlightMode: Boolean = false,

    // Group D: QR Generator Defaults & Printing (31-40)
    val defaultQrErrorCorrection: QrErrorCorrection = QrErrorCorrection.MEDIUM,
    val defaultExportSizePx: Int = 1024,
    val defaultExportFormat: QrExportFormatOption = QrExportFormatOption.PNG,
    val defaultQrForegroundArgb: Int = android.graphics.Color.BLACK,
    val defaultQrBackgroundArgb: Int = android.graphics.Color.WHITE,
    val defaultLogoEnabled: Boolean = false,
    val defaultLogoSizePercent: Int = 21,
    val defaultQuietZoneModules: Int = 2,
    val showContentLengthWarning: Boolean = true,
    val showContrastWarning: Boolean = true,
    val printScalePercent: Int = 65,
    val printCopiesPerPage: Int = 1,
    val printIncludeCaption: Boolean = true,

    // Group E: Batch Preferences (41-50)
    val batchDeduplicate: Boolean = true,
    val batchDefaultPrefix: String = "qr",
    val batchExportFormat: QrExportFormatOption = QrExportFormatOption.PNG,
    val batchExportSizePx: Int = 1024,

    // Group F: History Management (51-60)
    val historyRetentionDays: Int = 0,
    val historyMaxItems: Int = 0,
    val historyGrouping: HistoryGroupingOption = HistoryGroupingOption.NONE,
    val historyDensity: HistoryDensityOption = HistoryDensityOption.COMFORTABLE,
    val defaultHistoryExportFormat: HistoryExportFormatOption = HistoryExportFormatOption.CSV,
    val excludedSensitiveTypes: Set<ContentType> = emptySet(),
    val deletionProtectionThreshold: Int = 5,

    // Group G: Result Processing & Smart Actions (61-70)
    val normalizeScannedUrls: Boolean = true,
    val showUrlPreviewCard: Boolean = true,
    val enabledResultActions: Set<ResultActionType> = ResultActionType.entries.toSet(),
    val defaultResultAction: DefaultResultActionOption = DefaultResultActionOption.SMART_PRIMARY,
    val copyFormat: CopyFormatOption = CopyFormatOption.RAW,
    val autoLabelResults: Boolean = true,
    val compactStructuredResultText: Boolean = false,
    val enabledContactFields: Set<ContactFieldOption> = ContactFieldOption.entries.toSet(),
    val showWifiDetailsBeforeConnect: Boolean = true,
    val enableProductLookup: Boolean = true,

    // Group H: Security & Privacy (71-80)
    val linkOpeningMode: LinkOpeningModeOption = LinkOpeningModeOption.CONFIRM_DIALOG,
    val confirmSuspiciousLinks: Boolean = true,
    val clipboardPrivacyMode: ClipboardPrivacyModeOption = ClipboardPrivacyModeOption.MANUAL_ONLY,
    val clipboardAutoClearSeconds: Int = 0,
    val privateScanningMode: Boolean = false,
    val appLockEnabled: Boolean = false,
    val maskSensitiveResults: Boolean = false,
    val exportPrivacyWarning: Boolean = true,

    // Group I: Personalization, UI & Accessibility (81-90)
    val accentColor: AccentColorOption = AccentColorOption.ELECTRIC_YELLOW,
    val appIconVariant: AppIconVariantOption = AppIconVariantOption.CLASSIC,
    val dockTabOrder: DockTabOrderOption = DockTabOrderOption.CREATE_SCAN_HISTORY,
    val defaultStartupTab: PrimaryDockTab = PrimaryDockTab.SCAN,
    val navigationLayoutMode: NavigationLayoutModeOption = NavigationLayoutModeOption.AUTO_ADAPTIVE,
    val fontStyle: AppFontStyleOption = AppFontStyleOption.SYSTEM_SANS,
    val buttonSize: ButtonSizeOption = ButtonSizeOption.COMFORTABLE,
    val hapticPattern: HapticPatternOption = HapticPatternOption.SINGLE_TAP,
    val animationIntensity: AnimationIntensityOption = AnimationIntensityOption.FULL,
    val highContrastMode: Boolean = false,

    // Group J: Performance, Engine, Network & System (91-100)
    val performanceProfile: PerformanceProfileOption = PerformanceProfileOption.BALANCED,
    val decoderMode: DecoderModeOption = DecoderModeOption.HYBRID,
    val decoderFallbackEnabled: Boolean = true,
    val offlineOnlyMode: Boolean = false,
    val networkLookupPolicy: NetworkLookupPolicyOption = NetworkLookupPolicyOption.ANY_NETWORK,
    val autoClearTempCacheOnExit: Boolean = false,

    // v1.2-dev Scanner Engine 2.0 & Protractor Dial
    val scanMode: ScannerScanMode = ScannerScanMode.ALL_FORMATS,
    val continuousScanMode: Boolean = false,
    val enhanced360Mode: Boolean = false,
    val lowLightTorchSuggestion: Boolean = true,
    val precisionZoomDefault: Boolean = false,
    val zoomDialExpandedDefault: Boolean = false
)
