package com.qrlens.dip.navigation

import org.json.JSONArray
import org.json.JSONObject

enum class PrimaryDockTab(val label: String) {
    CREATE("Create"),
    SCAN("Scan"),
    HISTORY("History")
}

data class MultiScanCodeArg(
    val rawValue: String,
    val formatName: String
)

sealed interface AppDestination {

    data object Welcome : AppDestination

    data class MainPager(val initialTabName: String = PrimaryDockTab.SCAN.name) : AppDestination

    data object ScanImage : AppDestination

    data class ScanResult(
        val recordId: Long = -1L,
        val rawValue: String = "",
        val formatName: String = "QR_CODE",
        val timestampMillis: Long = 0L,
        val multiCodesJson: String = "",
        val scanLatencyMs: Long = 0L
    ) : AppDestination

    data class QrPreview(
        val content: String,
        val title: String,
        val foregroundArgb: Int,
        val backgroundArgb: Int,
        val errorCorrectionName: String,
        val barcodeFormatName: String = "QR_CODE"
    ) : AppDestination

    data class AnnotationEditor(val recordId: Long) : AppDestination

    data class CsvExport(
        val selectedIdsCsv: String = "",
        val initialScope: String = "ALL"
    ) : AppDestination

    data class QrCompare(
        val firstRecordId: Long,
        val secondRecordId: Long
    ) : AppDestination

    data object Settings : AppDestination

    data object CustomSearchEngines : AppDestination

    data object Help : AppDestination

    data object About : AppDestination

    companion object {
        fun encodeMultiCodesJson(codes: List<MultiScanCodeArg>): String {
            if (codes.isEmpty()) return ""
            val array = JSONArray()
            for (code in codes) {
                array.put(
                    JSONObject().apply {
                        put("rawValue", code.rawValue)
                        put("formatName", code.formatName)
                    }
                )
            }
            return array.toString()
        }

        fun decodeMultiCodesJson(json: String): List<MultiScanCodeArg> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        add(
                            MultiScanCodeArg(
                                rawValue = obj.optString("rawValue", ""),
                                formatName = obj.optString("formatName", "QR_CODE")
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun serializeDestination(dest: AppDestination): String {
            val obj = JSONObject()
            when (dest) {
                AppDestination.Welcome -> obj.put("type", "Welcome")
                is AppDestination.MainPager -> {
                    obj.put("type", "MainPager")
                    obj.put("tab", dest.initialTabName)
                }
                AppDestination.ScanImage -> obj.put("type", "ScanImage")
                is AppDestination.ScanResult -> {
                    obj.put("type", "ScanResult")
                    obj.put("recordId", dest.recordId)
                    obj.put("rawValue", dest.rawValue)
                    obj.put("formatName", dest.formatName)
                    obj.put("timestampMillis", dest.timestampMillis)
                    obj.put("multiCodesJson", dest.multiCodesJson)
                    obj.put("scanLatencyMs", dest.scanLatencyMs)
                }
                is AppDestination.QrPreview -> {
                    obj.put("type", "QrPreview")
                    obj.put("content", dest.content)
                    obj.put("title", dest.title)
                    obj.put("fg", dest.foregroundArgb)
                    obj.put("bg", dest.backgroundArgb)
                    obj.put("ec", dest.errorCorrectionName)
                    obj.put("fmt", dest.barcodeFormatName)
                }
                is AppDestination.AnnotationEditor -> {
                    obj.put("type", "AnnotationEditor")
                    obj.put("recordId", dest.recordId)
                }
                is AppDestination.CsvExport -> {
                    obj.put("type", "CsvExport")
                    obj.put("ids", dest.selectedIdsCsv)
                    obj.put("scope", dest.initialScope)
                }
                is AppDestination.QrCompare -> {
                    obj.put("type", "QrCompare")
                    obj.put("firstId", dest.firstRecordId)
                    obj.put("secondId", dest.secondRecordId)
                }
                AppDestination.Settings -> obj.put("type", "Settings")
                AppDestination.CustomSearchEngines -> obj.put("type", "CustomSearchEngines")
                AppDestination.Help -> obj.put("type", "Help")
                AppDestination.About -> obj.put("type", "About")
            }
            return obj.toString()
        }

        fun deserializeDestination(raw: String): AppDestination? = runCatching {
            val obj = JSONObject(raw)
            when (obj.optString("type")) {
                "Welcome" -> AppDestination.Welcome
                "MainPager" -> AppDestination.MainPager(obj.optString("tab", PrimaryDockTab.SCAN.name))
                "ScanImage" -> AppDestination.ScanImage
                "ScanResult" -> AppDestination.ScanResult(
                    recordId = obj.optLong("recordId", -1L),
                    rawValue = obj.optString("rawValue", ""),
                    formatName = obj.optString("formatName", "QR_CODE"),
                    timestampMillis = obj.optLong("timestampMillis", 0L),
                    multiCodesJson = obj.optString("multiCodesJson", ""),
                    scanLatencyMs = obj.optLong("scanLatencyMs", 0L)
                )
                "QrPreview" -> AppDestination.QrPreview(
                    content = obj.optString("content", ""),
                    title = obj.optString("title", "QR Code"),
                    foregroundArgb = obj.optInt("fg", android.graphics.Color.BLACK),
                    backgroundArgb = obj.optInt("bg", android.graphics.Color.WHITE),
                    errorCorrectionName = obj.optString("ec", "MEDIUM"),
                    barcodeFormatName = obj.optString("fmt", "QR_CODE")
                )
                "AnnotationEditor" -> AppDestination.AnnotationEditor(obj.optLong("recordId", -1L))
                "CsvExport" -> AppDestination.CsvExport(
                    selectedIdsCsv = obj.optString("ids", ""),
                    initialScope = obj.optString("scope", "ALL")
                )
                "QrCompare" -> AppDestination.QrCompare(
                    firstRecordId = obj.optLong("firstId", -1L),
                    secondRecordId = obj.optLong("secondId", -1L)
                )
                "Settings" -> AppDestination.Settings
                "CustomSearchEngines" -> AppDestination.CustomSearchEngines
                "Help" -> AppDestination.Help
                "About" -> AppDestination.About
                else -> null
            }
        }.getOrNull()
    }
}
