package com.qrlens.dip.generator

import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.encoder.Encoder
import com.qrlens.dip.barcode.BarcodeFormatType
import java.util.Locale

/**
 * Pure Kotlin vector SVG exporter for crisp, infinitely scalable QR codes & 1D barcodes.
 */
object QrSvgExporter {

    fun buildQrSvg(
        content: String,
        style: QrRenderStyle
    ): Result<String> = runCatching {
        require(content.isNotBlank()) { "QR content cannot be empty." }
        val effectiveEc = if (style.centerLogo != null && style.errorCorrection.ordinal < QrErrorCorrection.QUARTILE.ordinal) {
            QrErrorCorrection.QUARTILE
        } else {
            style.errorCorrection
        }
        val qrCode = Encoder.encode(content, effectiveEc.zxingLevel, mapOf(EncodeHintType.CHARACTER_SET to "UTF-8"))
        val matrix = qrCode.matrix
        val modules = matrix.width
        val quiet = style.quietZoneModules.coerceIn(1, 6)
        val total = modules + quiet * 2
        val unit = 10
        val width = total * unit
        val extraLabelH = if (style.frameLabel.isNotBlank()) 46 else 0
        val height = width + extraLabelH

        val fgHex = toHexRgb(style.foregroundColor)
        val bgHex = toHexRgb(style.backgroundColor)
        val gradEndHex = style.gradientEndColor?.let { toHexRgb(it) }
        val fillAttr = if (gradEndHex != null && gradEndHex != fgHex) "url(#qrGrad)" else fgHex

        buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $width $height" width="$width" height="$height">""")
            if (gradEndHex != null && gradEndHex != fgHex) {
                appendLine("""  <defs>""")
                appendLine("""    <linearGradient id="qrGrad" x1="0%" y1="0%" x2="100%" y2="100%">""")
                appendLine("""      <stop offset="0%" stop-color="$fgHex"/>""")
                appendLine("""      <stop offset="100%" stop-color="$gradEndHex"/>""")
                appendLine("""    </linearGradient>""")
                appendLine("""  </defs>""")
            }
            if (!style.transparentBackground) {
                appendLine("""  <rect x="0" y="0" width="$width" height="$height" fill="$bgHex"/>""")
            }

            fun isFinderCell(mx: Int, my: Int): Boolean =
                (mx < 7 && my < 7) || (mx >= modules - 7 && my < 7) || (mx < 7 && my >= modules - 7)

            val finderPositions = listOf(0 to 0, (modules - 7) to 0, 0 to (modules - 7))
            for ((fx, fy) in finderPositions) {
                val x = (fx + quiet) * unit
                val y = (fy + quiet) * unit
                val s = 7 * unit
                val bgFill = if (style.transparentBackground) "#FFFFFF" else bgHex
                when (style.finderShape) {
                    QrFinderShape.SQUARE -> {
                        appendLine("""  <rect x="$x" y="$y" width="$s" height="$s" fill="$fillAttr"/>""")
                        appendLine("""  <rect x="${x + unit}" y="${y + unit}" width="${s - 2 * unit}" height="${s - 2 * unit}" fill="$bgFill"/>""")
                        appendLine("""  <rect x="${x + 2 * unit}" y="${y + 2 * unit}" width="${s - 4 * unit}" height="${s - 4 * unit}" fill="$fillAttr"/>""")
                    }
                    QrFinderShape.ROUNDED -> {
                        appendLine("""  <rect x="$x" y="$y" width="$s" height="$s" rx="${unit * 1.5}" fill="$fillAttr"/>""")
                        appendLine("""  <rect x="${x + unit}" y="${y + unit}" width="${s - 2 * unit}" height="${s - 2 * unit}" rx="$unit" fill="$bgFill"/>""")
                        appendLine("""  <rect x="${x + 2 * unit}" y="${y + 2 * unit}" width="${s - 4 * unit}" height="${s - 4 * unit}" rx="${unit * 0.7}" fill="$fillAttr"/>""")
                    }
                    QrFinderShape.CIRCLE -> {
                        val cx = x + s / 2.0
                        val cy = y + s / 2.0
                        appendLine("""  <circle cx="$cx" cy="$cy" r="${s / 2.0}" fill="$fillAttr"/>""")
                        appendLine("""  <circle cx="$cx" cy="$cy" r="${(s - 2 * unit) / 2.0}" fill="$bgFill"/>""")
                        appendLine("""  <circle cx="$cx" cy="$cy" r="${(s - 4 * unit) / 2.0}" fill="$fillAttr"/>""")
                    }
                }
            }

