package com.qrlens.dip.generator

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.QRLensApplication
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.settings.QrExportFormatOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.UserPreferences
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.WarningYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QrPreviewScreen(
    content: String,
    title: String,
    initialForegroundArgb: Int,
    initialBackgroundArgb: Int,
    initialErrorCorrectionName: String,
    barcodeFormatName: String = "QR_CODE",
    generatedCodeRepository: GeneratedCodeRepository,
    settingsRepository: SettingsRepository? = null,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val resolvedSettingsRepo = remember(settingsRepository, context) {
        settingsRepository ?: (context.applicationContext as? QRLensApplication)?.container?.settingsRepository
    }
    val prefsState = resolvedSettingsRepo?.preferences?.collectAsStateWithLifecycle(
        initialValue = resolvedSettingsRepo.currentSnapshot
    )
    val prefs = prefsState?.value ?: UserPreferences()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val savedPresets by generatedCodeRepository.designPresets.collectAsStateWithLifecycle(initialValue = emptyList())

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    val format = remember(barcodeFormatName) {
        BarcodeFormatType.entries.firstOrNull { it.name == barcodeFormatName } ?: BarcodeFormatType.QR_CODE
    }
    val is1D = format in BarcodeFormatType.generatable1DFormats

    var fgArgb by remember { mutableIntStateOf(initialForegroundArgb) }
    var bgArgb by remember { mutableIntStateOf(initialBackgroundArgb) }
    var gradientEndArgb by remember { mutableStateOf<Int?>(null) }
    var transparentBg by remember { mutableStateOf(false) }
    var exportSizePx by remember(prefs.defaultExportSizePx) { mutableIntStateOf(prefs.defaultExportSizePx) }
    var exportFormat by remember(prefs.defaultExportFormat) { mutableStateOf(prefs.defaultExportFormat) }
    var quietZoneModules by remember(prefs.defaultQuietZoneModules) { mutableIntStateOf(prefs.defaultQuietZoneModules) }
    var logoSizePercent by remember(prefs.defaultLogoSizePercent) { mutableIntStateOf(prefs.defaultLogoSizePercent) }
    var moduleShape by remember { mutableStateOf(QrModuleShape.SQUARE) }
    var finderShape by remember { mutableStateOf(QrFinderShape.SQUARE) }
    var frameLabel by remember { mutableStateOf("") }
    var centerLogo by remember { mutableStateOf<Bitmap?>(null) }
    var presetNameInput by remember { mutableStateOf("") }
    var ecLevel by remember {
        mutableStateOf(
            QrErrorCorrection.entries.firstOrNull { it.name == initialErrorCorrectionName }
                ?: QrErrorCorrection.MEDIUM
        )
    }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }

    var showPrintOptionsDialog by remember { mutableStateOf(false) }
    var printScalePercent by remember(prefs.printScalePercent) { mutableIntStateOf(prefs.printScalePercent) }
    var printCopiesPerPage by remember(prefs.printCopiesPerPage) { mutableIntStateOf(prefs.printCopiesPerPage) }
    var printIncludeCaption by remember(prefs.printIncludeCaption) { mutableStateOf(prefs.printIncludeCaption) }

    LaunchedEffect(prefs.defaultLogoEnabled, is1D) {
        if (!is1D && centerLogo == null && prefs.defaultLogoEnabled && resolvedSettingsRepo?.hasDefaultLogoFile() == true) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(resolvedSettingsRepo.defaultLogoFile.absolutePath) }.getOrNull()
            }
            if (loaded != null) {
                centerLogo = loaded
                if (ecLevel.ordinal < QrErrorCorrection.QUARTILE.ordinal) {
                    ecLevel = QrErrorCorrection.QUARTILE
                }
            }
        }
    }

    val fgPresets = remember {
        listOf(
            AndroidColor.BLACK,
            AndroidColor.parseColor("#191919"),
            AndroidColor.parseColor("#1B4965"),
            AndroidColor.parseColor("#7B2CBF"),
            AndroidColor.parseColor("#007F5F"),
            AndroidColor.WHITE,
            AndroidColor.parseColor("#FFC928")
        )
    }
    val bgPresets = remember {
        listOf(
            AndroidColor.WHITE,
            AndroidColor.parseColor("#F3F3F3"),
            AndroidColor.parseColor("#FFF8DC"),
            AndroidColor.parseColor("#EBF5FB"),
            AndroidColor.parseColor("#191919"),
            AndroidColor.parseColor("#252525")
        )
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                if (loaded != null) {
                    centerLogo = loaded
                    if (ecLevel.ordinal < QrErrorCorrection.QUARTILE.ordinal) {
                        ecLevel = QrErrorCorrection.HIGH
                    }
                }
            }
        }
    }

    val currentStyle = remember(
        exportSizePx, fgArgb, bgArgb, gradientEndArgb, transparentBg, ecLevel,
        moduleShape, finderShape, centerLogo, frameLabel, quietZoneModules, logoSizePercent
    ) {
        QrRenderStyle(
            sizePx = exportSizePx,
            foregroundColor = fgArgb,
            backgroundColor = bgArgb,
            gradientEndColor = gradientEndArgb,
            transparentBackground = transparentBg,
            errorCorrection = ecLevel,
            moduleShape = moduleShape,
            finderShape = finderShape,
            centerLogo = centerLogo,
            frameLabel = frameLabel,
            quietZoneModules = quietZoneModules,
            logoScaleFraction = logoSizePercent / 100f
        )
    }

    val qualityReport = remember(
        content, fgArgb, bgArgb, transparentBg, ecLevel, is1D,
        prefs.showContentLengthWarning, prefs.showContrastWarning
    ) {
        QrQualityAdvisor.analyze(
            content = content,
            foregroundArgb = fgArgb,
            backgroundArgb = bgArgb,
            transparentBg = transparentBg,
            errorCorrection = ecLevel,
            is1DBarcode = is1D,
            checkLength = prefs.showContentLengthWarning,
            checkContrast = prefs.showContrastWarning
        )
    }

    LaunchedEffect(content, format, currentStyle) {
        bitmap = withContext(Dispatchers.Default) {
            if (is1D) {
                QrCodeEncoder.encodeBarcodeBitmap(
                    content = content,
                    format = format,
                    widthPx = exportSizePx,
                    heightPx = (exportSizePx * 0.42f).toInt().coerceAtLeast(320),
                    foregroundColor = fgArgb,
                    backgroundColor = bgArgb,
                    transparentBackground = transparentBg,
                    customLabel = frameLabel
                ).getOrNull()
            } else {
                QrCodeEncoder.encodeStyledQrBitmap(content = content, style = currentStyle).getOrNull()
            }
        }
    }

    val createPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val bmp = bitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            coroutineScope.launch {
                val res = QrImageExporter.saveImageToUri(context, uri, bmp, QrExportFormatOption.PNG)
                val msg = if (res.isSuccess) "Saved PNG (${bmp.width}×${bmp.height})" else "Failed to save PNG"
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val createJpegLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/jpeg")
    ) { uri ->
        val bmp = bitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            coroutineScope.launch {
                val res = QrImageExporter.saveImageToUri(context, uri, bmp, QrExportFormatOption.JPEG)
                val msg = if (res.isSuccess) "Saved JPEG (${bmp.width}×${bmp.height})" else "Failed to save JPEG"
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val createWebpLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/webp")
    ) { uri ->
        val bmp = bitmap ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            coroutineScope.launch {
                val res = QrImageExporter.saveImageToUri(context, uri, bmp, QrExportFormatOption.WEBP)
                val msg = if (res.isSuccess) "Saved WebP (${bmp.width}×${bmp.height})" else "Failed to save WebP"
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    val createSvgLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/svg+xml")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val svgRes = withContext(Dispatchers.Default) {
                    if (is1D) {
                        QrSvgExporter.build1DBarcodeSvg(
                            content = content,
                            format = format,
                            foregroundColor = fgArgb,
                            backgroundColor = bgArgb,
                            transparentBackground = transparentBg,
                            customLabel = frameLabel
                        )
                    } else {
                        QrSvgExporter.buildQrSvg(content = content, style = currentStyle)
                    }
                }
                svgRes.onSuccess { svg ->
                    QrImageExporter.saveSvgToUri(context, uri, svg).onSuccess {
                        snackbarHostState.showSnackbar("Saved scalable SVG vector")
                    }.onFailure {
                        snackbarHostState.showSnackbar("Failed to save SVG")
                    }
                }.onFailure {
                    snackbarHostState.showSnackbar("Failed to generate SVG vector")
                }
            }
        }
    }

    if (showPrintOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showPrintOptionsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Print Sheet Layout") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column {
                        Text(
                            "Code Size on Sheet: $printScalePercent%",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Slider(
                            value = printScalePercent.toFloat(),
                            onValueChange = { printScalePercent = (it / 5f).roundToInt() * 5 },
                            valueRange = 40f..90f,
                            steps = 9,
                            colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Copies Per Page", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(1, 2, 4).forEach { copies ->
                                FilterChip(
                                    selected = printCopiesPerPage == copies,
                                    onClick = { printCopiesPerPage = copies },
                                    label = { Text("$copies×") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent,
                                        selectedLabelColor = onAccent
                                    )
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Include Payload Caption", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = printIncludeCaption, onCheckedChange = { printIncludeCaption = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPrintOptionsDialog = false
                        val bmp = bitmap ?: return@Button
                        coroutineScope.launch {
                            resolvedSettingsRepo?.setPrintLayoutOptions(
                                scalePercent = printScalePercent,
                                copiesPerPage = printCopiesPerPage,
                                includeCaption = printIncludeCaption
                            )
                        }
                        QrImageExporter.printBitmap(
                            context = context,
                            bitmap = bmp,
                            jobName = title,
                            caption = frameLabel.ifBlank { content },
                            scalePercent = printScalePercent,
                            copiesPerPage = printCopiesPerPage,
                            includeCaption = printIncludeCaption
                        ).onFailure { err ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(err.localizedMessage ?: "Print failed")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                ) { Text("Print", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showPrintOptionsDialog = false }) { Text("Cancel") }
            }
        )
    }

    BackHandler { onNavigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = if (is1D) "Barcode Studio" else "QR Studio",
                onBack = onNavigateBack,
                backTestTag = "qr_preview_back_button",
                trailingContent = {
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                generatedCodeRepository.saveGeneratedCode(
                                    GeneratedCodeEntity(
                                        payload = content,
                                        title = "$title: ${content.take(36)}",
                                        generatorType = title,
                                        barcodeFormat = format.name,
                                        foregroundArgb = fgArgb,
                                        backgroundArgb = bgArgb,
                                        gradientEndArgb = gradientEndArgb,
                                        errorCorrection = ecLevel.name,
                                        moduleShape = moduleShape.name,
                                        finderShape = finderShape.name,
                                        transparentBg = transparentBg,
                                        frameLabel = frameLabel
                                    )
                                )
                                snackbarHostState.showSnackbar("Saved to Generated History")
                            }
                        }
                    ) {
                        Text("Save History", color = accent)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "$title • ${format.displayName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                bitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .then(
                                if (is1D) {
                                    Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                } else {
                                    Modifier.size(260.dp)
                                }
                            )
                            .clip(RoundedCornerShape(26.dp))
                            .border(2.dp, accent, RoundedCornerShape(26.dp))
                            .background(if (transparentBg) Color.LightGray.copy(alpha = 0.25f) else Color(bgArgb))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "High-resolution code preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (!transparentBg && fgArgb == bgArgb) {
                    Text(
                        text = "Foreground and background colors match. Choose contrasting colors.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (qualityReport.contrastWarning != null || qualityReport.densityWarning != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preview_quality_warning_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            qualityReport.contrastWarning?.let { msg ->
                                Text(text = "• $msg", style = MaterialTheme.typography.bodySmall, color = WarningYellow)
                            }
                            qualityReport.densityWarning?.let { msg ->
                                Text(
                                    text = "• $msg",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Export format selector
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QrExportFormatOption.entries.forEach { fmt ->
                        FilterChip(
                            selected = exportFormat == fmt,
                            onClick = { exportFormat = fmt },
                            label = { Text(fmt.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent,
                                selectedLabelColor = onAccent
                            )
                        )
                    }
                }

                // Primary & Extended Export Actions
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val stamp = System.currentTimeMillis()
                            when (exportFormat) {
                                QrExportFormatOption.PNG -> createPngLauncher.launch("qrlens_${stamp}.png")
                                QrExportFormatOption.JPEG -> createJpegLauncher.launch("qrlens_${stamp}.jpg")
                                QrExportFormatOption.WEBP -> createWebpLauncher.launch("qrlens_${stamp}.webp")
                                QrExportFormatOption.SVG -> createSvgLauncher.launch("qrlens_${stamp}.svg")
                            }
                        },
                        enabled = bitmap != null || exportFormat == QrExportFormatOption.SVG,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("qr_save_png_button")
                    ) {
                        Icon(QRLensIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save ${exportFormat.name}", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { createSvgLauncher.launch("qrlens_${System.currentTimeMillis()}.svg") },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("qr_save_svg_button")
                    ) {
                        Icon(QRLensIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save SVG")
                    }
                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            coroutineScope.launch {
                                QrImageExporter.saveToGallery(context, bmp, title, exportFormat)
                                    .onSuccess { snackbarHostState.showSnackbar("Saved to Pictures/QRLens (${exportFormat.name})") }
                                    .onFailure { snackbarHostState.showSnackbar("Could not save to gallery") }
                            }
                        },
                        enabled = bitmap != null,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("qr_save_gallery_button")
                    ) {
                        Icon(QRLensIcons.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery")
                    }
                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            coroutineScope.launch {
                                QrImageExporter.copyImageToClipboard(context, bmp, title)
                                    .onSuccess { snackbarHostState.showSnackbar("Image copied to clipboard") }
                                    .onFailure { snackbarHostState.showSnackbar("Copy image failed") }
                            }
                        },
                        enabled = bitmap != null,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(QRLensIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Img")
                    }
                    OutlinedButton(
                        onClick = { showPrintOptionsDialog = true },
                        enabled = bitmap != null,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("qr_print_button")
                    ) {
                        Icon(QRLensIcons.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Print")
                    }
                    OutlinedButton(
                        onClick = {
                            val bmp = bitmap ?: return@OutlinedButton
                            coroutineScope.launch {
                                val rasterFmt = if (exportFormat == QrExportFormatOption.SVG) QrExportFormatOption.PNG else exportFormat
                                QrImageExporter.createShareUri(
                                    context = context,
                                    bitmap = bmp,
                                    fileName = "qrlens_code.${rasterFmt.extension}",
                                    format = rasterFmt
                                ).onSuccess { uri ->
                                    ResultIntentDispatcher.shareFileUri(context, uri, rasterFmt.mimeType, "Share Code Image")
                                }.onFailure {
                                    snackbarHostState.showSnackbar("Unable to prepare image for sharing")
                                }
                            }
                        },
                        enabled = bitmap != null,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("qr_share_png_button")
                    ) {
                        Icon(QRLensIcons.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }

                // Style & Resolution Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Foreground Color", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            fgPresets.forEach { colorInt ->
                                ColorSwatch(colorArgb = colorInt, selected = fgArgb == colorInt) { fgArgb = colorInt }
                            }
                        }

                        if (!is1D) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Gradient Accent", style = MaterialTheme.typography.titleSmall)
                                Switch(
                                    checked = gradientEndArgb != null,
                                    onCheckedChange = { enabled ->
                                        gradientEndArgb = if (enabled) AndroidColor.parseColor("#E65100") else null
                                    }
                                )
                            }
                            if (gradientEndArgb != null) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    fgPresets.filter { it != AndroidColor.WHITE }.forEach { colorInt ->
                                        ColorSwatch(colorArgb = colorInt, selected = gradientEndArgb == colorInt) {
                                            gradientEndArgb = colorInt
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Transparent Background", style = MaterialTheme.typography.titleSmall)
                            Switch(checked = transparentBg, onCheckedChange = { transparentBg = it })
                        }

                        if (!transparentBg) {
                            Text("Background Color", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                bgPresets.forEach { colorInt ->
                                    ColorSwatch(colorArgb = colorInt, selected = bgArgb == colorInt) { bgArgb = colorInt }
                                }
                            }
                        }

                        if (!is1D) {
                            Text("Module Shape", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrModuleShape.entries.forEach { shape ->
                                    FilterChip(
                                        selected = moduleShape == shape,
                                        onClick = { moduleShape = shape },
                                        label = { Text(shape.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = onAccent
                                        )
                                    )
                                }
                            }

                            Text("Finder Eye Style", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrFinderShape.entries.forEach { eye ->
                                    FilterChip(
                                        selected = finderShape == eye,
                                        onClick = { finderShape = eye },
                                        label = { Text(eye.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = onAccent
                                        )
                                    )
                                }
                            }

                            Text("Error Correction Level", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                QrErrorCorrection.entries.forEach { level ->
                                    FilterChip(
                                        selected = ecLevel == level,
                                        onClick = { ecLevel = level },
                                        label = { Text(level.name.take(1), fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = onAccent
                                        )
                                    )
                                }
                            }

                            Text("Quiet Zone Border (Modules)", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(1, 2, 3, 4, 6).forEach { qz ->
                                    FilterChip(
                                        selected = quietZoneModules == qz,
                                        onClick = { quietZoneModules = qz },
                                        label = { Text("${qz}m") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent,
                                            selectedLabelColor = onAccent
                                        )
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        logoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(QRLensIcons.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (centerLogo == null) "Add Center Logo" else "Change Logo")
                                }
                                if (centerLogo != null) {
                                    TextButton(onClick = { centerLogo = null }) {
                                        Text("Remove", color = accent)
                                    }
                                }
                            }

                            if (centerLogo != null) {
                                Text("Center Logo Size: $logoSizePercent%", style = MaterialTheme.typography.titleSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(14, 18, 21, 25, 28).forEach { pct ->
                                        FilterChip(
                                            selected = logoSizePercent == pct,
                                            onClick = { logoSizePercent = pct },
                                            label = { Text("$pct%") },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = accent,
                                                selectedLabelColor = onAccent
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        Text("Resolution (PX)", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(512, 1024, 2048).forEach { sz ->
                                FilterChip(
                                    selected = exportSizePx == sz,
                                    onClick = { exportSizePx = sz },
                                    label = { Text("${sz}px") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent,
                                        selectedLabelColor = onAccent
                                    )
                                )
                            }
                        }

                        OutlinedTextField(
                            value = frameLabel,
                            onValueChange = { frameLabel = it.take(28) },
                            label = { Text("Caption / Frame Label (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedLabelColor = accent,
                                cursorColor = accent
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Reusable Style Presets Card
                if (!is1D) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Reusable Style Presets", style = MaterialTheme.typography.titleSmall)
                            if (savedPresets.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    savedPresets.forEach { preset ->
                                        FilterChip(
                                            selected = false,
                                            onClick = {
                                                fgArgb = preset.foregroundArgb
                                                bgArgb = preset.backgroundArgb
                                                gradientEndArgb = preset.gradientEndArgb
                                                transparentBg = preset.transparentBg
                                                frameLabel = preset.frameLabel
                                                moduleShape = QrModuleShape.entries.firstOrNull { it.name == preset.moduleShape } ?: QrModuleShape.SQUARE
                                                finderShape = QrFinderShape.entries.firstOrNull { it.name == preset.finderShape } ?: QrFinderShape.SQUARE
                                                ecLevel = QrErrorCorrection.entries.firstOrNull { it.name == preset.errorCorrection } ?: QrErrorCorrection.MEDIUM
                                                coroutineScope.launch { snackbarHostState.showSnackbar("Applied preset '${preset.name}'") }
                                            },
                                            label = { Text(preset.name) },
                                            trailingIcon = {
                                                Icon(
                                                    QRLensIcons.Clear,
                                                    contentDescription = "Delete preset",
                                                    modifier = Modifier
                                                        .size(16.dp)
                                                        .clickable {
                                                            coroutineScope.launch {
                                                                generatedCodeRepository.deleteDesignPreset(preset.id)
                                                            }
                                                        }
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = presetNameInput,
                                    onValueChange = { presetNameInput = it },
                                    label = { Text("New Preset Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val name = presetNameInput.trim().ifBlank { "Custom Style" }
                                        coroutineScope.launch {
                                            generatedCodeRepository.saveDesignPreset(
                                                DesignPresetEntity(
                                                    name = name,
                                                    foregroundArgb = fgArgb,
                                                    backgroundArgb = bgArgb,
                                                    gradientEndArgb = gradientEndArgb,
                                                    errorCorrection = ecLevel.name,
                                                    moduleShape = moduleShape.name,
                                                    finderShape = finderShape.name,
                                                    transparentBg = transparentBg,
                                                    frameLabel = frameLabel
                                                )
                                            )
                                            presetNameInput = ""
                                            snackbarHostState.showSnackbar("Saved style preset '$name'")
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Save", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ENCODED PAYLOAD", style = MaterialTheme.typography.labelMedium, color = accent)
                        Text(text = content, style = MonoCodeStyle)
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatch(
    colorArgb: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) accent else MaterialTheme.colorScheme.outline,
                shape = CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            val isLight = AndroidColor.luminance(colorArgb) > 0.5f
            Icon(
                imageVector = QRLensIcons.Check,
                contentDescription = "Selected color",
                tint = if (isLight) Color.Black else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
