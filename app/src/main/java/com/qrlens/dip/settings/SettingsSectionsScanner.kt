package com.qrlens.dip.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.ui.icons.QRLensIcons
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SettingsScannerCoreAndAdvancedSection(
    query: String,
    prefs: UserPreferences,
    caps: DeviceCapabilities,
    viewModel: SettingsViewModel,
    onOpenFormatDialog: () -> Unit
) {
    val showCore = matchesSearch(
        query,
        "scanner", "formats", "barcode", "qr", "auto scan", "haptic", "vibrate",
        "sound", "beep", "flashlight", "torch", "cooldown", "duplicate", "zoom",
        "scan mode", "continuous", "360", "protractor", "precision", "dial", "low light"
    )
    if (showCore) {
        SettingsSectionBlock(title = "Scanner Core") {
            SettingsActionRow(
                title = "Supported Barcode Formats",
                subtitle = "${prefs.enabledFormats.size} of ${BarcodeFormatType.selectableFormats.size} formats active",
                icon = QRLensIcons.QrCodeScanner,
                onClick = onOpenFormatDialog,
                testTag = "settings_formats_row"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Automatic Scanning",
                subtitle = "Continuously detect codes when camera opens",
                checked = prefs.autoScan,
                onCheckedChange = viewModel::setAutoScan
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Haptic Feedback",
                subtitle = if (caps.hasVibrator) "Vibrate briefly when a code is recognized" else "No vibrator hardware detected",
                checked = prefs.vibrateOnScan,
                enabled = caps.hasVibrator,
                onCheckedChange = viewModel::setVibrateOnScan
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Haptic Intensity",
                options = HapticIntensityOption.entries,
                selected = prefs.hapticIntensity,
                labelOf = { it.label },
                onSelect = viewModel::setHapticIntensity,
                testTagPrefix = "haptic"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Sound Effect",
                subtitle = "Play subtle audio cue upon detection",
                checked = prefs.beepOnScan,
                onCheckedChange = viewModel::setBeepOnScan
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Start with Flashlight On",
                subtitle = if (caps.hasFlashUnit) "Enable torch automatically on camera launch" else "Camera flash unavailable on this device",
                checked = prefs.defaultFlashlightOn,
                enabled = caps.hasFlashUnit,
                onCheckedChange = viewModel::setDefaultFlashlight
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanner Scan Mode",
                subtitle = "Prioritize QR, 1D retail/industrial barcodes, or all active formats",
                options = ScannerScanMode.entries,
                selected = prefs.scanMode,
                labelOf = { it.label },
                onSelect = viewModel::setScanMode,
                testTagPrefix = "settings_scan_mode"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Continuous Scan Mode",
                subtitle = "Log scans smoothly in camera without leaving the viewfinder",
                checked = prefs.continuousScanMode,
                onCheckedChange = viewModel::setContinuousScanMode,
                testTag = "settings_continuous_scan_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Enhanced 360° Multi-Angle Boost",
                subtitle = "Run 90°/180°/270° and mirrored passes on challenging codes",
                checked = prefs.enhanced360Mode,
                onCheckedChange = viewModel::setEnhanced360Mode,
                testTag = "settings_enhanced_360_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Low-Light Flashlight Suggestion",
                subtitle = "Show a one-tap Torch pill when ambient light drops",
                checked = prefs.lowLightTorchSuggestion,
                enabled = caps.hasFlashUnit,
                onCheckedChange = viewModel::setLowLightTorchSuggestion,
                testTag = "settings_low_light_suggestion_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Precision Zoom Dial by Default",
                subtitle = "Start the Protractor Zoom Dial in 0.3x fine-control mode",
                checked = prefs.precisionZoomDefault,
                onCheckedChange = viewModel::setPrecisionZoomDefault,
                testTag = "settings_precision_zoom_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Expand Protractor Dial on Launch",
                subtitle = "Open the rotary zoom dial automatically when entering Scanner",
                checked = prefs.zoomDialExpandedDefault,
                onCheckedChange = viewModel::setZoomDialExpandedDefault,
                testTag = "settings_zoom_dial_expanded_switch"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = if (prefs.duplicateCooldownSeconds == 0) {
                    "Duplicate Detection: Off"
                } else {
                    "Duplicate Cooldown: ${prefs.duplicateCooldownSeconds}s"
                },
                value = prefs.duplicateCooldownSeconds.toFloat(),
                valueRange = 0f..10f,
                steps = 9,
                onValueChange = { viewModel.setDuplicateCooldown(it.toInt()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = String.format(Locale.US, "Default Camera Zoom: %.1fx", prefs.defaultZoomRatio),
                value = prefs.defaultZoomRatio,
                valueRange = 1.0f..3.0f,
                onValueChange = { viewModel.setDefaultZoom(it.roundToOneDecimal()) }
            )
        }
    }

    val showAdvanced = matchesSearch(
        query,
        "sensitivity", "minimum barcode", "scan area", "region", "resize", "center only",
        "distance guidance", "auto zoom", "stabilization", "confirmation delay", "roi"
    )
    if (showAdvanced) {
        SettingsSectionBlock(title = "Advanced Scanner (1–10)") {
            SettingsChipRow(
                title = "Scan Sensitivity",
                subtitle = "Higher sensitivity boosts small/dense QR detection",
                options = ScanSensitivityOption.entries,
                selected = prefs.scanSensitivity,
                labelOf = { it.label },
                onSelect = viewModel::setScanSensitivity
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = if (prefs.minBarcodeSizePercent == 0) {
                    "Minimum Barcode Size: Any"
                } else {
                    "Minimum Barcode Size: ${prefs.minBarcodeSizePercent}% of frame"
                },
                value = prefs.minBarcodeSizePercent.toFloat(),
                valueRange = 0f..30f,
                steps = 5,
                onValueChange = { viewModel.setMinBarcodeSizePercent(it.roundToInt().roundStep(5)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scan Area Selection",
                subtitle = "Crop decoder input to the framed box or scan full viewport",
                options = ScanAreaModeOption.entries,
                selected = prefs.scanAreaMode,
                labelOf = { it.label },
                onSelect = viewModel::setScanAreaMode
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = "Scan Box Size: ${(prefs.scanRegionScale * 100).roundToInt()}%",
                value = prefs.scanRegionScale,
                valueRange = 0.40f..0.90f,
                onValueChange = { viewModel.setScanRegionGeometry(it, prefs.scanRegionOffsetX, prefs.scanRegionOffsetY) }
            )
            if (prefs.scanRegionOffsetX != 0f || prefs.scanRegionOffsetY != 0f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "Custom Reticle Offset Applied",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = { viewModel.setScanRegionGeometry(prefs.scanRegionScale, 0f, 0f) }) {
                        Text("Center Box")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Center-Only Focus Mode",
                subtitle = "Ignore codes near screen edges for rapid shelf picking",
                checked = prefs.centerOnlyScanning,
                onCheckedChange = viewModel::setCenterOnlyScanning
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Scan Distance Guidance",
                subtitle = "Suggest moving closer or farther based on framing",
                checked = prefs.scanDistanceGuidance,
                onCheckedChange = viewModel::setScanDistanceGuidance
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = if (prefs.autoZoomThresholdPercent == 0) {
                    "Automatic Zoom: Disabled"
                } else {
                    "Auto-Zoom Trigger Threshold: < ${prefs.autoZoomThresholdPercent}% width"
                },
                value = prefs.autoZoomThresholdPercent.toFloat(),
                valueRange = 0f..30f,
                steps = 5,
                onValueChange = { viewModel.setAutoZoomThresholdPercent(it.roundToInt().roundStep(5)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = String.format(Locale.US, "Maximum Automatic Zoom: %.1fx", prefs.maxAutoZoom),
                value = prefs.maxAutoZoom,
                valueRange = 1.5f..5.0f,
                onValueChange = { viewModel.setMaxAutoZoom(it.roundToOneDecimal()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Scan Stabilization Filter",
                subtitle = "Suppress transient target shifts during handheld motion",
                checked = prefs.scanStabilization,
                onCheckedChange = viewModel::setScanStabilization
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Detection Confirmation Delay",
                subtitle = "Hold target steady before accepting decode",
                options = listOf(0, 150, 300, 500, 800),
                selected = prefs.detectionDelayMs,
                labelOf = { if (it == 0) "Instant" else "${it}ms" },
                onSelect = viewModel::setDetectionDelayMs
            )
        }
    }

    val showInterface = matchesSearch(
        query,
        "frame style", "frame color", "opacity", "scan line", "speed", "dimming",
        "instructions", "control placement", "preview ratio", "screen timeout", "keep awake"
    )
    if (showInterface) {
        SettingsSectionBlock(title = "Scanner Interface (11–20)") {
            SettingsChipRow(
                title = "Scanner Frame Style",
                options = ScannerFrameStyleOption.entries,
                selected = prefs.scannerFrameStyle,
                labelOf = { it.label },
                onSelect = viewModel::setScannerFrameStyle
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanner Frame Color",
                options = ScannerFrameColorOption.entries,
                selected = prefs.scannerFrameColor,
                labelOf = { it.label },
                onSelect = viewModel::setScannerFrameColor
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = "Scanner Frame Opacity: ${(prefs.scannerFrameOpacity * 100).roundToInt()}%",
                value = prefs.scannerFrameOpacity,
                valueRange = 0.30f..1.0f,
                onValueChange = { viewModel.setScannerFrameOpacity(it.roundToOneDecimal()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanning Line Style",
                options = ScanLineStyleOption.entries,
                selected = prefs.scanLineStyle,
                labelOf = { it.label },
                onSelect = viewModel::setScanLineStyle
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanning Line Speed",
                options = ScanLineSpeedOption.entries,
                selected = prefs.scanLineSpeed,
                labelOf = { it.label },
                onSelect = viewModel::setScanLineSpeed
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = "Background Dimming: ${(prefs.scannerDimmingAlpha * 100).roundToInt()}%",
                value = prefs.scannerDimmingAlpha,
                valueRange = 0.0f..0.85f,
                onValueChange = { viewModel.setScannerDimmingAlpha(it.roundToOneDecimal()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Show Scanning Guidance",
                subtitle = "Display framing tips and reticle instructions",
                checked = prefs.showScannerInstructions,
                onCheckedChange = viewModel::setShowScannerInstructions
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanner Control Placement",
                options = ScannerControlPlacementOption.entries,
                selected = prefs.scannerControlPlacement,
                labelOf = { it.label },
                onSelect = viewModel::setScannerControlPlacement
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanner Preview Aspect Ratio",
                options = ScannerPreviewRatioOption.entries,
                selected = prefs.scannerPreviewRatio,
                labelOf = { it.label },
                onSelect = viewModel::setScannerPreviewRatio
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Scanner Screen Timeout",
                options = ScannerScreenTimeoutOption.entries,
                selected = prefs.scannerScreenTimeout,
                labelOf = { it.label },
                onSelect = viewModel::setScannerScreenTimeout
            )
        }
    }

    val showProCamera = matchesSearch(
        query,
        "camera", "exposure", "focus lock", "ae lock", "resolution", "480p", "720p", "1080p",
        "fps", "frame rate", "front camera", "controls open", "stabilization", "low light", "auto flash"
    )
    if (showProCamera) {
        SettingsSectionBlock(title = "Pro Camera Controls (21–30)") {
            SettingsSliderRow(
                title = "Default Exposure Compensation: ${if (prefs.defaultExposureIndex > 0) "+${prefs.defaultExposureIndex}" else prefs.defaultExposureIndex}",
                value = prefs.defaultExposureIndex.toFloat(),
                valueRange = -4f..4f,
                steps = 7,
                onValueChange = { viewModel.setDefaultExposureIndex(it.roundToInt()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Lock Focus on Start",
                subtitle = "Maintain current focal distance without continuous hunting",
                checked = prefs.focusLockEnabled,
                onCheckedChange = viewModel::setFocusLockEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Exposure Lock (AE Lock)",
                subtitle = if (caps.supportsAeLock) "Freeze sensor exposure metering" else "Unsupported by camera sensor",
                checked = prefs.exposureLockEnabled,
                enabled = caps.supportsAeLock,
                onCheckedChange = viewModel::setExposureLockEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Camera Resolution",
                options = CameraResolutionOption.entries,
                selected = prefs.cameraResolution,
                labelOf = { it.label },
                onSelect = viewModel::setCameraResolution
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Frame Processing Rate (FPS)",
                options = listOf(5, 10, 15, 20),
                selected = prefs.frameProcessingFps,
                labelOf = { "$it FPS" },
                onSelect = viewModel::setFrameProcessingFps
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Remember Last Camera Side",
                subtitle = if (caps.hasFrontCamera) "Restore front or rear camera between launches" else "Single camera device",
                checked = prefs.rememberLastCameraSide,
                enabled = caps.hasFrontCamera,
                onCheckedChange = viewModel::setRememberLastCameraSide
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Open Camera Controls on Start",
                subtitle = "Show zoom, exposure & quick tools drawer automatically",
                checked = prefs.startWithControlsOpen,
                onCheckedChange = viewModel::setStartWithControlsOpen
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Video Stabilization",
                subtitle = if (caps.supportsVideoStabilization) "Reduce motion blur during frame analysis" else "Hardware stabilization unsupported",
                checked = prefs.cameraStabilizationEnabled,
                enabled = caps.supportsVideoStabilization,
                onCheckedChange = viewModel::setCameraStabilizationEnabled
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = "Low-Light Sensitivity Threshold: ${prefs.lowLightThreshold}",
                value = prefs.lowLightThreshold.toFloat(),
                valueRange = 20f..90f,
                steps = 6,
                onValueChange = { viewModel.setLowLightThreshold(it.roundToInt().roundStep(10)) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Automatic Low-Light Flashlight",
                subtitle = if (caps.hasFlashUnit) "Turn on torch when ambient luma drops below threshold" else "Requires camera flash hardware",
                checked = prefs.autoFlashlightMode,
                enabled = caps.hasFlashUnit,
                onCheckedChange = viewModel::setAutoFlashlightMode
            )
        }
    }
}