            for (my in 0 until modules) {
                for (mx in 0 until modules) {
                    if (isFinderCell(mx, my)) continue
                    if (matrix.get(mx, my).toInt() != 1) continue
                    val x = (mx + quiet) * unit
                    val y = (my + quiet) * unit
                    when (style.moduleShape) {
                        QrModuleShape.SQUARE -> {
                            appendLine("""  <rect x="$x" y="$y" width="$unit" height="$unit" fill="$fillAttr"/>""")
                        }
                        QrModuleShape.ROUNDED -> {
                            appendLine("""  <rect x="${x + 0.5}" y="${y + 0.5}" width="${unit - 1}" height="${unit - 1}" rx="${unit * 0.3}" fill="$fillAttr"/>""")
                        }
                        QrModuleShape.DOTS -> {
                            appendLine("""  <circle cx="${x + unit / 2.0}" cy="${y + unit / 2.0}" r="${unit * 0.43}" fill="$fillAttr"/>""")
                        }
                    }
                }
            }

            if (style.frameLabel.isNotBlank()) {
                val safeLabel = escapeXml(style.frameLabel.trim().take(28))
                appendLine("""  <text x="${width / 2}" y="${width + 28}" font-family="sans-serif" font-weight="bold" font-size="18" text-anchor="middle" fill="$fgHex">$safeLabel</text>""")
            }
            append("</svg>")
        }
    }

    fun build1DBarcodeSvg(
        content: String,
        format: BarcodeFormatType,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        transparentBackground: Boolean = false,
        customLabel: String = ""
    ): Result<String> = runCatching {
        require(content.isNotBlank()) { "Barcode content cannot be empty." }
        val zxingFormat: BarcodeFormat = format.zxingFormat ?: error("Unsupported 1D format")
        val bitMatrix = MultiFormatWriter().encode(
            content,
            zxingFormat,
            400,
            160,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 8)
        )
        val w = bitMatrix.width
        val h = bitMatrix.height
        val totalH = h + 34
        val fgHex = toHexRgb(foregroundColor)
        val bgHex = toHexRgb(backgroundColor)
        val caption = escapeXml(customLabel.ifBlank { content }.take(40))

        buildString {
            appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
            appendLine("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $w $totalH" width="$w" height="$totalH">""")
            if (!transparentBackground) {
                appendLine("""  <rect x="0" y="0" width="$w" height="$totalH" fill="$bgHex"/>""")
            }
            // Merge horizontal runs across single scanline row (1D barcode bars span top to bottom)
            var x = 0
            val midY = h / 2
            while (x < w) {
                if (bitMatrix.get(x, midY)) {
                    val startX = x
                    while (x < w && bitMatrix.get(x, midY)) x++
                    appendLine("""  <rect x="$startX" y="0" width="${x - startX}" height="$h" fill="$fgHex"/>""")
                } else {
                    x++
                }
            }
            appendLine("""  <text x="${w / 2}" y="${h + 24}" font-family="monospace" font-size="16" text-anchor="middle" fill="$fgHex">$caption</text>""")
            append("</svg>")
        }
    }

    private fun toHexRgb(argb: Int): String =
        String.format(Locale.US, "#%06X", 0xFFFFFF and argb)

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
