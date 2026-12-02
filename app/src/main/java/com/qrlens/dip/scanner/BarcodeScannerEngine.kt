package com.qrlens.dip.scanner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode as MlKitBarcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.Result as ZxingResult
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.multi.GenericMultipleBarcodeReader
import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.settings.DecoderModeOption
import com.qrlens.dip.settings.ScanAreaModeOption
import com.qrlens.dip.settings.ScanSensitivityOption
import com.qrlens.dip.settings.ScannerScanMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class NormRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
}

data class DetectedBarcode(
    val rawValue: String,
    val format: BarcodeFormatType,
    val contentType: ContentType,
    val displayTitle: String,
    val latencyMs: Long = 0L,
    val sizeFraction: Float = 0.35f,
    val boundingBox: NormRect? = null,
    val orientationDegrees: Int = 0,
    val confidenceScore: Float = 1.0f,
    val isMirrored: Boolean = false
)

enum class DistanceGuidanceHint(val message: String?) {
    NONE(null),
    OPTIMAL("Target locked • Hold steady"),
    MOVE_CLOSER("Move closer to code"),
    MOVE_FARTHER("Move slightly farther away")
}

data class ScannerAnalysisConfig(
    val enabledFormats: Set<BarcodeFormatType> = BarcodeFormatType.selectableFormats.toSet(),
    val sensitivity: ScanSensitivityOption = ScanSensitivityOption.NORMAL,
    val minBarcodeSizePercent: Int = 0,
    val scanAreaMode: ScanAreaModeOption = ScanAreaModeOption.FULL_FRAME,
    val scanRegionScale: Float = 0.64f,
    val scanRegionOffsetX: Float = 0f,
    val scanRegionOffsetY: Float = 0f,
    val centerOnlyScanning: Boolean = false,
    val decoderMode: DecoderModeOption = DecoderModeOption.HYBRID,
    val decoderFallbackEnabled: Boolean = true,
    val autoZoomThresholdPercent: Int = 14,
    val maxAutoZoom: Float = 3.0f,
    val scanMode: ScannerScanMode = ScannerScanMode.ALL_FORMATS,
    val enhanced360Mode: Boolean = false,
    val frameRotationDegrees: Int = 0,
    val sensorOrientationDegrees: Int = 90,
    val deviceOrientationDegrees: Int = 0,
    val isFrontCamera: Boolean = false
)

data class FrameAnalysisResult(
    val codes: List<DetectedBarcode> = emptyList(),
    val averageLuma: Int = 128,
    val maxCodeFillFraction: Float = 0f,
    val distanceHint: DistanceGuidanceHint = DistanceGuidanceHint.NONE,
    val engineUsed: String = "Hybrid",
    val imageRotationDeg: Int = 0,
    val sensorOrientationDeg: Int = 90,
    val deviceOrientationDeg: Int = 0,
    val isFrontCamera: Boolean = false
)

enum class ImageCropPreset(val label: String) {
    FULL("Full"),
    CENTER("Center"),
    TOP("Top"),
    BOTTOM("Bottom")
}

data class ImageScanResult(
    val previewBitmap: Bitmap?,
    val codes: List<DetectedBarcode>
)

/**
 * Scanner Engine 2.0 — 360° Hybrid Offline Engine:
 * 1) Bundled Google ML Kit Barcode Scanning (fast 360° orientation & perspective recovery)
 * 2) ZXing Core fallback/parallel offline engine with:
 *    - Scan Mode filtering (All, QR Only, 1D Barcodes Only, Smart Auto)
 *    - Upright coordinate normalization across 0°/90°/180°/270° + front camera mirroring
 *    - Multi-code simultaneous detection via GenericMultipleBarcodeReader
 *    - Low-resolution 0.5x downsampled pass for oversized/dense/noisy codes
 *    - Optional Enhanced 360° multi-angle + inverted + mirrored passes
 *    - Normalized upright bounding boxes & orientation angles for reticle highlighting
 */
class BarcodeScannerEngine {

    private val lock = Any()
    private var cachedFormats: Set<BarcodeFormatType>? = null
    private var cachedSensitivity: ScanSensitivityOption? = null
    private var liveReader: MultiFormatReader? = null
    private var mlKitScanner: BarcodeScanner? = null
    private var mlKitFormats: Set<BarcodeFormatType>? = null
    private var mlKitUnavailable = false

    private var yBuffer = ByteArray(0)
    private var uprightYBuffer = ByteArray(0)
    private var rotatedYBuffer = ByteArray(0)
    private var scratchYBuffer = ByteArray(0)
    private var downsampledYBuffer = ByteArray(0)
    private var frameCounter = 0

    companion object {
        fun resolveEffectiveFormats(
            enabledFormats: Set<BarcodeFormatType>,
            scanMode: ScannerScanMode
        ): Set<BarcodeFormatType> {
            val base = enabledFormats.ifEmpty { BarcodeFormatType.selectableFormats.toSet() }
            return when (scanMode) {
                ScannerScanMode.ALL_FORMATS,
                ScannerScanMode.SMART_AUTO -> base
                ScannerScanMode.QR_ONLY -> {
                    if (BarcodeFormatType.QR_CODE in base) setOf(BarcodeFormatType.QR_CODE)
                    else setOf(BarcodeFormatType.QR_CODE)
                }
                ScannerScanMode.BARCODE_ONLY -> {
                    base.filter { !it.is2D }.toSet().ifEmpty {
                        BarcodeFormatType.selectableFormats.filter { !it.is2D }.toSet()
                    }
                }
            }
        }
    }

    private fun getLiveReader(
        enabledFormats: Set<BarcodeFormatType>,
        sensitivity: ScanSensitivityOption
    ): MultiFormatReader {
        val normalized = enabledFormats.ifEmpty { BarcodeFormatType.selectableFormats.toSet() }
        val existing = liveReader
        if (existing != null && cachedFormats == normalized && cachedSensitivity == sensitivity) {
            return existing
        }
        val zxingFormats = BarcodeFormatType.toZxingFormats(normalized)
        val hints = buildMap<DecodeHintType, Any> {
            put(DecodeHintType.POSSIBLE_FORMATS, zxingFormats)
            put(DecodeHintType.CHARACTER_SET, "UTF-8")
            if (sensitivity.zxingTryHarder) {
                put(DecodeHintType.TRY_HARDER, true)
            }
        }
        return MultiFormatReader().apply { setHints(hints) }.also {
            liveReader = it
            cachedFormats = normalized
            cachedSensitivity = sensitivity
        }
    }

    private fun getMlKitScanner(enabledFormats: Set<BarcodeFormatType>): BarcodeScanner? {
        if (mlKitUnavailable) return null
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            mlKitUnavailable = true
            return null
        }
        val normalized = enabledFormats.ifEmpty { BarcodeFormatType.selectableFormats.toSet() }
        val existing = mlKitScanner
        if (existing != null && mlKitFormats == normalized) return existing

        val mapped = normalized.mapNotNull { it.mlKitFormat }.distinct()
        if (mapped.isEmpty()) return null

