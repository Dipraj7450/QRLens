package com.qrlens.dip.settings

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Vibrator
import android.os.VibratorManager
import android.print.PrintManager
import androidx.core.content.ContextCompat

data class DeviceCapabilities(
    val hasBackCamera: Boolean = true,
    val hasFrontCamera: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val supportsExposureCompensation: Boolean = false,
    val supportsAeLock: Boolean = false,
    val supportsVideoStabilization: Boolean = false,
    val supportsBiometricOrDeviceLock: Boolean = false,
    val hasVibrator: Boolean = false,
    val hasAmplitudeControl: Boolean = false,
    val supportsPrinting: Boolean = true,
    val isWifiConnected: Boolean = false,
    val cameraPermissionGranted: Boolean = false
)

data class PermissionAuditRow(
    val name: String,
    val statusLabel: String,
    val isGrantedOrActive: Boolean,
    val purpose: String,
    val requiresRuntimeRequest: Boolean = false
)

data class FeatureCapabilityRow(
    val feature: String,
    val available: Boolean,
    val detail: String
)

object DeviceCapabilityChecker {

    fun inspect(context: Context): DeviceCapabilities {
        val appCtx = context.applicationContext
        val pm = appCtx.packageManager

        var hasBack = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
        var hasFront = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
        var hasFlash = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
        var hasExp = false
        var hasAeLock = false
        var hasStabilization = false

        runCatching {
            val camMgr = appCtx.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            camMgr?.cameraIdList?.forEach { id ->
                val chars = camMgr.getCameraCharacteristics(id)
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                if (facing == CameraCharacteristics.LENS_FACING_BACK) hasBack = true
                if (facing == CameraCharacteristics.LENS_FACING_FRONT) hasFront = true
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) hasFlash = true
                val expRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
                if (expRange != null && (expRange.upper > 0 || expRange.lower < 0)) hasExp = true
                if (chars.get(CameraCharacteristics.CONTROL_AE_LOCK_AVAILABLE) == true) hasAeLock = true
                val stabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
                if (stabModes != null && stabModes.any { it != CameraCharacteristics.CONTROL_VIDEO_STABILIZATION_MODE_OFF }) {
                    hasStabilization = true
                }
            }
        }

