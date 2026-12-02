package com.qrlens.dip.security

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import com.qrlens.dip.BuildConfig
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.settings.DeviceCapabilityChecker
import com.qrlens.dip.settings.UserPreferences
import org.json.JSONArray
import org.json.JSONObject

data class BatchGenerationCheckpoint(
    val payloads: List<String>,
    val completedCount: Int,
    val formatName: String,
    val exportFormatName: String,
    val prefix: String,
    val sizePx: Int,
    val savedAtMillis: Long
)

class BatchCheckpointStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveCheckpoint(checkpoint: BatchGenerationCheckpoint) {
        val obj = JSONObject().apply {
            put("payloads", JSONArray(checkpoint.payloads))
            put("completedCount", checkpoint.completedCount)
            put("formatName", checkpoint.formatName)
            put("exportFormatName", checkpoint.exportFormatName)
            put("prefix", checkpoint.prefix)
            put("sizePx", checkpoint.sizePx)
            put("savedAtMillis", checkpoint.savedAtMillis)
        }
        prefs.edit().putString(KEY_CHECKPOINT, obj.toString()).apply()
    }

    fun loadCheckpoint(): BatchGenerationCheckpoint? {
        val raw = prefs.getString(KEY_CHECKPOINT, null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val arr = obj.getJSONArray("payloads")
            val payloads = List(arr.length()) { idx -> arr.getString(idx) }
            if (payloads.isEmpty()) return null
            BatchGenerationCheckpoint(
                payloads = payloads,
                completedCount = obj.optInt("completedCount", 0).coerceIn(0, payloads.size),
                formatName = obj.optString("formatName", "QR_CODE"),
                exportFormatName = obj.optString("exportFormatName", "PNG"),
                prefix = obj.optString("prefix", "qr"),
                sizePx = obj.optInt("sizePx", 1024),
                savedAtMillis = obj.optLong("savedAtMillis", System.currentTimeMillis())
            )
        }.getOrNull()
    }

    fun clearCheckpoint() {
        prefs.edit().remove(KEY_CHECKPOINT).apply()
    }

    companion object {
        private const val PREFS_NAME = "qrlens_batch_checkpoint"
        private const val KEY_CHECKPOINT = "active_batch_gen_checkpoint"
    }
}

object DiagnosticsReportBuilder {

    fun buildSanitizedReport(
        context: Context,
        prefs: UserPreferences,
        sqliteHelper: QRLensSqliteHelper,
        lastLatencyMs: Long = 0L
    ): String {
        val caps = DeviceCapabilityChecker.inspect(context)
        val stats = sqliteHelper.measureStorageStats()
        return JSONObject().apply {
            put("appPackage", context.packageName)
            put("versionName", BuildConfig.VERSION_NAME)
            put("versionCode", BuildConfig.VERSION_CODE)
            put("androidApi", Build.VERSION.SDK_INT)
            put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("decoderMode", prefs.decoderMode.name)
            put("decoderFallbackEnabled", prefs.decoderFallbackEnabled)
            put("performanceProfile", prefs.performanceProfile.name)
            put("cameraResolution", prefs.cameraResolution.name)
            put("frameProcessingFps", prefs.frameProcessingFps)
            put("lastDecodeLatencyMs", lastLatencyMs)
            put("offlineOnlyMode", prefs.offlineOnlyMode)
            put("networkPolicy", prefs.networkLookupPolicy.name)
            put("privateScanningMode", prefs.privateScanningMode)
            put("appLockEnabled", prefs.appLockEnabled)
            put("enabledFormatsCount", prefs.enabledFormats.size)
            put("historyRecordsCount", stats.totalRecordCount)
            put("databaseBytes", stats.databaseBytes)
            put("tempCacheBytes", stats.tempCacheBytes)
            put("hardware", JSONObject().apply {
                put("hasBackCamera", caps.hasBackCamera)
                put("hasFrontCamera", caps.hasFrontCamera)
                put("hasFlashUnit", caps.hasFlashUnit)
                put("supportsExposure", caps.supportsExposureCompensation)
                put("supportsAeLock", caps.supportsAeLock)
                put("supportsStabilization", caps.supportsVideoStabilization)
                put("hasVibrator", caps.hasVibrator)
                put("isDeviceSecure", caps.supportsBiometricOrDeviceLock)
                put("wifiConnected", caps.isWifiConnected)
            })
        }.toString(2)
    }
}
