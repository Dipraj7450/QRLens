package com.qrlens.dip.generator

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.ColorUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import com.qrlens.dip.barcode.BarcodeFormatType

enum class QrErrorCorrection(val label: String, val zxingLevel: ErrorCorrectionLevel) {
    LOW("Low (7%)", ErrorCorrectionLevel.L),
    MEDIUM("Medium (15%)", ErrorCorrectionLevel.M),
    QUARTILE("Quartile (25%)", ErrorCorrectionLevel.Q),
    HIGH("High (30%)", ErrorCorrectionLevel.H)
}

data class QrRenderStyle(
    val sizePx: Int = 1024,
    val foregroundColor: Int = Color.BLACK,
    val backgroundColor: Int = Color.WHITE,
    val gradientEndColor: Int? = null,
    val transparentBackground: Boolean = false,
    val errorCorrection: QrErrorCorrection = QrErrorCorrection.MEDIUM,
    val moduleShape: QrModuleShape = QrModuleShape.SQUARE,
    val finderShape: QrFinderShape = QrFinderShape.SQUARE,
    val centerLogo: Bitmap? = null,
    val frameLabel: String = "",
    val quietZoneModules: Int = 2,
    val logoScaleFraction: Float = 0.21f
)

data class QrQualityReport(
    val contrastRatio: Double,
    val hasLowContrast: Boolean,
    val payloadLength: Int,
    val estimatedModuleCount: Int,
    val isHighDensity: Boolean,
    val contrastWarning: String? = null,
    val densityWarning: String? = null
)

object QrQualityAdvisor {

    fun analyze(
        content: String,
        foregroundArgb: Int,
        backgroundArgb: Int,
        transparentBg: Boolean,
        errorCorrection: QrErrorCorrection,
        is1DBarcode: Boolean = false,
        checkLength: Boolean = true,
        checkContrast: Boolean = true
    ): QrQualityReport {
        val ratio = if (transparentBg) {
            7.0
        } else {
            runCatching { ColorUtils.calculateContrast(foregroundArgb, backgroundArgb) }
                .getOrDefault(1.0)
        }
        val lowContrast = checkContrast && !transparentBg && ratio < 3.0
        val contrastMsg = if (lowContrast) {
            String.format(
                java.util.Locale.US,
                "Low color contrast (%.1f:1). Scanners work reliably at ≥ 3.0:1 contrast.",
                ratio
            )
        } else {
            null
        }

        val moduleCount = if (!is1DBarcode && content.isNotBlank()) {
            runCatching {
                Encoder.encode(
                    content,
                    errorCorrection.zxingLevel,
                    mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
                ).matrix.width
            }.getOrDefault(0)
        } else {
            0
        }

        val highDensity = checkLength && (
            (!is1DBarcode && (content.length > 260 || moduleCount >= 53)) ||
                (is1DBarcode && content.length > 32)
            )
        val densityMsg = if (highDensity) {
            if (is1DBarcode) {
                "Long 1D barcode (${content.length} chars) may print tightly. Export at ≥ 1024px."
            } else {
                "Dense QR (${content.length} chars, ${moduleCount}×${moduleCount} modules). Consider shorter text, Low/Medium EC, or 1024px+ export."
            }
        } else {
            null
        }

        return QrQualityReport(
            contrastRatio = ratio,
            hasLowContrast = lowContrast,
            payloadLength = content.length,
            estimatedModuleCount = moduleCount,
            isHighDensity = highDensity,
            contrastWarning = contrastMsg,
            densityWarning = densityMsg
        )
    }
}

object QrCodeEncoder {

    fun encodeQrBitmap(
        content: String,
        sizePx: Int = 1024,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        errorCorrection: QrErrorCorrection = QrErrorCorrection.MEDIUM
    ): Result<Bitmap> = encodeStyledQrBitmap(
        content = content,
        style = QrRenderStyle(
            sizePx = sizePx,
            foregroundColor = foregroundColor,
            backgroundColor = backgroundColor,
            errorCorrection = errorCorrection
        )
    )

