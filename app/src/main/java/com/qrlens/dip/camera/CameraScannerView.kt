package com.qrlens.dip.camera

import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.os.Build
import android.os.SystemClock
import android.util.Size
import android.view.OrientationEventListener
import android.view.Surface
import android.view.ViewGroup
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.ZoomState
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.scanner.BarcodeScannerEngine
import com.qrlens.dip.scanner.DetectedBarcode
import com.qrlens.dip.scanner.FrameAnalysisResult
import com.qrlens.dip.scanner.ScannerAnalysisConfig
import com.qrlens.dip.settings.CameraResolutionOption
import com.qrlens.dip.settings.ScannerPreviewRatioOption
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

data class CameraDiagnosticsSnapshot(
    val cameraSide: String = "Back",
    val resolutionLabel: String = "1280×720",
    val targetFps: Int = 10,
    val measuredFps: Int = 0,
    val lastLatencyMs: Long = 0L,
    val averageLuma: Int = 128,
    val aeLocked: Boolean = false,
    val focusLocked: Boolean = false,
    val stabilizationEnabled: Boolean = true,
    val supportsOis: Boolean = false,
    val zoomRangeText: String = "1.0x – 5.0x",
    val opticalZoomMax: Float = 1.0f,
    val engineUsed: String = "Hybrid",
    val sensorOrientationDeg: Int = 90,
    val deviceOrientationDeg: Int = 0,
    val imageRotationDeg: Int = 0,
    val cameraStateLabel: String = "Opening"
)

/**
 * CameraX Preview + Hybrid ML Kit / ZXing ImageAnalysis view:
 * - Uses TextureView (ImplementationMode.COMPATIBLE) for flicker-free pager/edge-to-edge clipping.
 * - Live Camera2Interop inspection for sensor orientation, focal lengths (optical threshold),
 *   OIS/Video stabilization, AE lock, continuous AF, and exact ZoomState bounds.
 * - Dynamic OrientationEventListener updates ImageAnalysis targetRotation cleanly without
 *   interrupting the UI preview.
 * - CameraState error observer with automatic bounded recovery retries.
 */
