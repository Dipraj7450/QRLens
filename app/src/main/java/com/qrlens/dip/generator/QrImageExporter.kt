package com.qrlens.dip.generator

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.qrlens.dip.settings.QrExportFormatOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BatchExportEntry(
    val index: Int,
    val title: String,
    val payload: String,
    val bitmap: Bitmap?,
    val svgContent: String? = null
)

object QrImageExporter {

    private fun compressBitmap(
        bitmap: Bitmap,
        format: QrExportFormatOption,
        out: OutputStream
    ): Boolean {
        val compressFmt = when (format) {
            QrExportFormatOption.JPEG -> Bitmap.CompressFormat.JPEG
            QrExportFormatOption.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSLESS
            } else {
                @Suppress("DEPRECATION")
                Bitmap.CompressFormat.WEBP
            }
            else -> Bitmap.CompressFormat.PNG
        }
        val source = if (format == QrExportFormatOption.JPEG) {
            // JPEG has no alpha channel; flatten onto white so transparent QR doesn't go black
            val flattened = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flattened)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(bitmap, 0f, 0f, null)
            flattened
        } else {
            bitmap
        }
        return try {
            source.compress(compressFmt, if (format == QrExportFormatOption.JPEG) 95 else 100, out)
        } finally {
            if (source !== bitmap) source.recycle()
        }
    }

    suspend fun savePngToUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap
    ): Result<Unit> = saveImageToUri(context, uri, bitmap, QrExportFormatOption.PNG)

    suspend fun saveImageToUri(
        context: Context,
        uri: Uri,
        bitmap: Bitmap,
        format: QrExportFormatOption = QrExportFormatOption.PNG
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                check(compressBitmap(bitmap, format, out)) {
                    "Failed to encode ${format.name} image."
                }
                out.flush()
            } ?: error("Could not open destination file.")
        }
    }

    suspend fun saveSvgToUri(
        context: Context,
        uri: Uri,
        svgContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(svgContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Could not open destination SVG file.")
        }
    }

    suspend fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        displayTitle: String,
        format: QrExportFormatOption = QrExportFormatOption.PNG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val rasterFmt = if (format == QrExportFormatOption.SVG) QrExportFormatOption.PNG else format
            val safeName = displayTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(32).ifBlank { "qrlens_code" }
            val fileName = "${safeName}_${System.currentTimeMillis()}.${rasterFmt.extension}"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, rasterFmt.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/QRLens")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create gallery entry.")
            resolver.openOutputStream(uri)?.use { out ->
                check(compressBitmap(bitmap, rasterFmt, out)) {
                    "Failed to encode ${rasterFmt.name}."
                }
                out.flush()
            } ?: error("Failed to write gallery image.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publish = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(uri, publish, null, null)
            }
            uri
        }
    }

    suspend fun createShareUri(
        context: Context,
        bitmap: Bitmap,
        fileName: String = "qrlens_code.png",
        format: QrExportFormatOption = QrExportFormatOption.PNG
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val rasterFmt = if (format == QrExportFormatOption.SVG) QrExportFormatOption.PNG else format
            val dir = File(context.cacheDir, "qr_images").apply { mkdirs() }
            val file = File(dir, fileName)
            file.outputStream().use { out ->
                check(compressBitmap(bitmap, rasterFmt, out)) {
                    "Failed to encode image."
                }
                out.flush()
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        }
    }

    suspend fun copyImageToClipboard(
        context: Context,
        bitmap: Bitmap,
        label: String = "QRLens Code"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val uriResult = createShareUri(context, bitmap, "qrlens_clip.png")
        uriResult.mapCatching { uri ->
            withContext(Dispatchers.Main) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newUri(context.contentResolver, label, uri))
            }
        }
    }

    fun printBitmap(
        context: Context,
        bitmap: Bitmap,
        jobName: String = "QRLens Code",
        caption: String = "",
        scalePercent: Int = 65,
        copiesPerPage: Int = 1,
        includeCaption: Boolean = true
    ): Result<Unit> = runCatching {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: error("Print service unavailable on this device.")
        val safeScale = scalePercent.coerceIn(40, 90) / 100f
        val safeCopies = if (copiesPerPage in listOf(1, 2, 4)) copiesPerPage else 1
        val adapter = object : PrintDocumentAdapter() {
            private var pdfDocument: PrintedPdfDocument? = null
            private var totalPages = 1

            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                pdfDocument = PrintedPdfDocument(context, newAttributes)
                totalPages = 1
                val info = PrintDocumentInfo.Builder("qrlens_print.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                    .setPageCount(totalPages)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                val doc = pdfDocument ?: run {
                    callback.onWriteFailed("PDF document uninitialized")
                    return
                }
                try {
                    val page = doc.startPage(0)
                    val canvas: Canvas = page.canvas
                    val contentW = page.info.pageWidth
                    val contentH = page.info.pageHeight
                    val cols = if (safeCopies == 4) 2 else 1
                    val rows = when (safeCopies) {
                        4 -> 2
                        2 -> 2
                        else -> 1
                    }
                    val cellW = contentW / cols
                    val cellH = contentH / rows
                    val aspectRatio = bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1).toFloat()
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.BLACK
                        textSize = (cellW * 0.036f).coerceIn(9f, 14f)
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.SANS_SERIF
                    }

                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val cellLeft = c * cellW
                            val cellTop = r * cellH
                            val maxW = (cellW * safeScale).toInt()
                            val maxH = (cellH * safeScale).toInt()
                            var drawW = minOf(maxW, maxH)
                            var drawH = (drawW * aspectRatio).toInt()
                            if (drawH > maxH) {
                                drawH = maxH
                                drawW = (drawH / aspectRatio.coerceAtLeast(0.1f)).toInt()
                            }
                            val left = cellLeft + (cellW - drawW) / 2
                            val top = cellTop + (cellH - drawH) / 2 - if (includeCaption && caption.isNotBlank()) 10 else 0
                            canvas.drawBitmap(
                                bitmap,
                                null,
                                Rect(left, top, left + drawW, top + drawH),
                                null
                            )
                            if (includeCaption && caption.isNotBlank()) {
                                canvas.drawText(
                                    caption.take(42),
                                    cellLeft + cellW / 2f,
                                    top + drawH + 16f,
                                    textPaint
                                )
                            }
                        }
                    }
                    doc.finishPage(page)
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        doc.writeTo(out)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.localizedMessage ?: "Print write error")
                } finally {
                    doc.close()
                    pdfDocument = null
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    suspend fun exportBatchZipToUri(
        context: Context,
        uri: Uri,
        entries: List<BatchExportEntry>,
        format: QrExportFormatOption = QrExportFormatOption.PNG,
        filePrefix: String = "qr"
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(entries.isNotEmpty()) { "No batch codes to export." }
            val cleanPrefix = filePrefix.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "qr" }
            val ext = format.extension
            context.contentResolver.openOutputStream(uri)?.use { rawOut ->
                ZipOutputStream(rawOut).use { zip ->
                    val manifest = StringBuilder("index,title,payload,file\n")
                    entries.forEach { entry ->
                        val safeTitle = entry.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "code" }
                        val entryName = "${cleanPrefix}_${entry.index + 1}_$safeTitle.$ext"
                        if (format == QrExportFormatOption.SVG && entry.svgContent != null) {
                            zip.putNextEntry(ZipEntry(entryName))
                            zip.write(entry.svgContent.toByteArray(Charsets.UTF_8))
                            zip.closeEntry()
                        } else if (entry.bitmap != null) {
                            zip.putNextEntry(ZipEntry(entryName))
                            compressBitmap(entry.bitmap, format, zip)
                            zip.closeEntry()
                        }
                        val escapedPayload = "\"${entry.payload.replace("\"", "\"\"")}\""
                        val escapedTitle = "\"${entry.title.replace("\"", "\"\"")}\""
                        manifest.append("${entry.index + 1},$escapedTitle,$escapedPayload,$entryName\n")
                    }
                    zip.putNextEntry(ZipEntry("batch_manifest.csv"))
                    zip.write(manifest.toString().toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
                rawOut.flush()
            } ?: error("Could not open batch ZIP destination.")
            entries.size
        }
    }
}
