package com.qrlens.dip.scanner

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.R
import com.qrlens.dip.camera.CameraScannerView
import com.qrlens.dip.camera.ProtractorZoomDial
import com.qrlens.dip.settings.ScanAreaModeOption
import com.qrlens.dip.settings.ScanLineStyleOption
import com.qrlens.dip.settings.ScannerControlPlacementOption
import com.qrlens.dip.settings.ScannerFrameStyleOption
import com.qrlens.dip.settings.ScannerScanMode
import com.qrlens.dip.settings.ScannerScreenTimeoutOption
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.CharcoalBlack
import com.qrlens.dip.ui.theme.GraphiteDark
import com.qrlens.dip.ui.theme.PureWhite
import com.qrlens.dip.ui.theme.SoftGray
import com.qrlens.dip.ui.theme.SurfaceGrayDark
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Full-screen dark Scanner Engine 2.0 screen:
 * - Translucent dark reticle & yellow target bounding-box overlay over CameraX preview
 * - Scan Mode selector strip (All, QR Only, 1D Barcodes, Smart Auto) + Continuous & Focus Lock chips
 * - Low-light smart flashlight suggestion pill & automatic 5-step detection confirmation
 * - Interactive floating Protractor Zoom Dial with precision mode & optical/digital indicator
 * - Batch Scan HUD, Private Mode indicator, Distance Guidance, Camera Diagnostics & Tutorial
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    viewModel: ScannerViewModel,
    isCameraActive: Boolean,
    bottomDockInset: Dp,
    reducedMotion: Boolean,
    onOpenScanImage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHelp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permanentlyDenied by remember { mutableStateOf(false) }
    var showQuickOptionsSheet by remember { mutableStateOf(false) }
    var showBatchSheet by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showTutorialDialog by remember { mutableStateOf(false) }

    var lastInteractionMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var timedOutDimmed by remember { mutableStateOf(false) }

    LaunchedEffect(isCameraActive, prefs.scannerScreenTimeout, lastInteractionMs) {
        val timeout = prefs.scannerScreenTimeout
        if (!isCameraActive) {
            view.keepScreenOn = false
            timedOutDimmed = false
            return@LaunchedEffect
        }
        when (timeout) {
            ScannerScreenTimeoutOption.KEEP_ON -> {
                view.keepScreenOn = true
                timedOutDimmed = false
            }
            ScannerScreenTimeoutOption.SYSTEM_DEFAULT -> {
                view.keepScreenOn = false
                timedOutDimmed = false
            }
            else -> {
                view.keepScreenOn = true
                timedOutDimmed = false
                delay(timeout.timeoutMs)
                view.keepScreenOn = false
                timedOutDimmed = true
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            view.keepScreenOn = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            val activity = context as? android.app.Activity
            val showRationale = activity?.let {
                ActivityCompat.shouldShowRequestPermissionRationale(it, Manifest.permission.CAMERA)
            } ?: false
            permanentlyDenied = !showRationale
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = granted
                if (granted) permanentlyDenied = false
                viewModel.onReturnToScanner()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val accentColor = MaterialTheme.colorScheme.primary
    val onAccentColor = MaterialTheme.colorScheme.onPrimary
    val reticleColor = prefs.scannerFrameColor.argb?.let { Color(it) } ?: accentColor

    if (showDiagnosticsDialog) {
        CameraDiagnosticsDialog(
            diagnostics = uiState.diagnostics,
            autoFlashActive = uiState.autoFlashActive,
            onDismiss = { showDiagnosticsDialog = false }
        )
    }

    if (showTutorialDialog) {
        ScannerTutorialDialog(
            accentColor = accentColor,
            onDismiss = { showTutorialDialog = false }
        )
    }

    if (showBatchSheet) {
        BatchScanSheet(
            items = uiState.batchItems,
            sessionName = uiState.activeBatchSessionName,
            sessionNotes = uiState.activeBatchSessionNotes,
            deduplicate = prefs.batchDeduplicate,
            privateMode = prefs.privateScanningMode,
            onDismiss = { showBatchSheet = false },
            onSessionDetailsChange = viewModel::updateBatchSessionDetails,
            onToggleDeduplicate = viewModel::setBatchDeduplicate,
            onToggleItemSelected = viewModel::toggleBatchItemSelected,
            onUpdateItemNote = viewModel::updateBatchItemNote,
            onRemoveItem = viewModel::removeBatchItem,
            onClearAll = viewModel::clearBatchItems,
            onSaveToHistory = {
                viewModel.saveBatchToHistory()
                showBatchSheet = false
            }
        )
    }

    if (showQuickOptionsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickOptionsSheet = false },
            containerColor = GraphiteDark,
            contentColor = PureWhite,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Scanner Engine 2.0 Options", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${prefs.enabledFormats.size} formats • ${prefs.scanMode.label} • ${prefs.decoderMode.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftGray
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showQuickOptionsSheet = false
                            viewModel.toggleScanningPauseResume()
                        },
                        border = BorderStroke(1.dp, SurfaceGrayDark),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (uiState.isScanningActive) "Pause Scanner" else "Resume Scanner", color = PureWhite)
                    }
                    OutlinedButton(
                        onClick = {
                            showQuickOptionsSheet = false
                            viewModel.toggleBatchMode()
                        },
                        border = BorderStroke(1.dp, SurfaceGrayDark),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (uiState.batchModeEnabled) "Exit Batch" else "Batch Mode", color = accentColor)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showQuickOptionsSheet = false
                            viewModel.toggleEnhanced360Mode()
                        },
                        border = BorderStroke(1.dp, if (prefs.enhanced360Mode) accentColor else SurfaceGrayDark),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (prefs.enhanced360Mode) "360° Boost: On" else "360° Boost: Off",
                            color = if (prefs.enhanced360Mode) accentColor else PureWhite
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            showQuickOptionsSheet = false
                            showDiagnosticsDialog = true
                        },
                        border = BorderStroke(1.dp, SurfaceGrayDark),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Diagnostics", color = PureWhite)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            showQuickOptionsSheet = false
                            showTutorialDialog = true
                        },
                        border = BorderStroke(1.dp, SurfaceGrayDark),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Gesture Guide", color = PureWhite)
                    }
                    Button(
                        onClick = {
                            showQuickOptionsSheet = false
                            onOpenHelp()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Full Help")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    val analysisConfig = remember(
        prefs.enabledFormats,
        prefs.scanSensitivity,
        prefs.minBarcodeSizePercent,
        prefs.scanAreaMode,
        prefs.scanRegionScale,
        prefs.scanRegionOffsetX,
        prefs.scanRegionOffsetY,
        prefs.centerOnlyScanning,
        prefs.decoderMode,
        prefs.decoderFallbackEnabled,
        prefs.autoZoomThresholdPercent,
        prefs.maxAutoZoom,
        prefs.scanMode,
        prefs.enhanced360Mode
    ) {
        ScannerAnalysisConfig(
            enabledFormats = prefs.enabledFormats,
            sensitivity = prefs.scanSensitivity,
            minBarcodeSizePercent = prefs.minBarcodeSizePercent,
            scanAreaMode = prefs.scanAreaMode,
            scanRegionScale = prefs.scanRegionScale,
            scanRegionOffsetX = prefs.scanRegionOffsetX,
            scanRegionOffsetY = prefs.scanRegionOffsetY,
            centerOnlyScanning = prefs.centerOnlyScanning,
            decoderMode = prefs.decoderMode,
            decoderFallbackEnabled = prefs.decoderFallbackEnabled,
            autoZoomThresholdPercent = prefs.autoZoomThresholdPercent,
            maxAutoZoom = prefs.maxAutoZoom,
            scanMode = prefs.scanMode,
            enhanced360Mode = prefs.enhanced360Mode
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBlack)
    ) {
        if (!hasCameraPermission) {
            CameraPermissionPrompt(
                permanentlyDenied = permanentlyDenied,
                bottomDockInset = bottomDockInset,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                onOpenSettings = { openAppSettings(context) },
                onOpenScanImage = onOpenScanImage,
                onOpenHelp = onOpenHelp
            )
        } else if (uiState.cameraError != null) {
            CameraErrorFallback(
                errorMessage = uiState.cameraError.orEmpty(),
                bottomDockInset = bottomDockInset,
                accentColor = accentColor,
                onAccentColor = onAccentColor,
                onRetry = { viewModel.resumeScanning() },
                onOpenScanImage = onOpenScanImage
            )
        } else {
            CameraScannerView(
                scannerEngine = viewModel.scannerEngineRef,
                enabledFormats = prefs.enabledFormats,
                isCameraActive = isCameraActive,
                isScanningActive = uiState.isScanningActive,
                useFrontCamera = uiState.useFrontCamera,
                torchEnabled = uiState.torchEnabled,
                zoomRatio = uiState.zoomRatio,
                exposureIndex = uiState.exposureIndex,
                analysisConfig = analysisConfig,
                cameraResolution = prefs.cameraResolution,
                frameProcessingFps = prefs.frameProcessingFps,
                previewRatio = prefs.scannerPreviewRatio,
                focusLockEnabled = prefs.focusLockEnabled,
                exposureLockEnabled = prefs.exposureLockEnabled,
                stabilizationEnabled = prefs.cameraStabilizationEnabled,
                autoFocusColor = reticleColor,
                onZoomRatioChanged = viewModel::setZoomRatio,
                onDoubleTapZoomToggle = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.toggleDoubleTapZoom()
                },
                onSwipeUpControls = { viewModel.setControlsTrayVisible(true) },
                onSwipeDownControls = { viewModel.setControlsTrayVisible(false) },
                onLongPressOptions = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    showQuickOptionsSheet = true
                },
                onZoomRangeAvailable = viewModel::updateZoomRange,
                onOpticalZoomInfo = viewModel::updateOpticalZoomMax,
                onExposureRangeAvailable = viewModel::updateExposureRange,
                onCameraCapabilityUpdate = viewModel::updateCapabilities,
                onFrameAnalyzed = viewModel::onLiveFrameAnalyzed,
                onUserInteraction = {
                    lastInteractionMs = SystemClock.elapsedRealtime()
                    timedOutDimmed = false
                },
                onCameraError = viewModel::setCameraError,
                modifier = Modifier.fillMaxSize()
            )

            ScannerReticleOverlay(
                isScanningActive = uiState.isScanningActive,
                isTargetLocked = uiState.lockingHighlight != null,
                reducedMotion = reducedMotion || !prefs.scannerAnimationEnabled,
                frameStyle = prefs.scannerFrameStyle,
                frameColor = reticleColor,
                frameOpacity = prefs.scannerFrameOpacity,
                lineStyle = prefs.scanLineStyle,
                lineDurationMs = prefs.scanLineSpeed.durationMs,
                dimmingAlpha = if (timedOutDimmed) 0.82f else prefs.scannerDimmingAlpha,
                centerOnlyScanning = prefs.centerOnlyScanning,
                scanAreaMode = prefs.scanAreaMode,
                regionScale = prefs.scanRegionScale,
                regionOffsetX = prefs.scanRegionOffsetX,
                regionOffsetY = prefs.scanRegionOffsetY,
                detectedBarcodes = uiState.detectedHighlights,
                lockedBarcode = uiState.lockingHighlight,
                onRegionGeometryChange = viewModel::updateScanRegion,
                modifier = Modifier.fillMaxSize()
            )

            // Outside tap collapses expanded Protractor Zoom Dial cleanly
            if (uiState.zoomDialExpanded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                viewModel.setZoomDialExpanded(false)
                            }
                        }
                )
            }
        }

        // Top floating utility bar & Scan Mode switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (prefs.scannerControlPlacement == ScannerControlPlacementOption.SPLIT) {
                        TopFloatingIcon(
                            icon = QRLensIcons.PhotoLibrary,
                            contentDescription = stringResource(R.string.scanner_scan_image),
                            active = false,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onClick = onOpenScanImage,
                            testTag = "scanner_image_button"
                        )
                        if (hasCameraPermission && uiState.hasFlash) {
                            TopFloatingIcon(
                                icon = if (uiState.torchEnabled) QRLensIcons.FlashlightOn else QRLensIcons.FlashlightOff,
                                contentDescription = stringResource(R.string.scanner_torch),
                                active = uiState.torchEnabled,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                onClick = viewModel::toggleTorch,
                                testTag = "scanner_torch_button"
                            )
                        }
                        if (hasCameraPermission && uiState.hasCameraSwitch) {
                            TopFloatingIcon(
                                icon = QRLensIcons.Cameraswitch,
                                contentDescription = stringResource(R.string.scanner_flip_camera),
                                active = uiState.useFrontCamera,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                onClick = viewModel::toggleCamera,
                                testTag = "scanner_flip_button"
                            )
                        }
                    } else {
                        TopFloatingIcon(
                            icon = QRLensIcons.PhotoLibrary,
                            contentDescription = stringResource(R.string.scanner_scan_image),
                            active = false,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onClick = onOpenScanImage,
                            testTag = "scanner_image_button"
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TopFloatingIcon(
                        icon = QRLensIcons.PlaylistAddCheck,
                        contentDescription = "Batch Scan Mode",
                        active = uiState.batchModeEnabled,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = {
                            if (uiState.batchModeEnabled && uiState.batchItems.isNotEmpty()) {
                                showBatchSheet = true
                            } else {
                                viewModel.toggleBatchMode()
                            }
                        },
                        testTag = "scanner_batch_button"
                    )
                    TopFloatingIcon(
                        icon = QRLensIcons.HelpOutline,
                        contentDescription = stringResource(R.string.scanner_help),
                        active = false,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = onOpenHelp,
                        testTag = "scanner_help_button"
                    )
                    TopFloatingIcon(
                        icon = QRLensIcons.Settings,
                        contentDescription = "Settings",
                        active = false,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = onOpenSettings,
                        testTag = "scanner_settings_button"
                    )
                }
            }

            // Compact horizontally scrollable Scan Mode + Engine quick chips
            if (hasCameraPermission && uiState.cameraError == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScannerScanMode.entries.forEach { mode ->
                        val selected = prefs.scanMode == mode
                        HudQuickChip(
                            label = mode.shortLabel,
                            selected = selected,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onClick = { viewModel.setScanMode(mode) },
                            testTag = "scan_mode_${mode.name.lowercase(Locale.US)}"
                        )
                    }
                    HudQuickChip(
                        label = "Continuous",
                        selected = prefs.continuousScanMode,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = viewModel::toggleContinuousScanMode,
                        testTag = "scanner_continuous_chip"
                    )
                    HudQuickChip(
                        label = if (prefs.focusLockEnabled) "AF Locked" else "AF Auto",
                        selected = prefs.focusLockEnabled,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = { viewModel.setQuickFocusLock(!prefs.focusLockEnabled) },
                        testTag = "scanner_focus_lock_chip"
                    )
                    HudQuickChip(
                        label = "360°",
                        selected = prefs.enhanced360Mode,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = viewModel::toggleEnhanced360Mode,
                        testTag = "scanner_360_chip"
                    )
                }
            }

            // Status / Mode badges row (Private mode, Batch counter, Auto-flash, Low-light hint, Continuous banner)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (prefs.privateScanningMode) {
                    Surface(
                        color = GraphiteDark.copy(alpha = 0.88f),
                        contentColor = accentColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(QRLensIcons.PrivacyTip, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text("Private Mode", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (uiState.batchModeEnabled) {
                    Surface(
                        onClick = { showBatchSheet = true },
                        color = accentColor,
                        contentColor = onAccentColor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("scanner_batch_queue_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Batch Queue: ${uiState.batchItems.size}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (uiState.autoFlashActive) {
                    Surface(
                        color = GraphiteDark.copy(alpha = 0.85f),
                        contentColor = PureWhite,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Auto Torch",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                } else if (uiState.lowLightSuggestionVisible) {
                    Surface(
                        onClick = viewModel::toggleTorch,
                        color = GraphiteDark.copy(alpha = 0.90f),
                        contentColor = accentColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("scanner_low_light_torch_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(QRLensIcons.FlashlightOn, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Low light • Tap for Torch",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                val continuousBanner = uiState.lastContinuousBanner
                if (continuousBanner != null) {
                    val latestEntry = uiState.continuousRecentScans.firstOrNull()
                    Surface(
                        onClick = { latestEntry?.let { viewModel.openContinuousEntry(it) } },
                        color = accentColor,
                        contentColor = onAccentColor,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("scanner_continuous_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(QRLensIcons.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                            Text(
                                text = continuousBanner,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        }
                    }
                }

                if (uiState.detectedHighlights.size > 1) {
                    Surface(
                        color = GraphiteDark.copy(alpha = 0.88f),
                        contentColor = accentColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "${uiState.detectedHighlights.size} codes detected",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Left/Right handed vertical side controls (#18)
        if (hasCameraPermission &&
            (prefs.scannerControlPlacement == ScannerControlPlacementOption.LEFT_HANDED ||
                prefs.scannerControlPlacement == ScannerControlPlacementOption.RIGHT_HANDED)
        ) {
            val sideAlignment = if (prefs.scannerControlPlacement == ScannerControlPlacementOption.LEFT_HANDED) {
                Alignment.CenterStart
            } else {
                Alignment.CenterEnd
            }
            Column(
                modifier = Modifier
                    .align(sideAlignment)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.hasFlash) {
                    TopFloatingIcon(
                        icon = if (uiState.torchEnabled) QRLensIcons.FlashlightOn else QRLensIcons.FlashlightOff,
                        contentDescription = stringResource(R.string.scanner_torch),
                        active = uiState.torchEnabled,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = viewModel::toggleTorch,
                        testTag = "scanner_side_torch_button"
                    )
                }
                if (uiState.hasCameraSwitch) {
                    TopFloatingIcon(
                        icon = QRLensIcons.Cameraswitch,
                        contentDescription = stringResource(R.string.scanner_flip_camera),
                        active = uiState.useFrontCamera,
                        accentColor = accentColor,
                        onAccentColor = onAccentColor,
                        onClick = viewModel::toggleCamera,
                        testTag = "scanner_side_flip_button"
                    )
                }
                TopFloatingIcon(
                    icon = QRLensIcons.Speed,
                    contentDescription = "Camera Diagnostics",
                    active = false,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    onClick = { showDiagnosticsDialog = true },
                    testTag = "scanner_side_diag_button"
                )
            }
        }

        if (hasCameraPermission && uiState.cameraError == null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = bottomDockInset + 10.dp, start = 16.dp, end = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Distance guidance or confirmation dwell bar (#6, #10)
                if (uiState.confirmationProgress > 0f) {
                    Surface(
                        color = GraphiteDark.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.widthIn(max = 260.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (uiState.lockingHighlight != null) "Target locked!" else "Confirming code...",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.lockingHighlight != null) accentColor else PureWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            LinearProgressIndicator(
                                progress = { uiState.confirmationProgress.coerceIn(0f, 1f) },
                                color = accentColor,
                                trackColor = SurfaceGrayDark,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    val guidanceMsg = uiState.distanceHint.message
                    if (prefs.scanDistanceGuidance && guidanceMsg != null) {
                        Surface(
                            color = GraphiteDark.copy(alpha = 0.85f),
                            contentColor = accentColor,
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                text = guidanceMsg,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Compact Bottom utility row (#18)
                if (prefs.scannerControlPlacement == ScannerControlPlacementOption.COMPACT_BOTTOM) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (uiState.hasFlash) {
                            TopFloatingIcon(
                                icon = if (uiState.torchEnabled) QRLensIcons.FlashlightOn else QRLensIcons.FlashlightOff,
                                contentDescription = stringResource(R.string.scanner_torch),
                                active = uiState.torchEnabled,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                onClick = viewModel::toggleTorch,
                                testTag = "scanner_bottom_torch_button"
                            )
                        }
                        if (uiState.hasCameraSwitch) {
                            TopFloatingIcon(
                                icon = QRLensIcons.Cameraswitch,
                                contentDescription = stringResource(R.string.scanner_flip_camera),
                                active = uiState.useFrontCamera,
                                accentColor = accentColor,
                                onAccentColor = onAccentColor,
                                onClick = viewModel::toggleCamera,
                                testTag = "scanner_bottom_flip_button"
                            )
                        }
                        TopFloatingIcon(
                            icon = QRLensIcons.Speed,
                            contentDescription = "Camera Diagnostics",
                            active = false,
                            accentColor = accentColor,
                            onAccentColor = onAccentColor,
                            onClick = { showDiagnosticsDialog = true },
                            testTag = "scanner_bottom_diag_button"
                        )
                    }
                }

                // Pro Camera Tray (Exposure, Diagnostics & Dial launcher)
                AnimatedVisibility(
                    visible = uiState.showControlsTray,
                    enter = fadeIn() + slideInVertically { it / 2 },
                    exit = fadeOut() + slideOutVertically { it / 2 }
                ) {
                    Surface(
                        color = GraphiteDark.copy(alpha = 0.94f),
                        contentColor = PureWhite,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, SurfaceGrayDark),
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Camera & Exposure",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(
                                        onClick = { showDiagnosticsDialog = true },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("${uiState.diagnostics.measuredFps} FPS • Diag", color = SoftGray)
                                    }
                                    TextButton(
                                        onClick = { viewModel.setControlsTrayVisible(false) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                    ) {
                                        Text("Hide", color = accentColor)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setControlsTrayVisible(false)
                                        viewModel.setZoomDialExpanded(true)
                                    },
                                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("tray_open_zoom_dial_button")
                                ) {
                                    Text(
                                        text = "Zoom ${String.format(Locale.US, "%.1fx", uiState.zoomRatio)} • Dial",
                                        color = accentColor,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showTutorialDialog = true },
                                    border = BorderStroke(1.dp, SurfaceGrayDark),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Gestures", color = PureWhite, style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            if (uiState.maxExposure > uiState.minExposure) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Exposure ${if (uiState.exposureIndex > 0) "+${uiState.exposureIndex}" else "${uiState.exposureIndex}"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SoftGray
                                    )
                                    if (uiState.exposureIndex != 0) {
                                        TextButton(
                                            onClick = { viewModel.setExposureIndex(0) },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                        ) {
                                            Text("Reset", color = accentColor)
                                        }
                                    }
                                }
                                Slider(
                                    value = uiState.exposureIndex.toFloat(),
                                    onValueChange = { viewModel.setExposureIndex(it.roundToInt()) },
                                    valueRange = uiState.minExposure.toFloat()..uiState.maxExposure.toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = accentColor,
                                        activeTrackColor = accentColor,
                                        inactiveTrackColor = SurfaceGrayDark
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("scanner_exposure_slider")
                                )
                            }
                        }
                    }
                }

                // Floating Protractor Zoom Dial docked above bottom bar
                ProtractorZoomDial(
                    zoomRatio = uiState.zoomRatio,
                    minZoom = uiState.minZoom,
                    maxZoom = uiState.maxZoom,
                    opticalZoomMax = uiState.opticalZoomMax,
                    expanded = uiState.zoomDialExpanded,
                    precisionMode = uiState.precisionZoomActive,
                    accentColor = accentColor,
                    onAccentColor = onAccentColor,
                    reducedMotion = reducedMotion,
                    onExpandedChange = viewModel::setZoomDialExpanded,
                    onPrecisionModeToggle = viewModel::togglePrecisionZoom,
                    onZoomChange = viewModel::setZoomRatio,
                    onUserInteraction = {
                        lastInteractionMs = SystemClock.elapsedRealtime()
                        timedOutDimmed = false
                    }
                )

                if (prefs.showScannerInstructions || !uiState.isScanningActive) {
                    Surface(
                        onClick = {
                            if (!uiState.isScanningActive) {
                                viewModel.resumeScanning()
                            } else {
                                viewModel.setControlsTrayVisible(!uiState.showControlsTray)
                            }
                        },
                        color = if (!uiState.isScanningActive) accentColor else GraphiteDark.copy(alpha = 0.78f),
                        contentColor = if (!uiState.isScanningActive) onAccentColor else PureWhite,
                        shape = RoundedCornerShape(20.dp),
                        border = if (uiState.isScanningActive) BorderStroke(1.dp, SurfaceGrayDark) else null,
                        modifier = Modifier.testTag("scanner_controls_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isScanningActive) QRLensIcons.Tune else QRLensIcons.KeyboardArrowUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            val latencyText = uiState.lastScanLatencyMs?.let { " • ${it}ms" }.orEmpty()
                            Text(
                                text = if (!uiState.isScanningActive) {
                                    "Paused$latencyText — Tap to Resume"
                                } else {
                                    uiState.statusMessage
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudQuickChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = if (selected) accentColor else GraphiteDark.copy(alpha = 0.82f),
        contentColor = if (selected) onAccentColor else PureWhite,
        shape = RoundedCornerShape(14.dp),
        border = if (!selected) BorderStroke(1.dp, SurfaceGrayDark) else null,
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun TopFloatingIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) accentColor else GraphiteDark.copy(alpha = 0.82f),
        contentColor = if (active) onAccentColor else PureWhite,
        border = if (!active) BorderStroke(1.dp, SurfaceGrayDark) else null,
        modifier = Modifier
            .size(44.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(imageVector = icon, contentDescription = contentDescription, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ScannerReticleOverlay(
    isScanningActive: Boolean,
    isTargetLocked: Boolean,
    reducedMotion: Boolean,
    frameStyle: ScannerFrameStyleOption,
    frameColor: Color,
    frameOpacity: Float,
    lineStyle: ScanLineStyleOption,
    lineDurationMs: Int,
    dimmingAlpha: Float,
    centerOnlyScanning: Boolean,
    scanAreaMode: ScanAreaModeOption,
    regionScale: Float,
    regionOffsetX: Float,
    regionOffsetY: Float,
    detectedBarcodes: List<DetectedBarcode>,
    lockedBarcode: DetectedBarcode?,
    onRegionGeometryChange: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val animateReticle = isScanningActive && !isTargetLocked && !reducedMotion
    val lineProgress: Float
    val bracketPulse: Float
    if (animateReticle) {
        val infiniteTransition = rememberInfiniteTransition(label = "scanner_motion")
        val animatedLine by infiniteTransition.animateFloat(
            initialValue = 0.08f,
            targetValue = 0.92f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = lineDurationMs.coerceIn(700, 5000), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "scan_laser"
        )
        val animatedPulse by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bracket_pulse"
        )
        lineProgress = animatedLine
        bracketPulse = animatedPulse
    } else {
        lineProgress = 0.5f
        bracketPulse = 0f
    }

    val effectiveScale = when {
        centerOnlyScanning -> 0.44f
        scanAreaMode == ScanAreaModeOption.SCAN_REGION -> regionScale.coerceIn(0.40f, 0.90f)
        else -> 0.64f
    }
    val effectiveOffsetX = if (scanAreaMode == ScanAreaModeOption.SCAN_REGION && !centerOnlyScanning) regionOffsetX else 0f
    val effectiveOffsetY = if (scanAreaMode == ScanAreaModeOption.SCAN_REGION && !centerOnlyScanning) regionOffsetY else 0f
    val resizableRegion = scanAreaMode == ScanAreaModeOption.SCAN_REGION && !centerOnlyScanning

    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val maxW = with(density) { maxWidth.toPx() }
        val maxH = with(density) { maxHeight.toPx() }
        val minDim = minOf(maxW, maxH).coerceAtLeast(1f)
        val baseSize = (minDim * effectiveScale).coerceIn(170f, minDim * 0.92f)
        val pulseExpand = if (animateReticle) bracketPulse * with(density) { 4.dp.toPx() } else 0f
        val frameSize = baseSize + pulseExpand
        val centerX = (maxW * (0.5f + effectiveOffsetX)).coerceIn(frameSize / 2f + 16f, maxW - frameSize / 2f - 16f)
        val centerY = (maxH * (0.43f + effectiveOffsetY)).coerceIn(frameSize / 2f + 60f, maxH - frameSize / 2f - 80f)
        val left = centerX - frameSize / 2f
        val top = centerY - frameSize / 2f

        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameRect = Rect(left, top, left + frameSize, top + frameSize)
            val cornerRadius = when (frameStyle) {
                ScannerFrameStyleOption.SQUARE, ScannerFrameStyleOption.MINIMAL -> 4.dp.toPx()
                else -> 24.dp.toPx()
            }

            val cutoutPath = Path().apply {
                addRoundRect(RoundRect(frameRect, CornerRadius(cornerRadius, cornerRadius)))
            }

            clipPath(cutoutPath, clipOp = ClipOp.Difference) {
                drawRect(color = Color.Black.copy(alpha = dimmingAlpha.coerceIn(0f, 0.85f)))
            }

            val strokeColor = (if (isScanningActive || isTargetLocked) frameColor else SoftGray)
                .copy(alpha = frameOpacity.coerceIn(0.3f, 1f))
            val strokeW = if (frameStyle == ScannerFrameStyleOption.MINIMAL) 1.5.dp.toPx() else 4.dp.toPx()

            when (frameStyle) {
                ScannerFrameStyleOption.SQUARE,
                ScannerFrameStyleOption.ROUNDED,
                ScannerFrameStyleOption.MINIMAL -> {
                    drawRoundRect(
                        color = strokeColor,
                        topLeft = Offset(left, top),
                        size = Size(frameSize, frameSize),
                        cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                        style = Stroke(width = strokeW)
                    )
                }
                ScannerFrameStyleOption.CORNERS_ONLY -> {
                    val bracketLen = frameSize * 0.17f
                    drawLine(strokeColor, Offset(left, top + cornerRadius), Offset(left, top + bracketLen), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(left + cornerRadius, top), Offset(left + bracketLen, top), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(frameRect.right, top + cornerRadius), Offset(frameRect.right, top + bracketLen), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(frameRect.right - cornerRadius, top), Offset(frameRect.right - bracketLen, top), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(left, frameRect.bottom - cornerRadius), Offset(left, frameRect.bottom - bracketLen), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(left + cornerRadius, frameRect.bottom), Offset(left + bracketLen, frameRect.bottom), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(frameRect.right, frameRect.bottom - cornerRadius), Offset(frameRect.right, frameRect.bottom - bracketLen), strokeW, StrokeCap.Round)
                    drawLine(strokeColor, Offset(frameRect.right - cornerRadius, frameRect.bottom), Offset(frameRect.right - bracketLen, frameRect.bottom), strokeW, StrokeCap.Round)
                }
            }

            // Live detected barcode yellow bounding-box highlights
            val highlightList = if (lockedBarcode != null) listOf(lockedBarcode) else detectedBarcodes
            highlightList.forEach { barcode ->
                val box = barcode.boundingBox ?: return@forEach
                val bxLeft = (box.left * size.width).coerceIn(0f, size.width - 12f)
                val bxTop = (box.top * size.height).coerceIn(0f, size.height - 12f)
                val bxWidth = ((box.right - box.left) * size.width).coerceIn(24f, size.width - bxLeft)
                val bxHeight = ((box.bottom - box.top) * size.height).coerceIn(24f, size.height - bxTop)
                val isPrimaryLock = lockedBarcode != null
                drawRoundRect(
                    color = frameColor.copy(alpha = if (isPrimaryLock) 0.24f else 0.12f),
                    topLeft = Offset(bxLeft, bxTop),
                    size = Size(bxWidth, bxHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                drawRoundRect(
                    color = frameColor,
                    topLeft = Offset(bxLeft, bxTop),
                    size = Size(bxWidth, bxHeight),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                    style = Stroke(width = if (isPrimaryLock) 3.5.dp.toPx() else 2.2.dp.toPx())
                )
            }

            if (isScanningActive && !isTargetLocked && lineStyle != ScanLineStyleOption.NONE) {
                val yPos = if (reducedMotion) top + frameSize * 0.5f else top + frameSize * lineProgress
                val startX = left + 16.dp.toPx()
                val endX = frameRect.right - 16.dp.toPx()
                when (lineStyle) {
                    ScanLineStyleOption.SIMPLE -> {
                        drawLine(
                            color = strokeColor,
                            start = Offset(startX, yPos),
                            end = Offset(endX, yPos),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    ScanLineStyleOption.GRADIENT -> {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, strokeColor, Color.Transparent),
                                startX = startX,
                                endX = endX
                            ),
                            start = Offset(startX, yPos),
                            end = Offset(endX, yPos),
                            strokeWidth = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    ScanLineStyleOption.PULSE -> {
                        val alpha = (0.35f + 0.65f * (1f - bracketPulse)).coerceIn(0.25f, 1f)
                        drawLine(
                            color = strokeColor.copy(alpha = alpha),
                            start = Offset(startX, top + frameSize * 0.5f),
                            end = Offset(endX, top + frameSize * 0.5f),
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    ScanLineStyleOption.NONE -> Unit
                }
            }
        }

        if (resizableRegion) {
            var currentScale by remember(regionScale) { mutableStateOf(regionScale) }
            var currentOx by remember(regionOffsetX) { mutableStateOf(regionOffsetX) }
            var currentOy by remember(regionOffsetY) { mutableStateOf(regionOffsetY) }

            Surface(
                color = frameColor,
                contentColor = CharcoalBlack,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (centerX - 34.dp.toPx()).roundToInt(),
                            (top - 14.dp.toPx()).roundToInt()
                        )
                    }
                    .pointerInput(maxW, maxH) {
                        detectDragGestures(
                            onDragEnd = { onRegionGeometryChange(currentScale, currentOx, currentOy) }
                        ) { change, dragAmount ->
                            change.consume()
                            currentOx = (currentOx + dragAmount.x / maxW).coerceIn(-0.22f, 0.22f)
                            currentOy = (currentOy + dragAmount.y / maxH).coerceIn(-0.22f, 0.22f)
                            onRegionGeometryChange(currentScale, currentOx, currentOy)
                        }
                    }
            ) {
                Text(
                    text = "Move Region",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            Surface(
                color = frameColor,
                contentColor = CharcoalBlack,
                shape = CircleShape,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (left + frameSize - 14.dp.toPx()).roundToInt(),
                            (top + frameSize - 14.dp.toPx()).roundToInt()
                        )
                    }
                    .size(28.dp)
                    .pointerInput(minDim) {
                        detectDragGestures(
                            onDragEnd = { onRegionGeometryChange(currentScale, currentOx, currentOy) }
                        ) { change, dragAmount ->
                            change.consume()
                            val delta = (dragAmount.x + dragAmount.y) / (minDim * 1.4f)
                            currentScale = (currentScale + delta).coerceIn(0.40f, 0.90f)
                            onRegionGeometryChange(currentScale, currentOx, currentOy)
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(QRLensIcons.Crop, contentDescription = "Resize scan region", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ScannerTutorialDialog(
    accentColor: Color,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Scanner Engine 2.0 Tips",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TutorialItem("Protractor Zoom Dial", "Tap the bottom zoom pill to open the rotary arc dial. Long-press the dial for Precision Mode or double-tap to reset to 1.0x.", accentColor)
                TutorialItem("360° & Continuous Modes", "Use the top chips to switch between All Formats, QR Only, 1D Barcodes, Continuous live logging, AF Lock, and 360° boost.", accentColor)
                TutorialItem("Touch Gestures", "Tap preview to focus, pinch anywhere to zoom, swipe up for exposure & diagnostics, or long-press for quick options.", accentColor)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Got It", color = accentColor, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun TutorialItem(title: String, body: String, accentColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = accentColor, fontWeight = FontWeight.Bold)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CameraPermissionPrompt(
    permanentlyDenied: Boolean,
    bottomDockInset: Dp,
    accentColor: Color,
    onAccentColor: Color,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenScanImage: () -> Unit,
    onOpenHelp: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, bottom = bottomDockInset),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GraphiteDark,
            contentColor = PureWhite,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, SurfaceGrayDark),
            modifier = Modifier.widthIn(max = 440.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    contentColor = onAccentColor,
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(QRLensIcons.QrCodeScanner, contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_title),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.scanner_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                if (permanentlyDenied) {
                    Button(
                        onClick = onOpenSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_camera_settings_button")
                    ) {
                        Text(stringResource(R.string.scanner_permission_settings), fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = onRequestPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("grant_camera_permission_button")
                    ) {
                        Text(stringResource(R.string.scanner_permission_grant), fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onOpenScanImage,
                    border = BorderStroke(1.dp, SurfaceGrayDark),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_scan_image_button")
                ) {
                    Icon(QRLensIcons.PhotoLibrary, contentDescription = null, tint = PureWhite, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Scan from Photo Instead", color = PureWhite)
                }
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onOpenHelp) {
                    Text("How Scanning Works", color = accentColor)
                }
            }
        }
    }
}

@Composable
private fun CameraErrorFallback(
    errorMessage: String,
    bottomDockInset: Dp,
    accentColor: Color,
    onAccentColor: Color,
    onRetry: () -> Unit,
    onOpenScanImage: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 24.dp, end = 24.dp, bottom = bottomDockInset),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GraphiteDark,
            contentColor = PureWhite,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, SurfaceGrayDark),
            modifier = Modifier.widthIn(max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Camera Unavailable", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text(errorMessage, style = MaterialTheme.typography.bodyMedium, color = SoftGray, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onRetry, border = BorderStroke(1.dp, SurfaceGrayDark)) {
                        Text("Retry", color = PureWhite)
                    }
                    Button(
                        onClick = onOpenScanImage,
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor)
                    ) {
                        Text("Scan Image", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )
    runCatching { context.startActivity(intent) }
}