@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
fun CameraScannerView(
    scannerEngine: BarcodeScannerEngine,
    enabledFormats: Set<BarcodeFormatType>,
    isCameraActive: Boolean,
    isScanningActive: Boolean,
    useFrontCamera: Boolean,
    torchEnabled: Boolean,
    zoomRatio: Float,
    exposureIndex: Int,
    analysisConfig: ScannerAnalysisConfig = ScannerAnalysisConfig(enabledFormats = enabledFormats),
    cameraResolution: CameraResolutionOption = CameraResolutionOption.BALANCED_720P,
    frameProcessingFps: Int = 10,
    previewRatio: ScannerPreviewRatioOption = ScannerPreviewRatioOption.FULL_FIT,
    focusLockEnabled: Boolean = false,
    exposureLockEnabled: Boolean = false,
    stabilizationEnabled: Boolean = true,
    autoFocusColor: Color = MaterialTheme.colorScheme.primary,
    onZoomRatioChanged: (Float) -> Unit,
    onDoubleTapZoomToggle: () -> Unit,
    onSwipeUpControls: () -> Unit,
    onSwipeDownControls: () -> Unit,
    onLongPressOptions: () -> Unit,
    onZoomRangeAvailable: (minZoom: Float, maxZoom: Float) -> Unit,
    onOpticalZoomInfo: (opticalMax: Float) -> Unit = {},
    onExposureRangeAvailable: (minExposure: Int, maxExposure: Int) -> Unit,
    onCameraCapabilityUpdate: (hasFlash: Boolean, hasFrontCamera: Boolean) -> Unit,
    onBarcodesDetected: (List<DetectedBarcode>) -> Unit = {},
    onFrameAnalyzed: (FrameAnalysisResult, CameraDiagnosticsSnapshot) -> Unit = { _, _ -> },
    onUserInteraction: () -> Unit = {},
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val coroutineScope = rememberCoroutineScope()

    val currentConfig by rememberUpdatedState(analysisConfig.copy(enabledFormats = enabledFormats))
    val currentActive by rememberUpdatedState(isScanningActive && isCameraActive)
    val currentOnDetected by rememberUpdatedState(onBarcodesDetected)
    val currentOnFrameAnalyzed by rememberUpdatedState(onFrameAnalyzed)
    val currentZoom by rememberUpdatedState(zoomRatio)
    val currentExposure by rememberUpdatedState(exposureIndex)
    val currentTargetFps by rememberUpdatedState(frameProcessingFps.coerceIn(5, 20))
    val currentFocusLock by rememberUpdatedState(focusLockEnabled)
    val currentExposureLock by rememberUpdatedState(exposureLockEnabled)
    val currentStabilization by rememberUpdatedState(stabilizationEnabled)
    val currentUseFront by rememberUpdatedState(useFrontCamera)

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var boundAnalysis by remember { mutableStateOf<ImageAnalysis?>(null) }
    var minZoomLimit by remember { mutableStateOf(1.0f) }
    var maxZoomLimit by remember { mutableStateOf(5.0f) }
    var opticalZoomMax by remember { mutableStateOf(1.0f) }
    var sensorOrientationRef by remember { mutableIntStateOf(90) }
    var deviceOrientationRef by remember { mutableIntStateOf(0) }
    var supportsOisRef by remember { mutableStateOf(false) }
    var cameraStateLabelRef by remember { mutableStateOf("Opening") }
    var rebindAttemptTrigger by remember { mutableIntStateOf(0) }
    var recoveryRetries by remember { mutableIntStateOf(0) }
    var focusRingPoint by remember { mutableStateOf<Offset?>(null) }

    val isProcessingFrame = remember { AtomicBoolean(false) }
    val lastAnalyzedAtMs = remember { AtomicLong(0L) }
    val fpsWindowStartMs = remember { AtomicLong(SystemClock.elapsedRealtime()) }
    val fpsWindowFrames = remember { AtomicInteger(0) }
    val measuredFpsRef = remember { AtomicInteger(0) }

    LaunchedEffect(focusRingPoint) {
        if (focusRingPoint != null) {
            delay(if (focusLockEnabled) 1500 else 900)
            focusRingPoint = null
        }
    }

    // Track natural device orientation to align ImageAnalysis targetRotation & telemetry
    DisposableEffect(context, boundAnalysis) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val snapped = when {
                    orientation >= 315 || orientation < 45 -> 0
                    orientation in 45 until 135 -> 90
                    orientation in 135 until 225 -> 180
                    else -> 270
                }
                if (snapped != deviceOrientationRef) {
                    deviceOrientationRef = snapped
                    val surfaceRotation = when (snapped) {
                        90 -> Surface.ROTATION_270
                        180 -> Surface.ROTATION_180
                        270 -> Surface.ROTATION_90
                        else -> Surface.ROTATION_0
                    }
                    runCatching { boundAnalysis?.targetRotation = surfaceRotation }
                }
            }
        }
        if (listener.canDetectOrientation()) {
            listener.enable()
        }
        onDispose { listener.disable() }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            boundCamera = null
            boundAnalysis = null
            analysisExecutor.shutdown()
        }
    }

    // Observe real ZoomState and CameraState streams while bound
    DisposableEffect(boundCamera, lifecycleOwner) {
        val cam = boundCamera
        if (cam == null) {
            onDispose {}
        } else {
            val zoomObserver = Observer<ZoomState> { zs ->
                if (zs != null) {
                    val minZ = zs.minZoomRatio.coerceAtLeast(0.5f)
                    val maxZ = zs.maxZoomRatio.coerceAtLeast(minZ + 0.1f)
                    if (abs(minZ - minZoomLimit) > 0.01f || abs(maxZ - maxZoomLimit) > 0.01f) {
                        minZoomLimit = minZ
                        maxZoomLimit = maxZ
                        onZoomRangeAvailable(minZ, maxZ)
                    }
                }
            }
            val stateObserver = Observer<CameraState> { state ->
                if (state == null) return@Observer
                cameraStateLabelRef = when (state.type) {
                    CameraState.Type.PENDING_OPEN -> "Waiting for Camera"
                    CameraState.Type.OPENING -> "Opening"
                    CameraState.Type.OPEN -> {
                        recoveryRetries = 0
                        "Active"
                    }
                    CameraState.Type.CLOSING -> "Closing"
                    CameraState.Type.CLOSED -> "Closed"
                }
                val err = state.error
                if (err != null) {
                    if (err.type == CameraState.ErrorType.RECOVERABLE && recoveryRetries < 3 && isCameraActive) {
                        recoveryRetries++
                        coroutineScope.launch {
                            delay(450L * recoveryRetries)
                            rebindAttemptTrigger++
                        }
                    } else if (err.type == CameraState.ErrorType.CRITICAL) {
                        onCameraError("Camera hardware error (code ${err.code}). Tap Retry or scan from image.")
                    }
                }
            }
            cam.cameraInfo.zoomState.observe(lifecycleOwner, zoomObserver)
            cam.cameraInfo.cameraState.observe(lifecycleOwner, stateObserver)
            onDispose {
                cam.cameraInfo.zoomState.removeObserver(zoomObserver)
                cam.cameraInfo.cameraState.removeObserver(stateObserver)
            }
        }
    }

    LaunchedEffect(
        useFrontCamera,
        lifecycleOwner,
        isCameraActive,
        cameraResolution,
        previewRatio,
        exposureLockEnabled,
        stabilizationEnabled,
        focusLockEnabled,
        rebindAttemptTrigger
    ) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            runCatching {
                val cameraProvider = providerFuture.get()
                if (!isCameraActive) {
                    cameraProvider.unbindAll()
                    boundCamera = null
                    boundAnalysis = null
                    cameraStateLabelRef = "Paused"
                    return@addListener
                }

                val hasFront = runCatching {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                }.getOrDefault(false)
                val hasBack = runCatching {
                    cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                }.getOrDefault(false)

                val selector = when {
                    useFrontCamera && hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    hasBack -> CameraSelector.DEFAULT_BACK_CAMERA
                    hasFront -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> {
                        onCameraError("No camera hardware detected on this device.")
                        return@addListener
                    }
                }

                val aspectStrategy = when (previewRatio) {
                    ScannerPreviewRatioOption.RATIO_4_3 -> AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY
                    else -> AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY
                }

                val resolutionSelector = ResolutionSelector.Builder()
                    .setAspectRatioStrategy(aspectStrategy)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(cameraResolution.targetWidth, cameraResolution.targetHeight),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()

                val previewBuilder = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                val previewInterop = Camera2Interop.Extender(previewBuilder)
                previewInterop.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, exposureLockEnabled)
                previewInterop.setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    if (stabilizationEnabled) {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                    } else {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                    }
                )
                if (!focusLockEnabled) {
                    previewInterop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    )
                }
                val preview = previewBuilder.build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }

                val analysisBuilder = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                val analysisInterop = Camera2Interop.Extender(analysisBuilder)
                analysisInterop.setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, exposureLockEnabled)
                analysisInterop.setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    if (stabilizationEnabled) {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                    } else {
                        CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF
                    }
                )
                if (!focusLockEnabled) {
                    analysisInterop.setCaptureRequestOption(
                        CaptureRequest.CONTROL_AF_MODE,
                        CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                    )
                }

                val imageAnalysis = analysisBuilder.build().also { analysis ->
                    analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                        val now = SystemClock.elapsedRealtime()
                        val minIntervalMs = (1000L / currentTargetFps).coerceIn(40L, 250L)
                        val prev = lastAnalyzedAtMs.get()
                        if (!currentActive ||
                            (now - prev) < minIntervalMs ||
                            !isProcessingFrame.compareAndSet(false, true)
                        ) {
                            imageProxy.close()
                            return@setAnalyzer
                        }
                        lastAnalyzedAtMs.set(now)
                        val frames = fpsWindowFrames.incrementAndGet()
                        val elapsedWin = now - fpsWindowStartMs.get()
                        if (elapsedWin >= 1000L) {
                            measuredFpsRef.set(((frames * 1000f) / elapsedWin.coerceAtLeast(1L)).toInt())
                            fpsWindowFrames.set(0)
                            fpsWindowStartMs.set(now)
                        }

                        try {
                            val effectiveConfig = currentConfig.copy(
                                sensorOrientationDegrees = sensorOrientationRef,
                                deviceOrientationDegrees = deviceOrientationRef,
                                isFrontCamera = currentUseFront
                            )
                            val result = scannerEngine.analyzeFrame(imageProxy, effectiveConfig)
                            val latency = result.codes.firstOrNull()?.latencyMs ?: 0L
                            val snapshot = CameraDiagnosticsSnapshot(
                                cameraSide = if (currentUseFront) "Front" else "Back",
                                resolutionLabel = "${imageProxy.width}×${imageProxy.height}",
                                targetFps = currentTargetFps,
                                measuredFps = measuredFpsRef.get().coerceAtLeast(1),
                                lastLatencyMs = latency,
                                averageLuma = result.averageLuma,
                                aeLocked = currentExposureLock,
                                focusLocked = currentFocusLock,
                                stabilizationEnabled = currentStabilization,
                                supportsOis = supportsOisRef,
                                zoomRangeText = String.format(
                                    Locale.US,
                                    "%.1fx – %.1fx",
                                    minZoomLimit,
                                    maxZoomLimit
                                ),
                                opticalZoomMax = opticalZoomMax,
                                engineUsed = result.engineUsed,
                                sensorOrientationDeg = sensorOrientationRef,
                                deviceOrientationDeg = deviceOrientationRef,
                                imageRotationDeg = result.imageRotationDeg,
                                cameraStateLabel = cameraStateLabelRef
                            )
                            if (currentActive) {
                                mainExecutor.execute {
                                    if (currentActive) {
                                        currentOnFrameAnalyzed(result, snapshot)
                                        if (result.codes.isNotEmpty()) {
                                            currentOnDetected(result.codes)
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {
                        } finally {
                            imageProxy.close()
                            isProcessingFrame.set(false)
                        }
                    }
                }

                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis
                )
                boundCamera = camera
                boundAnalysis = imageAnalysis

                val zoomState = camera.cameraInfo.zoomState.value
                var minZ = zoomState?.minZoomRatio ?: 1.0f
                var maxZ = zoomState?.maxZoomRatio ?: 5.0f

                // Read hardware Camera2 characteristics safely
                var computedOpticalMax = 1.0f
                runCatching {
                    val cam2Info = Camera2CameraInfo.from(camera.cameraInfo)
                    val sensorOri = cam2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_ORIENTATION)
                    if (sensorOri != null) sensorOrientationRef = sensorOri

                    val oisModes = cam2Info.getCameraCharacteristic(
                        CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION
                    )
                    supportsOisRef = oisModes?.any {
                        it == CameraCharacteristics.LENS_OPTICAL_STABILIZATION_MODE_ON
                    } == true

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        val range = cam2Info.getCameraCharacteristic(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
                        if (range != null) {
                            minZ = minOf(minZ, range.lower)
                            maxZ = maxOf(maxZ, range.upper)
                        }
                    }

                    val focalLengths = cam2Info.getCameraCharacteristic(
                        CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS
                    )
                    if (focalLengths != null && focalLengths.size > 1) {
                        val minF = focalLengths.minOrNull() ?: 1f
                        val maxF = focalLengths.maxOrNull() ?: minF
                        if (minF > 0f && maxF / minF > 1.08f) {
                            computedOpticalMax = (maxF / minF).coerceIn(1.0f, maxZ)
                        }
                    }
                }

                minZoomLimit = minZ.coerceAtLeast(0.5f)
                maxZoomLimit = maxZ.coerceAtLeast(minZoomLimit + 0.1f)
                opticalZoomMax = computedOpticalMax.coerceIn(minZoomLimit, maxZoomLimit)
                onZoomRangeAvailable(minZoomLimit, maxZoomLimit)
                onOpticalZoomInfo(opticalZoomMax)

                val expState = camera.cameraInfo.exposureState
                if (expState.isExposureCompensationSupported) {
                    val range = expState.exposureCompensationRange
                    onExposureRangeAvailable(range.lower, range.upper)
                    camera.cameraControl.setExposureCompensationIndex(
                        currentExposure.coerceIn(range.lower, range.upper)
                    )
                } else {
                    onExposureRangeAvailable(0, 0)
                }

                onCameraCapabilityUpdate(camera.cameraInfo.hasFlashUnit(), hasFront && hasBack)

                camera.cameraControl.enableTorch(torchEnabled && camera.cameraInfo.hasFlashUnit())
                camera.cameraControl.setZoomRatio(currentZoom.coerceIn(minZoomLimit, maxZoomLimit))
            }.onFailure { err ->
                onCameraError(err.localizedMessage ?: "Failed to start camera preview.")
            }
        }, mainExecutor)
    }

    LaunchedEffect(torchEnabled, boundCamera, isCameraActive) {
        val cam = boundCamera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            cam.cameraControl.enableTorch(torchEnabled && isCameraActive)
        }
    }

    LaunchedEffect(zoomRatio, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        cam.cameraControl.setZoomRatio(zoomRatio.coerceIn(minZoomLimit, maxZoomLimit))
    }

    LaunchedEffect(exposureIndex, boundCamera) {
        val cam = boundCamera ?: return@LaunchedEffect
        val expState = cam.cameraInfo.exposureState
        if (expState.isExposureCompensationSupported) {
            val range = expState.exposureCompensationRange
            cam.cameraControl.setExposureCompensationIndex(exposureIndex.coerceIn(range.lower, range.upper))
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(boundCamera, focusLockEnabled) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        onUserInteraction()
                        val cam = boundCamera ?: return@detectTapGestures
                        focusRingPoint = tapOffset
                        val point = previewView.meteringPointFactory.createPoint(tapOffset.x, tapOffset.y)
                        val builder = FocusMeteringAction.Builder(
                            point,
                            FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                        )
                        if (focusLockEnabled) {
                            builder.disableAutoCancel()
                        } else {
                            builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
                        }
                        cam.cameraControl.startFocusAndMetering(builder.build())
                    },
                    onDoubleTap = {
                        onUserInteraction()
                        onDoubleTapZoomToggle()
                    },
                    onLongPress = {
                        onUserInteraction()
                        onLongPressOptions()
                    }
                )
            }
            .pointerInput(minZoomLimit, maxZoomLimit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onUserInteraction()
                    var totalDy = 0f
                    var totalDx = 0f
                    var verticalHandled = false
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange != 1f) {
                                val next = (currentZoom * zoomChange).coerceIn(minZoomLimit, maxZoomLimit)
                                onZoomRatioChanged(next)
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pressedCount == 1 && !verticalHandled) {
                            val change = event.changes.first()
                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y
                            if (abs(totalDy) > touchSlop * 2.5f && abs(totalDy) > abs(totalDx) * 1.4f) {
                                verticalHandled = true
                                if (totalDy < 0f) onSwipeUpControls() else onSwipeDownControls()
                                change.consume()
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val isLandscape = maxWidth > maxHeight
        val containerModifier = when (previewRatio) {
            ScannerPreviewRatioOption.FULL_FIT -> Modifier.fillMaxSize()
            ScannerPreviewRatioOption.RATIO_16_9 ->
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLandscape) 16f / 9f else 9f / 16f, matchHeightConstraintsFirst = false)
            ScannerPreviewRatioOption.RATIO_4_3 ->
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLandscape) 4f / 3f else 3f / 4f, matchHeightConstraintsFirst = false)
        }

        Box(modifier = containerModifier) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )
        }

        focusRingPoint?.let { center ->
            Canvas(modifier = Modifier.fillMaxSize()) {
                val ringSize = 62.dp.toPx()
                drawRoundRect(
                    color = autoFocusColor,
                    topLeft = Offset(center.x - ringSize / 2f, center.y - ringSize / 2f),
                    size = ComposeSize(ringSize, ringSize),
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 2.5.dp.toPx())
                )
            }
        }
    }
}
