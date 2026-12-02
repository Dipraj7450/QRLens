package com.qrlens.dip.export

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.qrlens.dip.history.ScanRecordEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CsvExportScope(val label: String) {
    ALL("All Scans"),
    FILTERED("Filtered Results"),
    SELECTED("Selected Scans")
}

object CsvExporter {

    private val dateFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }
    private val timeFormatter = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.US)
    }

    fun generateCsvString(
        records: List<ScanRecordEntity>,
        includeInventoryColumns: Boolean = true,
        includeUtf8Bom: Boolean = true
    ): String {
        val sb = StringBuilder()
        if (includeUtf8Bom) {
            sb.append('\uFEFF')
        }

        val headers = mutableListOf(
            "ID",
            "Barcode Format",
            "Content Type",
            "Scanned Content",
            "Date",
            "Time",
            "Annotation",
            "Favorite Status"
        )
        if (includeInventoryColumns) {
            headers += listOf(
                "Inventory Item",
                "Quantity",
                "SKU",
                "Category",
                "Product Description"
            )
        }
        sb.append(headers.joinToString(",") { escapeCsvField(it) }).append("\r\n")

        for (record in records) {
            val dt = Date(record.timestampMillis)
            val dateStr = dateFormatter.get()?.format(dt).orEmpty()
            val timeStr = timeFormatter.get()?.format(dt).orEmpty()
            val formatLabel = buildString {
                append(record.formatEnum().displayName)
                val subtype = record.subtypeEnum()
                if (subtype.badgeLabel.isNotEmpty()) {
                    append(" (").append(subtype.badgeLabel).append(")")
                }
            }

            val row = mutableListOf(
                record.id.toString(),
                formatLabel,
                record.contentTypeEnum().displayName,
                record.rawValue,
                dateStr,
                timeStr,
                record.note,
                if (record.isFavorite) "Favorite" else "No"
            )
            if (includeInventoryColumns) {
                row += listOf(
                    if (record.isInventoryItem) "Yes" else "No",
                    if (record.isInventoryItem) record.inventoryQuantity.toString() else "",
                    record.inventorySku,
                    record.inventoryCategory,
                    record.productDescription
                )
            }
            sb.append(row.joinToString(",") { escapeCsvField(it) }).append("\r\n")
        }
        return sb.toString()
    }

    fun escapeCsvField(value: String): String {
        val needsQuotes = value.contains(',') ||
            value.contains('"') ||
            value.contains('\n') ||
            value.contains('\r')
        if (!needsQuotes) return value
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        csvContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(csvContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file stream.")
        }
    }

    suspend fun writeTempShareCsv(
        context: Context,
        csvContent: String,
        fileName: String = "qrlens_export.csv"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val file = File(dir, fileName)
            file.writeText(csvContent, Charsets.UTF_8)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }
}