        val keyguardMgr = appCtx.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isDeviceSecure = keyguardMgr?.isDeviceSecure == true

        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appCtx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appCtx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        val hasVibrator = vibrator?.hasVibrator() == true
        val hasAmplitude = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.hasAmplitudeControl() == true
        } else {
            false
        }

        val wifiConnected = isWifiCurrentlyConnected(appCtx)
        val cameraGranted = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val printSupported = appCtx.getSystemService(Context.PRINT_SERVICE) is PrintManager

        return DeviceCapabilities(
            hasBackCamera = hasBack,
            hasFrontCamera = hasFront,
            hasFlashUnit = hasFlash,
            supportsExposureCompensation = hasExp,
            supportsAeLock = hasAeLock,
            supportsVideoStabilization = hasStabilization,
            supportsBiometricOrDeviceLock = isDeviceSecure,
            hasVibrator = hasVibrator,
            hasAmplitudeControl = hasAmplitude,
            supportsPrinting = printSupported,
            isWifiConnected = wifiConnected,
            cameraPermissionGranted = cameraGranted
        )
    }

    @Suppress("DEPRECATION")
    fun isWifiCurrentlyConnected(context: Context): Boolean {
        return runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                ?: return false
            if (!wifiManager.isWifiEnabled) return false
            val info = wifiManager.connectionInfo
            info != null && info.networkId != -1
        }.getOrDefault(false)
    }

    fun buildPermissionDashboard(context: Context): List<PermissionAuditRow> {
        val caps = inspect(context)
        return listOf(
            PermissionAuditRow(
                name = "Camera (CAMERA)",
                statusLabel = if (caps.cameraPermissionGranted) "Granted" else "Not Granted",
                isGrantedOrActive = caps.cameraPermissionGranted,
                purpose = "Live QR and barcode frame analysis on-device.",
                requiresRuntimeRequest = true
            ),
            PermissionAuditRow(
                name = "Haptics (VIBRATE)",
                statusLabel = if (caps.hasVibrator) "Install-time Active" else "No Hardware Vibrator",
                isGrantedOrActive = caps.hasVibrator,
                purpose = "Tactile scan confirmation pulses."
            ),
            PermissionAuditRow(
                name = "Wi-Fi State (ACCESS_WIFI_STATE / CHANGE_WIFI_STATE)",
                statusLabel = if (caps.isWifiConnected) "Active • Wi-Fi Connected" else "Active • Not on Wi-Fi",
                isGrantedOrActive = true,
                purpose = "Reads Wi-Fi status for Wi-Fi-only lookup policy & network QR handoff."
            ),
            PermissionAuditRow(
                name = "Zero-Permission Photo Picker",
                statusLabel = "Active (No Storage Access Needed)",
                isGrantedOrActive = true,
                purpose = "Select images or QR logos without READ_EXTERNAL_STORAGE or READ_MEDIA_IMAGES."
            ),
            PermissionAuditRow(
                name = "Internet Permission (INTERNET)",
                statusLabel = "Removed / Denied by Manifest",
                isGrantedOrActive = true,
                purpose = "Strict offline guarantee: QRLens cannot make background network requests."
            ),
            PermissionAuditRow(
                name = "Device Security / Biometric Lock",
                statusLabel = if (caps.supportsBiometricOrDeviceLock) "Device Lock Configured" else "No Lock Screen Set",
                isGrantedOrActive = caps.supportsBiometricOrDeviceLock,
                purpose = "Protects History, Backups, and Security settings via system credentials."
            )
        )
    }

    fun buildFeatureMatrix(context: Context, prefs: UserPreferences): List<FeatureCapabilityRow> {
        val caps = inspect(context)
        return listOf(
            FeatureCapabilityRow("Live Rear Camera Scanner", caps.hasBackCamera, if (caps.hasBackCamera) "Hardware present" else "No back camera detected"),
            FeatureCapabilityRow("Front Camera Switch", caps.hasFrontCamera, if (caps.hasFrontCamera) "Supported" else "Unavailable on device"),
            FeatureCapabilityRow("Torch / Auto-Flashlight", caps.hasFlashUnit, if (caps.hasFlashUnit) "Flash LED available" else "No flash hardware"),
            FeatureCapabilityRow("Exposure Compensation & AE Lock", caps.supportsExposureCompensation || caps.supportsAeLock, "EC=${caps.supportsExposureCompensation}, AE Lock=${caps.supportsAeLock}"),
            FeatureCapabilityRow("Hardware Video Stabilization", caps.supportsVideoStabilization, if (caps.supportsVideoStabilization) "Supported by camera sensor" else "Software smoothing only"),
            FeatureCapabilityRow("Vibration & Custom Haptics", caps.hasVibrator, if (caps.hasAmplitudeControl) "Full amplitude + patterns" else if (caps.hasVibrator) "Basic vibration" else "No vibrator"),
            FeatureCapabilityRow("App Lock (Biometric / PIN)", caps.supportsBiometricOrDeviceLock, if (caps.supportsBiometricOrDeviceLock) "System lock screen active" else "Configure device PIN/biometrics in Android Settings"),
            FeatureCapabilityRow("QR Print & PDF Sheet Layout", caps.supportsPrinting, if (caps.supportsPrinting) "Android Print Framework ready" else "Print service unavailable"),
            FeatureCapabilityRow("Hybrid ML Kit + ZXing Engine", true, "Active mode: ${prefs.decoderMode.label}"),
            FeatureCapabilityRow("Wi-Fi Only Lookup Gate", true, if (prefs.offlineOnlyMode) "Overridden by Offline-Only Mode" else if (caps.isWifiConnected) "Wi-Fi currently connected" else "No Wi-Fi connection")
        )
    }
}