    fun encodeStyledQrBitmap(
        content: String,
        style: QrRenderStyle
    ): Result<Bitmap> = runCatching {
        require(content.isNotBlank()) { "QR content cannot be empty." }
        val effectiveEc = if (style.centerLogo != null && style.errorCorrection.ordinal < QrErrorCorrection.QUARTILE.ordinal) {
            QrErrorCorrection.QUARTILE
        } else {
            style.errorCorrection
        }
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val qrCode = Encoder.encode(content, effectiveEc.zxingLevel, hints)
        val matrix = qrCode.matrix
        val modules = matrix.width
        val quietModules = style.quietZoneModules.coerceIn(1, 6)
        val totalModules = modules + quietModules * 2

        val width = style.sizePx.coerceIn(256, 2048)
        val hasLabel = style.frameLabel.isNotBlank()
        val labelExtraHeight = if (hasLabel) (width * 0.14f).toInt() else 0
        val height = width + labelExtraHeight

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (!style.transparentBackground) {
            canvas.drawColor(style.backgroundColor)
        } else {
            canvas.drawColor(Color.TRANSPARENT)
        }

        val moduleSize = width.toFloat() / totalModules.toFloat()
        val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.FILL
            if (style.gradientEndColor != null && style.gradientEndColor != style.foregroundColor) {
                shader = LinearGradient(
                    0f, 0f, width.toFloat(), width.toFloat(),
                    style.foregroundColor,
                    style.gradientEndColor,
                    Shader.TileMode.CLAMP
                )
            } else {
                color = style.foregroundColor
            }
        }

        val finderPositions = listOf(
            0 to 0,
            (modules - 7) to 0,
            0 to (modules - 7)
        )

        fun isFinderCell(mx: Int, my: Int): Boolean {
            return (mx < 7 && my < 7) ||
                (mx >= modules - 7 && my < 7) ||
                (mx < 7 && my >= modules - 7)
        }

        for ((fx, fy) in finderPositions) {
            val left = (fx + quietModules) * moduleSize
            val top = (fy + quietModules) * moduleSize
            val finderPx = 7f * moduleSize
            drawFinderPattern(
                canvas = canvas,
                left = left,
                top = top,
                size = finderPx,
                moduleSize = moduleSize,
                shape = style.finderShape,
                fgPaint = fgPaint,
                bgColor = if (style.transparentBackground) Color.TRANSPARENT else style.backgroundColor
            )
        }

        val rect = RectF()
        for (my in 0 until modules) {
            for (mx in 0 until modules) {
                if (isFinderCell(mx, my)) continue
                if (matrix.get(mx, my).toInt() != 1) continue

                val left = (mx + quietModules) * moduleSize
                val top = (my + quietModules) * moduleSize
                val cx = left + moduleSize / 2f
                val cy = top + moduleSize / 2f

                when (style.moduleShape) {
                    QrModuleShape.SQUARE -> {
                        canvas.drawRect(left, top, left + moduleSize + 0.35f, top + moduleSize + 0.35f, fgPaint)
                    }
                    QrModuleShape.ROUNDED -> {
                        val inset = moduleSize * 0.06f
                        rect.set(left + inset, top + inset, left + moduleSize - inset, top + moduleSize - inset)
                        val r = moduleSize * 0.30f
                        canvas.drawRoundRect(rect, r, r, fgPaint)
                    }
                    QrModuleShape.DOTS -> {
                        canvas.drawCircle(cx, cy, moduleSize * 0.43f, fgPaint)
                    }
                }
            }
        }

        style.centerLogo?.let { logo ->
            val scale = style.logoScaleFraction.coerceIn(0.14f, 0.28f)
            val logoBoxSize = width * scale
            val left = (width - logoBoxSize) / 2f
            val top = (width - logoBoxSize) / 2f
            val pad = width * 0.025f
            val bgRect = RectF(left - pad, top - pad, left + logoBoxSize + pad, top + logoBoxSize + pad)
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (style.transparentBackground) Color.WHITE else style.backgroundColor
                this.style = Paint.Style.FILL
            }
            val r = logoBoxSize * 0.22f
            canvas.drawRoundRect(bgRect, r, r, haloPaint)
            val dstRect = RectF(left, top, left + logoBoxSize, top + logoBoxSize)
            canvas.drawBitmap(logo, null, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        }