        return try {
            runCatching { existing?.close() }
            val builder = BarcodeScannerOptions.Builder()
            if (mapped.size == 1) {
                builder.setBarcodeFormats(mapped.first())
            } else {
                builder.setBarcodeFormats(mapped.first(), *mapped.drop(1).toIntArray())
            }
            BarcodeScanning.getClient(builder.build()).also {
                mlKitScanner = it
                mlKitFormats = normalized
            }
        } catch (_: Throwable) {
            mlKitUnavailable = true
            null
        }
    }

    @OptIn(ExperimentalGetImage::class)
    fun analyzeFrameSync(
        imageProxy: ImageProxy,
        enabledFormats: Set<BarcodeFormatType>
    ): List<DetectedBarcode> = analyzeFrame(
        imageProxy = imageProxy,
        config = ScannerAnalysisConfig(enabledFormats = enabledFormats)
    ).codes

    @OptIn(ExperimentalGetImage::class)
    fun analyzeFrame(
        imageProxy: ImageProxy,
        config: ScannerAnalysisConfig
    ): FrameAnalysisResult {
        val startMs = SystemClock.elapsedRealtime()
        val width = imageProxy.width
        val height = imageProxy.height
        if (width <= 0 || height <= 0 || imageProxy.planes.isEmpty()) {
            return FrameAnalysisResult()
        }

        val normalizedFormats = resolveEffectiveFormats(config.enabledFormats, config.scanMode)
        val rotationDeg = ((imageProxy.imageInfo.rotationDegrees % 360) + 360) % 360
        val effectiveConfig = config.copy(
            enabledFormats = normalizedFormats,
            frameRotationDegrees = rotationDeg
        )

        val yPlane = imageProxy.planes[0]
        val needed = width * height
        var avgLuma = 128

        synchronized(lock) {
            if (yBuffer.size < needed) {
                yBuffer = ByteArray(needed)
            }
            copyYPlaneToTightArray(
                buffer = yPlane.buffer,
                rowStride = yPlane.rowStride,
                pixelStride = yPlane.pixelStride,
                width = width,
                height = height,
                dest = yBuffer
            )
            avgLuma = estimateAverageLuma(yBuffer, needed)
            frameCounter++
        }

        val uprightW = if (rotationDeg % 180 != 0) height else width
        val uprightH = if (rotationDeg % 180 != 0) width else height
        val normRegion = computeNormalizedRegion(effectiveConfig)
        val tryMlKit = effectiveConfig.decoderMode != DecoderModeOption.ZXING_ONLY
        val tryZxing = effectiveConfig.decoderMode != DecoderModeOption.MLKIT_ONLY

        // Primary ML Kit pass (handles orientation natively using rotationDeg)
        if (tryMlKit) {
            val mediaImage = runCatching { imageProxy.image }.getOrNull()
            if (mediaImage != null) {
                val mlResults = decodeWithMlKit(
                    inputImage = InputImage.fromMediaImage(mediaImage, rotationDeg),
                    enabledFormats = normalizedFormats,
                    startMs = startMs,
                    uprightWidth = uprightW,
                    uprightHeight = uprightH,
                    minSizeFraction = effectiveConfig.minBarcodeSizePercent / 100f,
                    region = normRegion,
                    isFrontCamera = effectiveConfig.isFrontCamera
                )
                if (mlResults.isNotEmpty()) {
                    val maxSize = mlResults.maxOf { it.sizeFraction }
                    return FrameAnalysisResult(
                        codes = mlResults,
                        averageLuma = avgLuma,
                        maxCodeFillFraction = maxSize,
                        distanceHint = deriveDistanceHint(maxSize),
                        engineUsed = "ML Kit",
                        imageRotationDeg = rotationDeg,
                        sensorOrientationDeg = effectiveConfig.sensorOrientationDegrees,
                        deviceOrientationDeg = effectiveConfig.deviceOrientationDegrees,
                        isFrontCamera = effectiveConfig.isFrontCamera
                    )
                }
            }
        }

        // ZXing pass (if primary in ZXING_ONLY/HYBRID, or fallback when MLKIT_ONLY failed)
        if (tryZxing || effectiveConfig.decoderFallbackEnabled) {
            val zxingCodes = decodeLiveWithZxing(
                rawWidth = width,
                rawHeight = height,
                rotationDeg = rotationDeg,
                config = effectiveConfig,
                normalizedFormats = normalizedFormats,
                startMs = startMs
            )
            if (zxingCodes.isNotEmpty()) {
                val maxSize = zxingCodes.maxOf { it.sizeFraction }
                return FrameAnalysisResult(
                    codes = zxingCodes,
                    averageLuma = avgLuma,
                    maxCodeFillFraction = maxSize,
                    distanceHint = deriveDistanceHint(maxSize),
                    engineUsed = if (effectiveConfig.enhanced360Mode) "ZXing 360°" else "ZXing Core",
                    imageRotationDeg = rotationDeg,
                    sensorOrientationDeg = effectiveConfig.sensorOrientationDegrees,
                    deviceOrientationDeg = effectiveConfig.deviceOrientationDegrees,
                    isFrontCamera = effectiveConfig.isFrontCamera
                )
            }
        }

        // Fallback to ML Kit when ZXING_ONLY found nothing and fallback is enabled
        if (!tryMlKit && effectiveConfig.decoderFallbackEnabled) {
            val mediaImage = runCatching { imageProxy.image }.getOrNull()
            if (mediaImage != null) {
                val mlResults = decodeWithMlKit(
                    inputImage = InputImage.fromMediaImage(mediaImage, rotationDeg),
                    enabledFormats = normalizedFormats,
                    startMs = startMs,
                    uprightWidth = uprightW,
                    uprightHeight = uprightH,
                    minSizeFraction = effectiveConfig.minBarcodeSizePercent / 100f,
                    region = normRegion,
                    isFrontCamera = effectiveConfig.isFrontCamera
                )
                if (mlResults.isNotEmpty()) {
                    val maxSize = mlResults.maxOf { it.sizeFraction }
                    return FrameAnalysisResult(
                        codes = mlResults,
                        averageLuma = avgLuma,
                        maxCodeFillFraction = maxSize,
                        distanceHint = deriveDistanceHint(maxSize),
                        engineUsed = "ML Kit (Fallback)",
                        imageRotationDeg = rotationDeg,
                        sensorOrientationDeg = effectiveConfig.sensorOrientationDegrees,
                        deviceOrientationDeg = effectiveConfig.deviceOrientationDegrees,
                        isFrontCamera = effectiveConfig.isFrontCamera
                    )
                }
            }
        }

        return FrameAnalysisResult(
            codes = emptyList(),
            averageLuma = avgLuma,
            maxCodeFillFraction = 0f,
            distanceHint = DistanceGuidanceHint.NONE,
            engineUsed = effectiveConfig.decoderMode.label,
            imageRotationDeg = rotationDeg,
            sensorOrientationDeg = effectiveConfig.sensorOrientationDegrees,
            deviceOrientationDeg = effectiveConfig.deviceOrientationDegrees,
            isFrontCamera = effectiveConfig.isFrontCamera
        )
    }

    /**
     * Deterministic entrypoint for unit-testing live Y-plane normalization, rotation,
     * downsampling, mirroring, and scan-mode filtering without requiring a CameraX ImageProxy.
     */
    internal fun analyzeRawLuminanceForTest(
        yPlaneData: ByteArray,
        width: Int,
        height: Int,
        config: ScannerAnalysisConfig = ScannerAnalysisConfig()
    ): FrameAnalysisResult {
        if (width <= 0 || height <= 0 || yPlaneData.size < width * height) {
            return FrameAnalysisResult()
        }
        val startMs = SystemClock.elapsedRealtime()
        val normalizedFormats = resolveEffectiveFormats(config.enabledFormats, config.scanMode)
        val rotationDeg = ((config.frameRotationDegrees % 360) + 360) % 360
        val effectiveConfig = config.copy(
            enabledFormats = normalizedFormats,
            frameRotationDegrees = rotationDeg
        )
        val needed = width * height
        var avgLuma = 128
        synchronized(lock) {
            if (yBuffer.size < needed) {
                yBuffer = ByteArray(needed)
            }
            System.arraycopy(yPlaneData, 0, yBuffer, 0, needed)
            avgLuma = estimateAverageLuma(yBuffer, needed)
            frameCounter++
        }

        val codes = decodeLiveWithZxing(
            rawWidth = width,
            rawHeight = height,
            rotationDeg = rotationDeg,
            config = effectiveConfig,
            normalizedFormats = normalizedFormats,
            startMs = startMs
        )
        val maxSize = codes.maxOfOrNull { it.sizeFraction } ?: 0f
        return FrameAnalysisResult(
            codes = codes,
            averageLuma = avgLuma,
            maxCodeFillFraction = maxSize,
            distanceHint = deriveDistanceHint(maxSize),
            engineUsed = if (codes.isNotEmpty()) {
                if (effectiveConfig.enhanced360Mode) "ZXing 360°" else "ZXing Core"
            } else {
                effectiveConfig.decoderMode.label
            },
            imageRotationDeg = rotationDeg,
            sensorOrientationDeg = effectiveConfig.sensorOrientationDegrees,
            deviceOrientationDeg = effectiveConfig.deviceOrientationDegrees,
            isFrontCamera = effectiveConfig.isFrontCamera
        )
    }

    private fun decodeLiveWithZxing(
        rawWidth: Int,
        rawHeight: Int,
        rotationDeg: Int,
        config: ScannerAnalysisConfig,
        normalizedFormats: Set<BarcodeFormatType>,
        startMs: Long
    ): List<DetectedBarcode> = synchronized(lock) {
        val reader = getLiveReader(normalizedFormats, config.sensitivity)
        val totalPixels = rawWidth * rawHeight
        if (uprightYBuffer.size < totalPixels) {
            uprightYBuffer = ByteArray(totalPixels)
        }

        val uprightW: Int
        val uprightH: Int
        val activeUpright: ByteArray

        if (rotationDeg == 0 && !config.isFrontCamera) {
            uprightW = rawWidth
            uprightH = rawHeight
            activeUpright = yBuffer
        } else {
            uprightW = if (rotationDeg % 180 != 0) rawHeight else rawWidth
            uprightH = if (rotationDeg % 180 != 0) rawWidth else rawHeight
            transformYBufferToUpright(
                src = yBuffer,
                srcWidth = rawWidth,
                srcHeight = rawHeight,
                rotationDeg = rotationDeg,
                mirrorHorizontal = config.isFrontCamera,
                dest = uprightYBuffer
            )
            activeUpright = uprightYBuffer
        }

        val region = computeNormalizedRegion(config)
        val cropLeft = (uprightW * region.left).toInt().coerceIn(0, (uprightW - 32).coerceAtLeast(0))
        val cropTop = (uprightH * region.top).toInt().coerceIn(0, (uprightH - 32).coerceAtLeast(0))
        val cropW = (uprightW * (region.right - region.left)).toInt().coerceIn(min(64, uprightW), uprightW - cropLeft)
        val cropH = (uprightH * (region.bottom - region.top)).toInt().coerceIn(min(64, uprightH), uprightH - cropTop)
        val minSizeFrac = config.minBarcodeSizePercent / 100f

        fun runPass(
            buf: ByteArray,
            bufW: Int,
            bufH: Int,
            left: Int,
            top: Int,
            w: Int,
            h: Int,
            passAngleDeg: Int,
            invert: Boolean,
            mirrored: Boolean,
            useMulti: Boolean
        ): List<DetectedBarcode> {
            val rawResults = decodeYuvLuminanceMulti(
                reader = reader,
                yData = buf,
                dataWidth = bufW,
                dataHeight = bufH,
                left = left,
                top = top,
                cropWidth = w,
                cropHeight = h,
                invert = invert,
                tryMultiple = useMulti
            )
            if (rawResults.isEmpty()) return emptyList()
            val seen = mutableSetOf<String>()
            return rawResults.mapNotNull { res ->
                toDetectedBarcode(
                    result = res,
                    enabledFormats = normalizedFormats,
                    latencyMs = elapsedMs(startMs),
                    frameWidth = uprightW,
                    frameHeight = uprightH,
                    passWidth = w,
                    passHeight = h,
                    cropOffsetX = left,
                    cropOffsetY = top,
                    passRotationDeg = passAngleDeg,
                    isMirrored = mirrored
                )?.takeIf { item ->
                    (minSizeFrac <= 0f || item.sizeFraction >= minSizeFrac) &&
                        seen.add("${item.format.name}:${item.rawValue}")
                }
            }
        }

        // Pass 1: Upright ROI (fast path, multi-code aware)
        val roiHits = runPass(
            buf = activeUpright,
            bufW = uprightW,
            bufH = uprightH,
            left = cropLeft,
            top = cropTop,
            w = cropW,
            h = cropH,
            passAngleDeg = 0,
            invert = false,
            mirrored = false,
            useMulti = true
        )
        if (roiHits.isNotEmpty()) return@synchronized roiHits

        // Pass 2: Full Frame upright when FULL_FRAME enabled
        val allowFullFrame = !config.centerOnlyScanning && config.scanAreaMode == ScanAreaModeOption.FULL_FRAME
        val fullMod = when {
            config.enhanced360Mode -> 1
            config.sensitivity == ScanSensitivityOption.HIGH -> 2
            else -> 3
        }
        if (allowFullFrame && config.sensitivity != ScanSensitivityOption.LOW && frameCounter % fullMod == 0) {
            val fullHits = runPass(
                buf = activeUpright,
                bufW = uprightW,
                bufH = uprightH,
                left = 0,
                top = 0,
                w = uprightW,
                h = uprightH,
                passAngleDeg = 0,
                invert = false,
                mirrored = false,
                useMulti = true
            )
            if (fullHits.isNotEmpty()) return@synchronized fullHits
        }

        // Pass 3: Low-Res 0.5x downsampled pass (improves speed/decode on oversized or slightly blurry dense codes)
        val downMod = if (config.enhanced360Mode) 2 else 4
        if (uprightW >= 320 && uprightH >= 320 && frameCounter % downMod == 0) {
            val dsW = uprightW / 2
            val dsH = uprightH / 2
            val dsNeed = dsW * dsH
            if (downsampledYBuffer.size < dsNeed) {
                downsampledYBuffer = ByteArray(dsNeed)
            }
            downsample2x(activeUpright, uprightW, uprightH, downsampledYBuffer, dsW, dsH)
            val dsResults = decodeYuvLuminanceMulti(
                reader = reader,
                yData = downsampledYBuffer,
                dataWidth = dsW,
                dataHeight = dsH,
                left = 0,
                top = 0,
                cropWidth = dsW,
                cropHeight = dsH,
                invert = false,
                tryMultiple = false
            )
            if (dsResults.isNotEmpty()) {
                val mapped = dsResults.mapNotNull { res ->
                    toDetectedBarcode(
                        result = res,
                        enabledFormats = normalizedFormats,
                        latencyMs = elapsedMs(startMs),
                        frameWidth = dsW,
                        frameHeight = dsH,
                        passWidth = dsW,
                        passHeight = dsH,
                        cropOffsetX = 0,
                        cropOffsetY = 0,
                        passRotationDeg = 0,
                        isMirrored = false
                    )?.takeIf { minSizeFrac <= 0f || it.sizeFraction >= minSizeFrac }
                }
                if (mapped.isNotEmpty()) return@synchronized mapped
            }
        }

        // Pass 4: 90° rotated ROI pass (primarily for vertical/tilted 1D barcodes & 360° mode)
        val has1D = normalizedFormats.any { !it.is2D }
        val run90 = config.enhanced360Mode || (has1D && frameCounter % 2 == 1)
        if (run90) {
            val rotNeeded = cropW * cropH
            if (rotatedYBuffer.size < rotNeeded) {
                rotatedYBuffer = ByteArray(rotNeeded)
            }
            rotateSubregion90Cw(
                src = activeUpright,
                srcWidth = uprightW,
                left = cropLeft,
                top = cropTop,
                cropWidth = cropW,
                cropHeight = cropH,
                dest = rotatedYBuffer
            )
            val rot90Results = decodeYuvLuminanceMulti(
                reader = reader,
                yData = rotatedYBuffer,
                dataWidth = cropH,
                dataHeight = cropW,
                left = 0,
                top = 0,
                cropWidth = cropH,
                cropHeight = cropW,
                invert = false,
                tryMultiple = false
            )
            if (rot90Results.isNotEmpty()) {
                val mapped = rot90Results.mapNotNull { res ->
                    toDetectedBarcode(
                        result = res,
                        enabledFormats = normalizedFormats,
                        latencyMs = elapsedMs(startMs),
                        frameWidth = uprightW,
                        frameHeight = uprightH,
                        passWidth = cropW,
                        passHeight = cropH,
                        cropOffsetX = cropLeft,
                        cropOffsetY = cropTop,
                        passRotationDeg = 90,
                        isMirrored = false
                    )?.takeIf { minSizeFrac <= 0f || it.sizeFraction >= minSizeFrac }
                }
                if (mapped.isNotEmpty()) return@synchronized mapped
            }
        }

        // Pass 5: Inverted pass (light-on-dark QR/barcodes)
        val invertMod = when {
            config.enhanced360Mode -> 2
            config.sensitivity == ScanSensitivityOption.HIGH -> 3
            else -> 6
        }
        if (config.sensitivity != ScanSensitivityOption.LOW && frameCounter % invertMod == 0) {
            val invertedHits = runPass(
                buf = activeUpright,
                bufW = uprightW,
                bufH = uprightH,
                left = cropLeft,
                top = cropTop,
                w = cropW,
                h = cropH,
                passAngleDeg = 0,
                invert = true,
                mirrored = false,
                useMulti = false
            )
            if (invertedHits.isNotEmpty()) return@synchronized invertedHits
        }

        // Pass 6: Enhanced 360° Mode — 180°, 270°, and Horizontal Mirrored fallback on ROI
        if (config.enhanced360Mode) {
            val rotNeeded = cropW * cropH
            if (scratchYBuffer.size < rotNeeded) {
                scratchYBuffer = ByteArray(rotNeeded)
            }

            // 180°
            if (frameCounter % 2 == 0) {
                rotateSubregion180(activeUpright, uprightW, cropLeft, cropTop, cropW, cropH, scratchYBuffer)
                val rot180Results = decodeYuvLuminanceMulti(
                    reader = reader,
                    yData = scratchYBuffer,
                    dataWidth = cropW,
                    dataHeight = cropH,
                    left = 0,
                    top = 0,
                    cropWidth = cropW,
                    cropHeight = cropH,
                    invert = false,
                    tryMultiple = false
                )
                if (rot180Results.isNotEmpty()) {
                    val mapped = rot180Results.mapNotNull { res ->
                        toDetectedBarcode(
                            result = res,
                            enabledFormats = normalizedFormats,
                            latencyMs = elapsedMs(startMs),
                            frameWidth = uprightW,
                            frameHeight = uprightH,
                            passWidth = cropW,
                            passHeight = cropH,
                            cropOffsetX = cropLeft,
                            cropOffsetY = cropTop,
                            passRotationDeg = 180,
                            isMirrored = false
                        )?.takeIf { minSizeFrac <= 0f || it.sizeFraction >= minSizeFrac }
                    }
                    if (mapped.isNotEmpty()) return@synchronized mapped
                }
            }

            // 270°
            if (frameCounter % 2 == 1) {
                rotateSubregion270Cw(activeUpright, uprightW, cropLeft, cropTop, cropW, cropH, scratchYBuffer)
                val rot270Results = decodeYuvLuminanceMulti(
                    reader = reader,
                    yData = scratchYBuffer,
                    dataWidth = cropH,
                    dataHeight = cropW,
                    left = 0,
                    top = 0,
                    cropWidth = cropH,
                    cropHeight = cropW,
                    invert = false,
                    tryMultiple = false
                )
                if (rot270Results.isNotEmpty()) {
                    val mapped = rot270Results.mapNotNull { res ->
                        toDetectedBarcode(
                            result = res,
                            enabledFormats = normalizedFormats,
                            latencyMs = elapsedMs(startMs),
                            frameWidth = uprightW,
                            frameHeight = uprightH,
                            passWidth = cropW,
                            passHeight = cropH,
                            cropOffsetX = cropLeft,
                            cropOffsetY = cropTop,
                            passRotationDeg = 270,
                            isMirrored = false
                        )?.takeIf { minSizeFrac <= 0f || it.sizeFraction >= minSizeFrac }
                    }
                    if (mapped.isNotEmpty()) return@synchronized mapped
                }
            }

            // Mirrored code support (glass reflections / front-facing mirror stickers)
            if (frameCounter % 3 == 0) {
                mirrorSubregionHorizontal(activeUpright, uprightW, cropLeft, cropTop, cropW, cropH, scratchYBuffer)
                val mirrorResults = decodeYuvLuminanceMulti(
                    reader = reader,
                    yData = scratchYBuffer,
                    dataWidth = cropW,
                    dataHeight = cropH,
                    left = 0,
                    top = 0,
                    cropWidth = cropW,
                    cropHeight = cropH,
                    invert = false,
                    tryMultiple = false
                )
                if (mirrorResults.isNotEmpty()) {
                    val mapped = mirrorResults.mapNotNull { res ->
                        toDetectedBarcode(
                            result = res,
                            enabledFormats = normalizedFormats,
                            latencyMs = elapsedMs(startMs),
                            frameWidth = uprightW,
                            frameHeight = uprightH,
                            passWidth = cropW,
                            passHeight = cropH,
                            cropOffsetX = cropLeft,
                            cropOffsetY = cropTop,
                            passRotationDeg = 0,
                            isMirrored = true
                        )?.takeIf { minSizeFrac <= 0f || it.sizeFraction >= minSizeFrac }
                    }
                    if (mapped.isNotEmpty()) return@synchronized mapped
                }
            }
        }

        emptyList()
    }

    suspend fun scanImageUri(
        context: Context,
        uri: Uri,
        enabledFormats: Set<BarcodeFormatType>,
        rotationDegrees: Int = 0,
        cropPreset: ImageCropPreset = ImageCropPreset.FULL,
        decoderMode: DecoderModeOption = DecoderModeOption.HYBRID,
        decoderFallbackEnabled: Boolean = true,
        sensitivity: ScanSensitivityOption = ScanSensitivityOption.NORMAL,
        scanMode: ScannerScanMode = ScannerScanMode.ALL_FORMATS,
        enhanced360Mode: Boolean = true
    ): Result<ImageScanResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = loadOrientedBitmap(
                context = context,
                uri = uri,
                maxDim = 1600,
                extraRotationDegrees = rotationDegrees,
                cropPreset = cropPreset
            ) ?: return@runCatching ImageScanResult(null, emptyList())
            val codes = decodeBitmap(
                bitmap = bitmap,
                enabledFormats = enabledFormats,
                decoderMode = decoderMode,
                decoderFallbackEnabled = decoderFallbackEnabled,
                sensitivity = sensitivity,
                scanMode = scanMode,
                enhanced360Mode = enhanced360Mode
            )
            ImageScanResult(previewBitmap = bitmap, codes = codes)
        }
    }

    fun decodeBitmap(
        bitmap: Bitmap,
        enabledFormats: Set<BarcodeFormatType> = BarcodeFormatType.selectableFormats.toSet(),
        decoderMode: DecoderModeOption = DecoderModeOption.HYBRID,
        decoderFallbackEnabled: Boolean = true,
        sensitivity: ScanSensitivityOption = ScanSensitivityOption.NORMAL,
        minBarcodeSizePercent: Int = 0,
        scanMode: ScannerScanMode = ScannerScanMode.ALL_FORMATS,
        enhanced360Mode: Boolean = true
    ): List<DetectedBarcode> {
        val startMs = SystemClock.elapsedRealtime()
        val normalized = resolveEffectiveFormats(enabledFormats, scanMode)
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return emptyList()

        val minSizeFrac = minBarcodeSizePercent / 100f
        val merged = mutableListOf<DetectedBarcode>()
        val seenKeys = mutableSetOf<String>()

        fun appendAll(items: List<DetectedBarcode>) {
            for (item in items) {
                if (minSizeFrac > 0f && item.sizeFraction < minSizeFrac) continue
                val key = "${item.format.name}:${item.rawValue}"
                if (seenKeys.add(key)) merged += item
            }
        }

        if (decoderMode != DecoderModeOption.ZXING_ONLY) {
            val mlResults = runCatching {
                decodeWithMlKit(
                    inputImage = InputImage.fromBitmap(bitmap, 0),
                    enabledFormats = normalized,
                    startMs = startMs,
                    uprightWidth = width,
                    uprightHeight = height,
                    minSizeFraction = minSizeFrac,
                    region = null,
                    isFrontCamera = false
                )
            }.getOrDefault(emptyList())
            appendAll(mlResults)
        }

        val shouldRunZxing = decoderMode != DecoderModeOption.MLKIT_ONLY || (merged.isEmpty() && decoderFallbackEnabled)
        if (shouldRunZxing) {
            val zxingFormats = BarcodeFormatType.toZxingFormats(normalized)
            val hints = buildMap<DecodeHintType, Any> {
                if (sensitivity.zxingTryHarder || enhanced360Mode) put(DecodeHintType.TRY_HARDER, true)
                put(DecodeHintType.POSSIBLE_FORMATS, zxingFormats)
                put(DecodeHintType.CHARACTER_SET, "UTF-8")
            }
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            appendAll(decodeStillLuminance(source, hints, normalized, elapsedMs(startMs), width, height, 0))

            if (merged.isEmpty() && (enhanced360Mode || normalized.any { !it.is2D })) {
                val rot90 = rotateIntPixels90Cw(pixels, width, height)
                appendAll(
                    decodeStillLuminance(
                        RGBLuminanceSource(height, width, rot90),
                        hints, normalized, elapsedMs(startMs), height, width, 90
                    )
                )
            }

            if (merged.isEmpty() && enhanced360Mode) {
                val rot180 = rotateIntPixels180(pixels, width, height)
                appendAll(
                    decodeStillLuminance(
                        RGBLuminanceSource(width, height, rot180),
                        hints, normalized, elapsedMs(startMs), width, height, 180
                    )
                )
                if (merged.isEmpty()) {
                    val rot270 = rotateIntPixels270Cw(pixels, width, height)
                    appendAll(
                        decodeStillLuminance(
                            RGBLuminanceSource(height, width, rot270),
                            hints, normalized, elapsedMs(startMs), height, width, 270
                        )
                    )
                }
            }

            if (merged.isEmpty() && sensitivity != ScanSensitivityOption.LOW) {
                val invertedSource = source.invert()
                appendAll(decodeStillLuminance(invertedSource, hints, normalized, elapsedMs(startMs), width, height, 0))
            }

            if (merged.isEmpty() && enhanced360Mode) {
                val mirrored = mirrorIntPixelsHorizontal(pixels, width, height)
                appendAll(
                    decodeStillLuminance(
                        RGBLuminanceSource(width, height, mirrored),
                        hints, normalized, elapsedMs(startMs), width, height, 0, isMirrored = true
                    )
                )
            }
        }

        if (decoderMode == DecoderModeOption.ZXING_ONLY && merged.isEmpty() && decoderFallbackEnabled) {
            val mlResults = runCatching {
                decodeWithMlKit(
                    inputImage = InputImage.fromBitmap(bitmap, 0),
                    enabledFormats = normalized,
                    startMs = startMs,
                    uprightWidth = width,
                    uprightHeight = height,
                    minSizeFraction = minSizeFrac,
                    region = null,
                    isFrontCamera = false
                )
            }.getOrDefault(emptyList())
            appendAll(mlResults)
        }

        return merged
    }

    private data class NormRegion(val left: Float, val top: Float, val right: Float, val bottom: Float)

    private fun computeNormalizedRegion(config: ScannerAnalysisConfig): NormRegion {
        if (config.centerOnlyScanning) {
            return NormRegion(0.28f, 0.24f, 0.72f, 0.72f)
        }
        if (config.scanAreaMode == ScanAreaModeOption.SCAN_REGION) {
            val half = (config.scanRegionScale.coerceIn(0.40f, 0.90f) / 2f)
            val cx = (0.5f + config.scanRegionOffsetX).coerceIn(half, 1f - half)
            val cy = (0.44f + config.scanRegionOffsetY).coerceIn(half, 1f - half)
            return NormRegion(
                left = (cx - half).coerceIn(0f, 0.9f),
                top = (cy - half).coerceIn(0f, 0.9f),
                right = (cx + half).coerceIn(0.1f, 1f),
                bottom = (cy + half).coerceIn(0.1f, 1f)
            )
        }
        return NormRegion(0.14f, 0.14f, 0.86f, 0.86f)
    }

    private fun deriveDistanceHint(sizeFraction: Float): DistanceGuidanceHint = when {
        sizeFraction <= 0f -> DistanceGuidanceHint.NONE
        sizeFraction < 0.13f -> DistanceGuidanceHint.MOVE_CLOSER
        sizeFraction > 0.88f -> DistanceGuidanceHint.MOVE_FARTHER
        else -> DistanceGuidanceHint.OPTIMAL
    }

    private fun decodeWithMlKit(
        inputImage: InputImage,
        enabledFormats: Set<BarcodeFormatType>,
        startMs: Long,
        uprightWidth: Int,
        uprightHeight: Int,
        minSizeFraction: Float,
        region: NormRegion?,
        isFrontCamera: Boolean
    ): List<DetectedBarcode> {
        val scanner = getMlKitScanner(enabledFormats) ?: return emptyList()
        val latch = CountDownLatch(1)
        var rawBarcodes: List<MlKitBarcode> = emptyList()
        try {
            scanner.process(inputImage)
                .addOnSuccessListener { result ->
                    rawBarcodes = result
                    latch.countDown()
                }
                .addOnFailureListener { latch.countDown() }
                .addOnCanceledListener { latch.countDown() }
            latch.await(1300, TimeUnit.MILLISECONDS)
        } catch (_: Throwable) {
            return emptyList()
        }
        if (rawBarcodes.isEmpty()) return emptyList()

        val elapsed = elapsedMs(startMs)
        val seen = mutableSetOf<String>()
        val safeW = uprightWidth.coerceAtLeast(1).toFloat()
        val safeH = uprightHeight.coerceAtLeast(1).toFloat()
        val minDim = min(uprightWidth, uprightHeight).coerceAtLeast(1).toFloat()

        return rawBarcodes.mapNotNull { barcode ->
            val raw = barcode.rawValue ?: return@mapNotNull null
            val fmt = BarcodeFormatType.fromMlKitFormat(barcode.format)
            if (fmt != BarcodeFormatType.UNKNOWN && fmt !in enabledFormats) return@mapNotNull null

            val box = barcode.boundingBox
            val sizeFrac = if (box != null) {
                max(box.width(), box.height()) / minDim
            } else {
                0.35f
            }
            if (minSizeFraction > 0f && sizeFrac < minSizeFraction) return@mapNotNull null

            val normBox = if (box != null && safeW > 1f && safeH > 1f) {
                val rawLeft = (box.left / safeW).coerceIn(0f, 1f)
                val rawRight = (box.right / safeW).coerceIn(0f, 1f)
                val rawTop = (box.top / safeH).coerceIn(0f, 1f)
                val rawBottom = (box.bottom / safeH).coerceIn(0f, 1f)
                if (isFrontCamera) {
                    NormRect(
                        left = (1f - rawRight).coerceIn(0f, 1f),
                        top = rawTop,
                        right = (1f - rawLeft).coerceIn(0f, 1f),
                        bottom = rawBottom
                    )
                } else {
                    NormRect(rawLeft, rawTop, rawRight, rawBottom)
                }
            } else {
                null
            }

            if (region != null && normBox != null) {
                val pad = 0.08f
                if (normBox.centerX < (region.left - pad) || normBox.centerX > (region.right + pad) ||
                    normBox.centerY < (region.top - pad) || normBox.centerY > (region.bottom + pad)
                ) {
                    return@mapNotNull null
                }
            }

            val angleDeg = barcode.cornerPoints?.takeIf { it.size >= 2 }?.let { pts ->
                val dx = (pts[1].x - pts[0].x).toDouble()
                val dy = (pts[1].y - pts[0].y).toDouble()
                val deg = Math.toDegrees(atan2(dy, dx)).roundToInt()
                ((deg % 360) + 360) % 360
            } ?: 0

            val key = "${fmt.name}:$raw"
            if (!seen.add(key)) return@mapNotNull null
            val parsed = BarcodeContentParser.parse(raw, fmt)
            val confidence = when {
                sizeFrac in 0.16f..0.85f && box != null -> 0.98f
                box != null -> 0.91f
                else -> 0.85f
            }
            DetectedBarcode(
                rawValue = raw,
                format = fmt,
                contentType = parsed.payload.contentType,
                displayTitle = parsed.payload.summaryTitle(),
                latencyMs = elapsed,
                sizeFraction = sizeFrac.coerceIn(0.05f, 1.0f),
                boundingBox = normBox,
                orientationDegrees = angleDeg,
                confidenceScore = confidence,
                isMirrored = isFrontCamera
            )
        }
    }

    private fun decodeStillLuminance(
        source: LuminanceSource,
        hints: Map<DecodeHintType, Any>,
        enabledFormats: Set<BarcodeFormatType>,
        latencyMs: Long,
        frameWidth: Int,
        frameHeight: Int,
        passRotationDeg: Int,
        isMirrored: Boolean = false
    ): List<DetectedBarcode> {
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        val baseReader = MultiFormatReader().apply { setHints(hints) }
        val detected = mutableListOf<DetectedBarcode>()
        val seenKeys = mutableSetOf<String>()

        val multiReader = GenericMultipleBarcodeReader(baseReader)
        val multiResults = runCatching { multiReader.decodeMultiple(binaryBitmap, hints) }
            .getOrNull()
            .orEmpty()
        baseReader.reset()

        val uprightW = if (passRotationDeg % 180 != 0) frameHeight else frameWidth
        val uprightH = if (passRotationDeg % 180 != 0) frameWidth else frameHeight

        for (res in multiResults) {
            toDetectedBarcode(
                result = res,
                enabledFormats = enabledFormats,
                latencyMs = latencyMs,
                frameWidth = uprightW,
                frameHeight = uprightH,
                passWidth = uprightW,
                passHeight = uprightH,
                cropOffsetX = 0,
                cropOffsetY = 0,
                passRotationDeg = passRotationDeg,
                isMirrored = isMirrored
            )?.let { item ->
                val key = "${item.format.name}:${item.rawValue}"
                if (seenKeys.add(key)) detected += item
            }
        }

        if (detected.isEmpty()) {
            val single = runCatching { baseReader.decodeWithState(binaryBitmap) }.getOrNull()
            baseReader.reset()
            if (single != null) {
                toDetectedBarcode(
                    result = single,
                    enabledFormats = enabledFormats,
                    latencyMs = latencyMs,
                    frameWidth = uprightW,
                    frameHeight = uprightH,
                    passWidth = uprightW,
                    passHeight = uprightH,
                    cropOffsetX = 0,
                    cropOffsetY = 0,
                    passRotationDeg = passRotationDeg,
                    isMirrored = isMirrored
                )?.let { detected += it }
            }
        }
        return detected
    }

    private fun decodeYuvLuminanceMulti(
        reader: MultiFormatReader,
        yData: ByteArray,
        dataWidth: Int,
        dataHeight: Int,
        left: Int,
        top: Int,
        cropWidth: Int,
        cropHeight: Int,
        invert: Boolean,
        tryMultiple: Boolean
    ): List<ZxingResult> {
        val rawSource: LuminanceSource = PlanarYUVLuminanceSource(
            yData,
            dataWidth,
            dataHeight,
            left,
            top,
            cropWidth,
            cropHeight,
            false
        )
        val source = if (invert) rawSource.invert() else rawSource
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        return try {
            if (tryMultiple) {
                val multi = GenericMultipleBarcodeReader(reader)
                val hits = runCatching { multi.decodeMultiple(binaryBitmap) }.getOrNull()
                if (!hits.isNullOrEmpty()) return hits.toList()
            }
            listOf(reader.decodeWithState(binaryBitmap))
        } catch (_: Exception) {
            emptyList()
        } finally {
            reader.reset()
        }
    }

    private fun toDetectedBarcode(
        result: ZxingResult,
        enabledFormats: Set<BarcodeFormatType>,
        latencyMs: Long,
        frameWidth: Int,
        frameHeight: Int,
        passWidth: Int,
        passHeight: Int,
        cropOffsetX: Int,
        cropOffsetY: Int,
        passRotationDeg: Int,
        isMirrored: Boolean
    ): DetectedBarcode? {
        val raw = result.text ?: return null
        val fmt = BarcodeFormatType.fromZxingFormat(result.barcodeFormat)
        if (fmt != BarcodeFormatType.UNKNOWN && fmt !in enabledFormats) return null
        val pts = result.resultPoints

        val normBox: NormRect?
        val sizeFrac: Float
        var detectedAngle = ((passRotationDeg % 360) + 360) % 360

        if (pts != null && pts.size >= 2 && frameWidth > 0 && frameHeight > 0) {
            val mappedPoints = pts.map { pt ->
                // Map from pass buffer coordinates -> upright ROI coordinates -> full upright frame
                val (rx, ry) = when (((passRotationDeg % 360) + 360) % 360) {
                    90 -> Pair(pt.y, (passHeight - 1f - pt.x).coerceAtLeast(0f))
                    180 -> Pair((passWidth - 1f - pt.x).coerceAtLeast(0f), (passHeight - 1f - pt.y).coerceAtLeast(0f))
                    270 -> Pair((passWidth - 1f - pt.y).coerceAtLeast(0f), pt.x)
                    else -> Pair(if (isMirrored) (passWidth - 1f - pt.x).coerceAtLeast(0f) else pt.x, pt.y)
                }
                val fx = (cropOffsetX + rx) / frameWidth.toFloat()
                val fy = (cropOffsetY + ry) / frameHeight.toFloat()
                Pair(fx.coerceIn(0f, 1f), fy.coerceIn(0f, 1f))
            }

            val minX = mappedPoints.minOf { it.first }
            val maxX = mappedPoints.maxOf { it.first }
            val minY = mappedPoints.minOf { it.second }
            val maxY = mappedPoints.maxOf { it.second }
            val pad = 0.02f
            normBox = NormRect(
                left = (minX - pad).coerceIn(0f, 1f),
                top = (minY - pad).coerceIn(0f, 1f),
                right = (maxX + pad).coerceIn(0f, 1f),
                bottom = (maxY + pad).coerceIn(0f, 1f)
            )
            val spanPx = max((maxX - minX) * frameWidth, (maxY - minY) * frameHeight)
            sizeFrac = (spanPx / min(frameWidth, frameHeight).coerceAtLeast(1)).coerceIn(0.05f, 1.0f)

            if (mappedPoints.size >= 2) {
                val dx = ((mappedPoints[1].first - mappedPoints[0].first) * frameWidth).toDouble()
                val dy = ((mappedPoints[1].second - mappedPoints[0].second) * frameHeight).toDouble()
                if (dx != 0.0 || dy != 0.0) {
                    val deg = Math.toDegrees(atan2(dy, dx)).roundToInt()
                    detectedAngle = ((deg % 360) + 360) % 360
                }
            }
        } else {
            normBox = null
            sizeFrac = 0.35f
        }

        val parsed = BarcodeContentParser.parse(raw, fmt)
        val confidence = when {
            pts != null && pts.size >= 3 -> 0.95f
            pts != null && pts.size >= 2 -> 0.89f
            else -> 0.82f
        }
        return DetectedBarcode(
            rawValue = raw,
            format = fmt,
            contentType = parsed.payload.contentType,
            displayTitle = parsed.payload.summaryTitle(),
            latencyMs = latencyMs,
            sizeFraction = sizeFrac,
            boundingBox = normBox,
            orientationDegrees = detectedAngle,
            confidenceScore = confidence,
            isMirrored = isMirrored
        )
    }

    private fun estimateAverageLuma(yData: ByteArray, length: Int): Int {
        if (length <= 0) return 128
        var sum = 0L
        var count = 0
        var i = 0
        val step = 16
        while (i < length) {
            sum += (yData[i].toInt() and 0xFF)
            count++
            i += step
        }
        return if (count == 0) 128 else (sum / count).toInt().coerceIn(0, 255)
    }

    private fun elapsedMs(startMs: Long): Long =
        (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)

    private fun copyYPlaneToTightArray(
        buffer: java.nio.ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        width: Int,
        height: Int,
        dest: ByteArray
    ) {
        buffer.rewind()
        val remaining = buffer.remaining()
        if (pixelStride == 1 && rowStride == width && remaining >= width * height) {
            buffer.get(dest, 0, width * height)
            return
        }
        val rowScratch = ByteArray(rowStride.coerceAtLeast(width))
        for (row in 0 until height) {
            val rowOffset = row * rowStride
            if (rowOffset >= remaining) break
            buffer.position(rowOffset)
            val toRead = minOf(rowScratch.size, buffer.remaining())
            buffer.get(rowScratch, 0, toRead)
            val dstRowOffset = row * width
            if (pixelStride == 1) {
                System.arraycopy(rowScratch, 0, dest, dstRowOffset, minOf(width, toRead))
            } else {
                for (col in 0 until width) {
                    val idx = col * pixelStride
                    dest[dstRowOffset + col] = if (idx < toRead) rowScratch[idx] else 0
                }
            }
        }
    }

    private fun transformYBufferToUpright(
        src: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        rotationDeg: Int,
        mirrorHorizontal: Boolean,
        dest: ByteArray
    ) {
        val rot = ((rotationDeg % 360) + 360) % 360
        when (rot) {
            90 -> {
                val dstW = srcHeight
                for (y in 0 until srcHeight) {
                    val srcRow = y * srcWidth
                    val dstX = srcHeight - 1 - y
                    val finalX = if (mirrorHorizontal) (dstW - 1 - dstX) else dstX
                    for (x in 0 until srcWidth) {
                        dest[x * dstW + finalX] = src[srcRow + x]
                    }
                }
            }
            180 -> {
                for (y in 0 until srcHeight) {
                    val srcRow = y * srcWidth
                    val dstRow = (srcHeight - 1 - y) * srcWidth
                    for (x in 0 until srcWidth) {
                        val dstX = if (mirrorHorizontal) x else (srcWidth - 1 - x)
                        dest[dstRow + dstX] = src[srcRow + x]
                    }
                }
            }
            270 -> {
                val dstW = srcHeight
                for (y in 0 until srcHeight) {
                    val srcRow = y * srcWidth
                    val dstX = y
                    val finalX = if (mirrorHorizontal) (dstW - 1 - dstX) else dstX
                    for (x in 0 until srcWidth) {
                        val dstY = srcWidth - 1 - x
                        dest[dstY * dstW + finalX] = src[srcRow + x]
                    }
                }
            }
            else -> {
                if (!mirrorHorizontal) {
                    System.arraycopy(src, 0, dest, 0, srcWidth * srcHeight)
                } else {
                    for (y in 0 until srcHeight) {
                        val rowOff = y * srcWidth
                        for (x in 0 until srcWidth) {
                            dest[rowOff + (srcWidth - 1 - x)] = src[rowOff + x]
                        }
                    }
                }
            }
        }
    }

    private fun downsample2x(
        src: ByteArray,
        srcWidth: Int,
        srcHeight: Int,
        dest: ByteArray,
        dstWidth: Int,
        dstHeight: Int
    ) {
        for (y in 0 until dstHeight) {
            val sy = y * 2
            val row0 = sy * srcWidth
            val row1 = (sy + 1).coerceAtMost(srcHeight - 1) * srcWidth
            val dstRow = y * dstWidth
            for (x in 0 until dstWidth) {
                val sx = x * 2
                val sx1 = (sx + 1).coerceAtMost(srcWidth - 1)
                val avg = ((src[row0 + sx].toInt() and 0xFF) +
                    (src[row0 + sx1].toInt() and 0xFF) +
                    (src[row1 + sx].toInt() and 0xFF) +
                    (src[row1 + sx1].toInt() and 0xFF)) ushr 2
                dest[dstRow + x] = avg.toByte()
            }
        }
    }

    private fun rotateSubregion90Cw(
        src: ByteArray,
        srcWidth: Int,
        left: Int,
        top: Int,
        cropWidth: Int,
        cropHeight: Int,
        dest: ByteArray
    ) {
        for (y in 0 until cropHeight) {
            val srcRowOffset = (top + y) * srcWidth + left
            val dstCol = cropHeight - 1 - y
            for (x in 0 until cropWidth) {
                dest[x * cropHeight + dstCol] = src[srcRowOffset + x]
            }
        }
    }

    private fun rotateSubregion180(
        src: ByteArray,
        srcWidth: Int,
        left: Int,
        top: Int,
        cropWidth: Int,
        cropHeight: Int,
        dest: ByteArray
    ) {
        for (y in 0 until cropHeight) {
            val srcRowOffset = (top + y) * srcWidth + left
            val dstRowOffset = (cropHeight - 1 - y) * cropWidth
            for (x in 0 until cropWidth) {
                dest[dstRowOffset + (cropWidth - 1 - x)] = src[srcRowOffset + x]
            }
        }
    }

    private fun rotateSubregion270Cw(
        src: ByteArray,
        srcWidth: Int,
        left: Int,
        top: Int,
        cropWidth: Int,
        cropHeight: Int,
        dest: ByteArray
    ) {
        for (y in 0 until cropHeight) {
            val srcRowOffset = (top + y) * srcWidth + left
            for (x in 0 until cropWidth) {
                val dstY = cropWidth - 1 - x
                dest[dstY * cropHeight + y] = src[srcRowOffset + x]
            }
        }
    }

    private fun mirrorSubregionHorizontal(
        src: ByteArray,
        srcWidth: Int,
        left: Int,
        top: Int,
        cropWidth: Int,
        cropHeight: Int,
        dest: ByteArray
    ) {
        for (y in 0 until cropHeight) {
            val srcRowOffset = (top + y) * srcWidth + left
            val dstRowOffset = y * cropWidth
            for (x in 0 until cropWidth) {
                dest[dstRowOffset + (cropWidth - 1 - x)] = src[srcRowOffset + x]
            }
        }
    }

    private fun rotateIntPixels90Cw(pixels: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val srcRow = y * width
            val dstCol = height - 1 - y
            for (x in 0 until width) {
                out[x * height + dstCol] = pixels[srcRow + x]
            }
        }
        return out
    }

    private fun rotateIntPixels180(pixels: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val srcRow = y * width
            val dstRow = (height - 1 - y) * width
            for (x in 0 until width) {
                out[dstRow + (width - 1 - x)] = pixels[srcRow + x]
            }
        }
        return out
    }

    private fun rotateIntPixels270Cw(pixels: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val srcRow = y * width
            for (x in 0 until width) {
                val dstY = width - 1 - x
                out[dstY * height + y] = pixels[srcRow + x]
            }
        }
        return out
    }

    private fun mirrorIntPixelsHorizontal(pixels: IntArray, width: Int, height: Int): IntArray {
        val out = IntArray(width * height)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                out[row + (width - 1 - x)] = pixels[row + x]
            }
        }
        return out
    }

    private fun loadOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDim: Int,
        extraRotationDegrees: Int,
        cropPreset: ImageCropPreset
    ): Bitmap? {
        val exifOrientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                android.media.ExifInterface(stream).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: android.media.ExifInterface.ORIENTATION_NORMAL

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val origMax = maxOf(bounds.outWidth, bounds.outHeight)
        if (origMax <= 0) return null
        var sample = 1
        while (origMax / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val matrix = Matrix()
        when (exifOrientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }
        val normalizedExtra = ((extraRotationDegrees % 360) + 360) % 360
        if (normalizedExtra != 0) {
            matrix.postRotate(normalizedExtra.toFloat())
        }

        val oriented = if (!matrix.isIdentity) {
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) decoded.recycle()
            rotated
        } else {
            decoded
        }

        val w = oriented.width
        val h = oriented.height
        val cropped = when (cropPreset) {
            ImageCropPreset.FULL -> oriented
            ImageCropPreset.CENTER -> {
                val cw = (w * 0.70f).toInt().coerceIn(32, w)
                val ch = (h * 0.70f).toInt().coerceIn(32, h)
                Bitmap.createBitmap(oriented, (w - cw) / 2, (h - ch) / 2, cw, ch)
            }
            ImageCropPreset.TOP -> {
                val ch = (h * 0.55f).toInt().coerceIn(32, h)
                Bitmap.createBitmap(oriented, 0, 0, w, ch)
            }
            ImageCropPreset.BOTTOM -> {
                val ch = (h * 0.55f).toInt().coerceIn(32, h)
                Bitmap.createBitmap(oriented, 0, (h - ch).coerceAtLeast(0), w, ch)
            }
        }
        if (cropped !== oriented) {
            oriented.recycle()
        }
        return cropped
    }

    fun close() {
        synchronized(lock) {
            runCatching { mlKitScanner?.close() }
            mlKitScanner = null
            mlKitFormats = null
            liveReader = null
            cachedFormats = null
            cachedSensitivity = null
            yBuffer = ByteArray(0)
            uprightYBuffer = ByteArray(0)
            rotatedYBuffer = ByteArray(0)
            scratchYBuffer = ByteArray(0)
            downsampledYBuffer = ByteArray(0)
        }
    }
}
