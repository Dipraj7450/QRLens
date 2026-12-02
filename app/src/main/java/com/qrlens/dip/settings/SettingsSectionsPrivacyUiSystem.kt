package com.qrlens.dip.settings

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.qrlens.dip.BuildConfig
import com.qrlens.dip.data.StorageStats
import com.qrlens.dip.navigation.PrimaryDockTab
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.search.SearchEngineEntity
import com.qrlens.dip.security.AppLockManager
import com.qrlens.dip.ui.icons.QRLensIcons

@Composable
internal fun SettingsPrivacyPersonalizationSystemSection(
    query: String,
    prefs: UserPreferences,
    caps: DeviceCapabilities,
    storageStats: StorageStats,
    defaultEngine: SearchEngineEntity?,
    viewModel: SettingsViewModel,
    onOpenSearchEngines: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenPrivacyDialog: () -> Unit,
    onOpenPermissionDashboard: () -> Unit,
    onOpenCapabilityMatrix: () -> Unit,
    onOpenGranularClearDialog: () -> Unit,
    onOpenResetSettingsDialog: () -> Unit,
    onExportSettingsJson: () -> Unit,
    onImportSettingsJson: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current

    val showSecurityPrivacy = matchesSearch(
        query,
        "security", "privacy", "link opening", "suspicious", "clipboard", "auto clear",
        "private scanning", "app lock", "biometric", "pin", "mask sensitive", "export warning",
        "permission dashboard", "clear data", "wipe"
    )
    if (showSecurityPrivacy) {
        SettingsSectionBlock(title = "Security & Privacy (71–80)") {
            SettingsChipRow(
                title = "Link Opening Behavior",
                options = LinkOpeningModeOption.entries,
                selected = prefs.linkOpeningMode,
                labelOf = { it.label },
                onSelect = viewModel::setLinkOpeningMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Always Confirm Suspicious Links",
                subtitle = "Force warning prompt for HTTP, IP, punycode, or spoofed domains",
                checked = prefs.confirmSuspiciousLinks,
                onCheckedChange = viewModel::setConfirmSuspiciousLinks
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Auto-Clipboard Privacy Mode",
                options = ClipboardPrivacyModeOption.entries,
                selected = prefs.clipboardPrivacyMode,
                labelOf = { it.label },
                onSelect = viewModel::setClipboardPrivacyMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Clipboard Auto-Clear Timer",
                options = listOf(0, 15, 30, 60, 120),
                selected = prefs.clipboardAutoClearSeconds,
                labelOf = { if (it == 0) "Off" else "${it}s" },
                onSelect = viewModel::setClipboardAutoClearSeconds
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Private Scanning Mode",
                subtitle = "Scan without saving to history or copying to clipboard",
                checked = prefs.privateScanningMode,
                onCheckedChange = viewModel::setPrivateScanningMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "History Vault App Lock",
                subtitle = if (caps.supportsBiometricOrDeviceLock) {
                    "Require biometrics or device PIN to open saved History"
                } else {
                    "Set a device PIN/lock screen in Android Settings first"
                },
                checked = prefs.appLockEnabled,
                enabled = caps.supportsBiometricOrDeviceLock || prefs.appLockEnabled,
                onCheckedChange = { enabled ->
                    if (!enabled || AppLockManager.canAuthenticate(context)) {
                        viewModel.setAppLockEnabled(enabled)
                    } else {
                        onShowMessage("Configure a device PIN or biometric lock first")
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Mask Sensitive Scan Payloads",
                subtitle = "Hide Wi-Fi passwords and payment IDs until tapped",
                checked = prefs.maskSensitiveResults,
                onCheckedChange = viewModel::setMaskSensitiveResults
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Sensitive Data Export Warning",
                subtitle = "Warn before exporting CSV/JSON containing Wi-Fi or payment data",
                checked = prefs.exportPrivacyWarning,
                onCheckedChange = viewModel::setExportPrivacyWarning
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Permission Audit Dashboard",
                subtitle = "Review granted permissions, offline guarantee & Photo Picker",
                icon = QRLensIcons.VerifiedUser,
                onClick = onOpenPermissionDashboard
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Selective Privacy Clear",
                subtitle = "Individually clear scans, generated codes, batch sessions or cache",
                icon = QRLensIcons.DeleteSweep,
                onClick = onOpenGranularClearDialog
            )
        }
    }

    val showPersonalization = matchesSearch(
        query,
        "appearance", "theme", "dark", "light", "text scale", "accent", "color", "app icon",
        "tab order", "startup tab", "navigation", "rail", "font", "button size",
        "haptic pattern", "animation", "reduced motion", "high contrast", "accessibility"
    )
    if (showPersonalization) {
        SettingsSectionBlock(title = "Personalization & Accessibility (81–90)") {
            SettingsChipRow(
                title = "Theme",
                options = ThemeModeOption.entries,
                selected = prefs.themeMode,
                labelOf = { it.label },
                onSelect = viewModel::setThemeMode,
                testTagPrefix = "theme"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Accent Color",
                options = AccentColorOption.entries,
                selected = prefs.accentColor,
                labelOf = { it.label },
                onSelect = viewModel::setAccentColor
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Launcher App Icon",
                subtitle = "Changes the home screen launcher icon & restarts launcher badge",
                options = AppIconVariantOption.entries,
                selected = prefs.appIconVariant,
                labelOf = { it.label },
                onSelect = { variant ->
                    viewModel.setAppIconVariant(context, variant)
                    onShowMessage("Launcher icon updated to ${variant.label}")
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Navigation Tab Order",
                options = DockTabOrderOption.entries,
                selected = prefs.dockTabOrder,
                labelOf = { it.label },
                onSelect = viewModel::setDockTabOrder
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Startup Tab",
                options = PrimaryDockTab.entries,
                selected = prefs.defaultStartupTab,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultStartupTab
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Navigation Bar Layout",
                options = NavigationLayoutModeOption.entries,
                selected = prefs.navigationLayoutMode,
                labelOf = { it.label },
                onSelect = viewModel::setNavigationLayoutMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Font Style",
                options = AppFontStyleOption.entries,
                selected = prefs.fontStyle,
                labelOf = { it.label },
                onSelect = viewModel::setFontStyle
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Text Scale",
                options = TextScaleOption.entries,
                selected = prefs.textScale,
                labelOf = { it.label },
                onSelect = viewModel::setTextScale,
                testTagPrefix = "text_scale"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Button Sizing Density",
                options = ButtonSizeOption.entries,
                selected = prefs.buttonSize,
                labelOf = { it.label },
                onSelect = viewModel::setButtonSize
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Haptic Pulse Pattern",
                options = HapticPatternOption.entries,
                selected = prefs.hapticPattern,
                labelOf = { it.label },
                onSelect = viewModel::setHapticPattern
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Animation Intensity",
                options = AnimationIntensityOption.entries,
                selected = prefs.animationIntensity,
                labelOf = { it.label },
                onSelect = viewModel::setAnimationIntensity
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Scanner Reticle Animation",
                subtitle = "Animate corner brackets and scan line sweep",
                checked = prefs.scannerAnimationEnabled,
                onCheckedChange = viewModel::setScannerAnimationEnabled,
                testTag = "settings_scanner_animation_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Reduced Motion",
                subtitle = "Minimize spring transitions and screen motion",
                checked = prefs.reducedMotion,
                onCheckedChange = viewModel::setReducedMotion,
                testTag = "settings_reduced_motion_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "High-Contrast Mode",
                subtitle = "Pure black/white surfaces with bold borders for legibility",
                checked = prefs.highContrastMode,
                onCheckedChange = viewModel::setHighContrastMode
            )
        }
    }

    val showEngineAndSystem = matchesSearch(
        query,
        "performance", "battery saver", "decoder", "ml kit", "zxing", "fallback",
        "offline", "wifi only", "cache", "storage", "sqlite", "diagnostics",
        "reset settings", "capability", "hardware", "search engine", "language", "help", "about", "feedback"
    )
    if (showEngineAndSystem) {
        SettingsSectionBlock(title = "Performance, Network & System (91–100)") {
            SettingsChipRow(
                title = "Performance Profile",
                subtitle = prefs.performanceProfile.summary,
                options = PerformanceProfileOption.entries.filter { it != PerformanceProfileOption.CUSTOM },
                selected = prefs.performanceProfile,
                labelOf = { it.label },
                onSelect = viewModel::applyPerformanceProfile
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Barcode Decoder Engine",
                options = DecoderModeOption.entries,
                selected = prefs.decoderMode,
                labelOf = { it.label },
                onSelect = viewModel::setDecoderMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Secondary Engine Fallback",
                subtitle = "Retry with ZXing when primary ML Kit scan misses a code",
                checked = prefs.decoderFallbackEnabled,
                onCheckedChange = viewModel::setDecoderFallbackEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Strict Offline-Only Mode",
                subtitle = "Block all external browser launches and product web lookups",
                checked = prefs.offlineOnlyMode,
                onCheckedChange = viewModel::setOfflineOnlyMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "External Lookup Network Policy",
                options = NetworkLookupPolicyOption.entries,
                selected = prefs.networkLookupPolicy,
                labelOf = { it.label },
                onSelect = viewModel::setNetworkLookupPolicy
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Auto-Clear Temp Cache on Exit",
                subtitle = "Remove shared QR image cache files when leaving app",
                checked = prefs.autoClearTempCacheOnExit,
                onCheckedChange = viewModel::setAutoClearTempCacheOnExit
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Custom Search Engines",
                subtitle = "Default: ${defaultEngine?.name ?: "Google"}",
                icon = QRLensIcons.ManageSearch,
                onClick = onOpenSearchEngines,
                testTag = "settings_search_engines_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Clear Share Cache & Optimize DB",
                subtitle = "SQLite DB: ${formatByteCount(storageStats.databaseBytes)} (${storageStats.totalRecordCount} scans) • Temp cache: ${formatByteCount(storageStats.tempCacheBytes)}",
                icon = QRLensIcons.Storage,
                onClick = {
                    viewModel.clearTempCacheAndOptimize { cleared ->
                        val msg = if (cleared > 0L) {
                            "Cleared ${formatByteCount(cleared)} of temp cache & compacted SQLite"
                        } else {
                            "SQLite database compacted; temp cache is clean"
                        }
                        onShowMessage(msg)
                    }
                },
                testTag = "settings_clear_cache_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Copy Sanitized Diagnostics Report",
                subtitle = "JSON telemetry with zero scanned payloads or personal data",
                icon = QRLensIcons.BugReport,
                onClick = {
                    val report = viewModel.buildSanitizedDiagnosticsReport(context)
                    ResultIntentDispatcher.copyToClipboard(context, "QRLens Diagnostics", report)
                    onShowMessage("Diagnostics JSON copied to clipboard")
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Hardware & Feature Capability Matrix",
                subtitle = "Inspect camera sensor, flash, AE lock, haptics & lock support",
                icon = QRLensIcons.Speed,
                onClick = onOpenCapabilityMatrix
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Export Settings JSON",
                subtitle = "Save preferences configuration without history records",
                icon = QRLensIcons.FileDownload,
                onClick = onExportSettingsJson
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Import Settings JSON",
                subtitle = "Apply preferences from an exported JSON file",
                icon = QRLensIcons.FileUpload,
                onClick = onImportSettingsJson
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Reset All Settings to Defaults",
                subtitle = "Restore factory defaults with optional history cleanup",
                icon = QRLensIcons.RestartAlt,
                onClick = onOpenResetSettingsDialog,
                testTag = "settings_reset_all_row"
            )
        }

        SettingsSectionBlock(title = "General & Support") {
            SettingsChipRow(
                title = "Language Preference",
                options = AppLanguageOption.entries,
                selected = prefs.appLanguage,
                labelOf = { it.label },
                onSelect = viewModel::setAppLanguage
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Privacy Policy & Permissions",
                subtitle = "Offline-first storage with zero tracking",
                icon = QRLensIcons.PrivacyTip,
                onClick = onOpenPrivacyDialog
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Help & Scanning Guide",
                subtitle = "Tips for QR, barcodes, Wi-Fi, and inventory CSV",
                icon = QRLensIcons.HelpOutline,
                onClick = onOpenHelp,
                testTag = "settings_help_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Send Feedback",
                subtitle = "Share suggestions or report an issue",
                icon = QRLensIcons.Feedback,
                onClick = {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = "mailto:support@qrlens.local?subject=QRLens%20Feedback%20(v${BuildConfig.VERSION_NAME})".toUri()
                    }
                    runCatching { context.startActivity(intent) }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "About QRLens",
                subtitle = "Version ${BuildConfig.VERSION_NAME} • Offline utility",
                icon = QRLensIcons.Info,
                onClick = onOpenAbout,
                testTag = "settings_about_row"
            )
        }
    }
}