        if (hasLabel) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = style.foregroundColor
                textSize = width * 0.055f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val textY = width + labelExtraHeight * 0.56f
            canvas.drawText(style.frameLabel.trim().take(28), width / 2f, textY, textPaint)
        }

        bitmap
    }

    fun encodeBarcodeBitmap(
        content: String,
        format: BarcodeFormatType,
        widthPx: Int = 1200,
        heightPx: Int = 480,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        transparentBackground: Boolean = false,
        showHumanReadableText: Boolean = true,
        customLabel: String = ""
    ): Result<Bitmap> = runCatching {
        require(content.isNotBlank()) { "Barcode content cannot be empty." }
        val zxingFormat: BarcodeFormat = format.zxingFormat
            ?: error("${format.displayName} is not supported for generation.")
        val w = widthPx.coerceIn(480, 2048)
        val h = heightPx.coerceIn(220, 1200)
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 16
        )
        val bitMatrix: BitMatrix = MultiFormatWriter().encode(content, zxingFormat, w, h, hints)

        val textHeight = if (showHumanReadableText) (h * 0.22f).toInt().coerceAtLeast(44) else 0
        val totalH = h + textHeight
        val bitmap = Bitmap.createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (!transparentBackground) {
            canvas.drawColor(backgroundColor)
        } else {
            canvas.drawColor(Color.TRANSPARENT)
        }

        val paint = Paint().apply {
            color = foregroundColor
            style = Paint.Style.FILL
        }

        val scaleX = w.toFloat() / bitMatrix.width.toFloat()
        val scaleY = h.toFloat() / bitMatrix.height.toFloat()
        for (y in 0 until bitMatrix.height) {
            for (x in 0 until bitMatrix.width) {
                if (bitMatrix.get(x, y)) {
                    canvas.drawRect(
                        x * scaleX,
                        y * scaleY,
                        (x + 1) * scaleX,
                        (y + 1) * scaleY,
                        paint
                    )
                }
            }
        }

        if (showHumanReadableText) {
            val caption = customLabel.ifBlank { content }
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = foregroundColor
                textSize = (textHeight * 0.56f).coerceIn(24f, 44f)
                textAlign = Paint.Align.CENTER
                typeface = Typeface.MONOSPACE
            }
            val textY = h + textHeight * 0.68f
            canvas.drawText(caption.take(40), w / 2f, textY, textPaint)
        }

        bitmap
    }

    private fun drawFinderPattern(
        canvas: Canvas,
        left: Float,
        top: Float,
        size: Float,
        moduleSize: Float,
        shape: QrFinderShape,
        fgPaint: Paint,
        bgColor: Int
    ) {
        val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bgColor
            style = Paint.Style.FILL
            if (bgColor == Color.TRANSPARENT) {
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
            }
        }

        val outerRect = RectF(left, top, left + size, top + size)
        val midInset = moduleSize
        val midRect = RectF(left + midInset, top + midInset, left + size - midInset, top + size - midInset)
        val innerInset = moduleSize * 2f
        val innerRect = RectF(left + innerInset, top + innerInset, left + size - innerInset, top + size - innerInset)

        when (shape) {
            QrFinderShape.SQUARE -> {
                canvas.drawRect(outerRect, fgPaint)
                canvas.drawRect(midRect, clearPaint)
                canvas.drawRect(innerRect, fgPaint)
            }
            QrFinderShape.ROUNDED -> {
                canvas.drawRoundRect(outerRect, moduleSize * 1.6f, moduleSize * 1.6f, fgPaint)
                canvas.drawRoundRect(midRect, moduleSize * 1.1f, moduleSize * 1.1f, clearPaint)
                canvas.drawRoundRect(innerRect, moduleSize * 0.75f, moduleSize * 0.75f, fgPaint)
            }
            QrFinderShape.CIRCLE -> {
                val cx = left + size / 2f
                val cy = top + size / 2f
                canvas.drawCircle(cx, cy, size / 2f, fgPaint)
                canvas.drawCircle(cx, cy, (size - moduleSize * 2f) / 2f, clearPaint)
                canvas.drawCircle(cx, cy, (size - moduleSize * 4f) / 2f, fgPaint)
            }
        }
    }
}
