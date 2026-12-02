package com.qrlens.dip.result

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.barcode.AppLinkPayload
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.CalendarPayload
import com.qrlens.dip.barcode.ContactPayload
import com.qrlens.dip.barcode.EmailPayload
import com.qrlens.dip.barcode.GeoPayload
import com.qrlens.dip.barcode.PaymentPayload
import com.qrlens.dip.barcode.PhonePayload
import com.qrlens.dip.barcode.ProductPayload
import com.qrlens.dip.barcode.SmsPayload
import com.qrlens.dip.barcode.SocialPayload
import com.qrlens.dip.barcode.TextPayload
import com.qrlens.dip.barcode.UrlPayload
import com.qrlens.dip.barcode.WifiPayload
import com.qrlens.dip.generator.QrCodeEncoder
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.navigation.AppDestination
import com.qrlens.dip.settings.DefaultResultActionOption
import com.qrlens.dip.settings.ResultActionType
import com.qrlens.dip.ui.components.ContentTypeBadge
import com.qrlens.dip.ui.components.FormatChip
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.motion.pressBounceScale
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.PureWhite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun ScanResultScreen(
    viewModel: ResultViewModel,
    multiCodesJson: String = "",
    reducedMotion: Boolean = false,
    onNavigateBack: () -> Unit,
    onOpenAnnotationEditor: (Long) -> Unit,
    onOpenGeneratorWithPayload: (String, String) -> Unit,
    onOpenSearchEngines: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs = uiState.preferences
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val toolbarColor = MaterialTheme.colorScheme.surface.toArgb()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showEditContentDialog by remember { mutableStateOf(false) }
    var editDraftValue by remember(uiState.rawValue) { mutableStateOf(uiState.rawValue) }
    var detailsExpanded by remember { mutableStateOf(false) }
    var revealSensitive by remember(prefs.maskSensitiveResults, uiState.rawValue) {
        mutableStateOf(!(prefs.maskSensitiveResults && uiState.isSensitiveContent))
    }

    val multiCodes = remember(multiCodesJson) {
        AppDestination.decodeMultiCodesJson(multiCodesJson)
    }

    val is1DGeneratable = uiState.format in BarcodeFormatType.generatable1DFormats

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uiState.rawValue, uiState.format) {
        previewBitmap = withContext(Dispatchers.Default) {
            if (is1DGeneratable) {
                QrCodeEncoder.encodeBarcodeBitmap(
                    content = uiState.rawValue,
                    format = uiState.format,
                    widthPx = 760,
                    heightPx = 300,
                    foregroundColor = AndroidColor.BLACK,
                    backgroundColor = AndroidColor.WHITE
                ).getOrElse {
                    QrCodeEncoder.encodeQrBitmap(
                        content = uiState.rawValue,
                        sizePx = 560,
                        foregroundColor = AndroidColor.BLACK,
                        backgroundColor = AndroidColor.WHITE
                    ).getOrNull()
                }
            } else {
                QrCodeEncoder.encodeQrBitmap(
                    content = uiState.rawValue,
                    sizePx = 560,
                    foregroundColor = AndroidColor.BLACK,
                    backgroundColor = AndroidColor.WHITE
                ).getOrNull()
            }
        }
    }

    val generatorFormatHint = remember(uiState.format, uiState.parsedPayload) {
        when {
            is1DGeneratable -> uiState.format.name
            uiState.parsedPayload is WifiPayload -> "WIFI"
            uiState.parsedPayload is ContactPayload -> "VCARD"
            uiState.parsedPayload is SocialPayload -> "SOCIAL"
            uiState.parsedPayload is AppLinkPayload -> "APP_LINK"
            uiState.parsedPayload is PaymentPayload -> "PAYMENT"
            else -> "QR_CODE"
        }
    }

    LaunchedEffect(uiState.deleted) {
        if (uiState.deleted) {
            onNavigateBack()
        }
    }

    BackHandler { onNavigateBack() }

    fun notify(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun handleOutcome(outcome: ActionOutcome) {
        when (outcome) {
            is ActionOutcome.Success -> notify(outcome.message)
            is ActionOutcome.Info -> notify(outcome.message)
            is ActionOutcome.Failure -> notify(outcome.message)
        }
    }

    fun copyValueWithPrivacy(label: String, value: String, sensitive: Boolean = uiState.isSensitiveContent) {
        ResultIntentDispatcher.copyToClipboard(
            context = context,
            label = label,
            value = value,
            isSensitive = sensitive
        )
        if (prefs.clipboardAutoClearSeconds > 0) {
            ResultIntentDispatcher.scheduleClipboardClear(
                scope = coroutineScope,
                context = context,
                expectedValue = value,
                clearAfterSeconds = prefs.clipboardAutoClearSeconds
            )
            notify("Copied (${prefs.copyFormat.label}) • auto-clears in ${prefs.clipboardAutoClearSeconds}s")
        } else {
            notify("Copied (${prefs.copyFormat.label})")
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Delete Scan?") },
            text = { Text("This scan record and its notes will be permanently removed from your local history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteRecord()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showEditContentDialog) {
        AlertDialog(
            onDismissRequest = { showEditContentDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Edit Scanned Content") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Update the decoded payload and re-parse structured fields.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = editDraftValue,
                        onValueChange = { editDraftValue = it },
                        minLines = 3,
                        maxLines = 6,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            cursorColor = accent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("result_edit_content_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = editDraftValue.isNotBlank(),
                    onClick = {
                        viewModel.editScannedContent(editDraftValue)
                        showEditContentDialog = false
                        notify("Scan content updated")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                    modifier = Modifier.testTag("result_edit_content_save")
                ) { Text("Save", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditContentDialog = false }) { Text("Cancel") }
            }
        )
    }

    val barTitle = if (prefs.autoLabelResults && uiState.autoLabel.isNotBlank()) {
        uiState.autoLabel
    } else {
        uiState.parsedPayload?.contentType?.displayName ?: "QR Code"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = barTitle,
                onBack = onNavigateBack,
                backTestTag = "result_back_button",
                trailingContent = {
                    if (ResultActionType.FAVORITE in prefs.enabledResultActions) {
                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.toggleFavorite()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("result_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.isFavorite) QRLensIcons.Favorite else QRLensIcons.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (uiState.isFavorite) accent else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (uiState.confirmBeforeDelete) {
                                showDeleteConfirm = true
                            } else {
                                viewModel.deleteRecord()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("result_delete_button")
                    ) {
                        Icon(
                            imageVector = QRLensIcons.DeleteOutline,
                            contentDescription = "Delete scan",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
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
                    .widthIn(max = 680.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (multiCodes.size > 1) {
                    val pagerState = rememberPagerState(initialPage = 0, pageCount = { multiCodes.size })
                    LaunchedEffect(pagerState.currentPage) {
                        val selected = multiCodes[pagerState.currentPage]
                        viewModel.selectCodeFromBatch(selected.rawValue, selected.formatName)
                    }

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val item = multiCodes[page]
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Code ${page + 1} of ${multiCodes.size} • Swipe to switch",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = item.rawValue,
                                    style = MonoCodeStyle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 140.dp)
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(multiCodes.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 9.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) accent else MaterialTheme.colorScheme.outline)
                            )
                        }
                    }
                }

                previewBitmap?.let { bmp ->
                    Box(
                        modifier = Modifier
                            .then(
                                if (is1DGeneratable) {
                                    Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                } else {
                                    Modifier.size(216.dp)
                                }
                            )
                            .clip(RoundedCornerShape(26.dp))
                            .border(2.dp, accent, RoundedCornerShape(26.dp))
                            .background(PureWhite)
                            .clickable { onOpenGeneratorWithPayload(uiState.rawValue, generatorFormatHint) }
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Scanned code preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                val summaryDisplayRaw = remember(uiState.rawValue, revealSensitive, uiState.parsedPayload) {
                    if (revealSensitive) {
                        uiState.rawValue
                    } else {
                        ScanRecordEntity.maskRawValue(
                            uiState.rawValue,
                            uiState.parsedPayload?.contentType ?: com.qrlens.dip.barcode.ContentType.TEXT
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .combinedClickable(
                            onClick = { detailsExpanded = !detailsExpanded },
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val formatted = viewModel.formatValueForCopy()
                                copyValueWithPrivacy("Scanned Value", formatted)
                            }
                        )
                        .testTag("result_summary_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                uiState.parsedPayload?.let { ContentTypeBadge(contentType = it.contentType) }
                                FormatChip(format = uiState.format, subtype = uiState.semanticSubtype)
                                if (uiState.scanLatencyMs > 0L) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Text(
                                            text = "${uiState.scanLatencyMs}ms",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                                .testTag("result_latency_badge")
                                        )
                                    }
                                }
                            }
                            if (prefs.maskSensitiveResults && uiState.isSensitiveContent) {
                                IconButton(
                                    onClick = { revealSensitive = !revealSensitive },
                                    modifier = Modifier.testTag("result_toggle_mask_button")
                                ) {
                                    Icon(
                                        imageVector = if (revealSensitive) QRLensIcons.VisibilityOff else QRLensIcons.Visibility,
                                        contentDescription = if (revealSensitive) "Mask sensitive value" else "Reveal sensitive value"
                                    )
                                }
                            }
                        }

                        Text(
                            text = summaryDisplayRaw,
                            style = MonoCodeStyle,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        val formattedTime = remember(uiState.timestampMillis) {
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                                .format(Date(uiState.timestampMillis))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Scanned $formattedTime • Hold to copy",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    editDraftValue = uiState.rawValue
                                    showEditContentDialog = true
                                },
                                modifier = Modifier.testTag("result_edit_content_button")
                            ) {
                                Icon(
                                    imageVector = QRLensIcons.Edit,
                                    contentDescription = "Edit value",
                                    tint = accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Edit Value", color = accent, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularActionButton(
                        label = if (uiState.isSavedInHistory) "Saved" else "Save",
                        icon = if (uiState.isSavedInHistory) QRLensIcons.BookmarkAdded else QRLensIcons.BookmarkAdd,
                        highlighted = uiState.isSavedInHistory,
                        reducedMotion = reducedMotion,
                        testTag = "result_save_button",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (!uiState.isSavedInHistory) {
                                viewModel.saveToHistory()
                                notify("Saved to history")
                            } else {
                                notify("Already in history")
                            }
                        }
                    )
                    if (ResultActionType.COPY in prefs.enabledResultActions) {
                        CircularActionButton(
                            label = "Copy",
                            icon = QRLensIcons.ContentCopy,
                            highlighted = prefs.defaultResultAction == DefaultResultActionOption.COPY_VALUE,
                            reducedMotion = reducedMotion,
                            testTag = "result_copy_raw_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                copyValueWithPrivacy("Scanned Value", viewModel.formatValueForCopy())
                            }
                        )
                    }
                    if (ResultActionType.SHARE in prefs.enabledResultActions) {
                        CircularActionButton(
                            label = "Share",
                            icon = QRLensIcons.Share,
                            highlighted = prefs.defaultResultAction == DefaultResultActionOption.SHARE_VALUE,
                            reducedMotion = reducedMotion,
                            testTag = "result_share_raw_button",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                handleOutcome(ResultIntentDispatcher.sharePlainText(context, viewModel.formatValueForCopy()))
                            }
                        )
                    }
                    if (ResultActionType.CREATE_QR in prefs.enabledResultActions) {
                        CircularActionButton(
                            label = if (is1DGeneratable) "Edit Code" else "Edit QR",
                            icon = QRLensIcons.QrCode2,
                            highlighted = false,
                            reducedMotion = reducedMotion,
                            testTag = "result_generate_qr_button",
                            onClick = {
                                onOpenGeneratorWithPayload(uiState.rawValue, generatorFormatHint)
                            }
                        )
                    }
                }

                val allowPrimaryAction = ResultActionType.PRIMARY_INTENT in prefs.enabledResultActions
                val allowWebSearch = ResultActionType.WEB_SEARCH in prefs.enabledResultActions

                when (val payload = uiState.parsedPayload) {
                    is UrlPayload -> UrlResultPanel(
                        payload = payload,
                        normalizedUrl = uiState.normalizedUrl,
                        normalizeUrlsEnabled = prefs.normalizeScannedUrls,
                        showUrlPreviewCard = prefs.showUrlPreviewCard,
                        linkOpeningMode = prefs.linkOpeningMode,
                        confirmSuspiciousLinks = prefs.confirmSuspiciousLinks,
                        allowPrimaryAction = allowPrimaryAction,
                        compactText = prefs.compactStructuredResultText,
                        onOpenUrl = { url ->
                            handleOutcome(ResultIntentDispatcher.openUrlWithPolicy(context, url, toolbarColor, prefs))
                        }
                    )
                    is SocialPayload -> SocialResultPanel(
                        payload = payload,
                        allowPrimaryAction = allowPrimaryAction,
                        normalizedUrl = uiState.normalizedUrl,
                        normalizeUrlsEnabled = prefs.normalizeScannedUrls,
                        onOpenProfile = { url ->
                            handleOutcome(ResultIntentDispatcher.openUrlWithPolicy(context, url, toolbarColor, prefs))
                        }
                    )
                    is AppLinkPayload -> AppLinkResultPanel(
                        payload = payload,
                        allowPrimaryAction = allowPrimaryAction,
                        normalizedUrl = uiState.normalizedUrl,
                        normalizeUrlsEnabled = prefs.normalizeScannedUrls,
                        onOpenStoreLink = { url ->
                            handleOutcome(ResultIntentDispatcher.openUrlWithPolicy(context, url, toolbarColor, prefs))
                        }
                    )
                    is PaymentPayload -> PaymentResultPanel(
                        payload = payload,
                        maskSensitiveResults = prefs.maskSensitiveResults,
                        allowPrimaryAction = allowPrimaryAction,
                        onCopyPayeeId = {
                            val idText = payload.payeeAddress.ifBlank { uiState.rawValue }
                            copyValueWithPrivacy("${payload.schemeLabel} ID", idText, sensitive = true)
                        },
                        onOpenPaymentApp = {
                            handleOutcome(ResultIntentDispatcher.openPaymentUri(context, payload))
                        }
                    )
                    is WifiPayload -> WifiResultPanel(
                        payload = payload,
                        showWifiDetailsBeforeConnect = prefs.showWifiDetailsBeforeConnect,
                        allowPrimaryAction = allowPrimaryAction,
                        onConnectWifi = {
                            handleOutcome(ResultIntentDispatcher.connectToWifi(context, payload))
                        },
                        onCopyPassword = {
                            copyValueWithPrivacy("Wi-Fi Password", payload.password, sensitive = true)
                        },
                        onGenerateWifiQr = {
                            onOpenGeneratorWithPayload(uiState.rawValue, "WIFI")
                        }
                    )
                    is ContactPayload -> ContactResultPanel(
                        payload = payload,
                        enabledFields = prefs.enabledContactFields,
                        compactText = prefs.compactStructuredResultText,
                        allowPrimaryAction = allowPrimaryAction,
                        onAddContact = {
                            handleOutcome(
                                ResultIntentDispatcher.addContactToAddressBook(
                                    context = context,
                                    contact = payload,
                                    enabledFields = prefs.enabledContactFields
                                )
                            )
                        },
                        onGenerateQr = {
                            onOpenGeneratorWithPayload(uiState.rawValue, "VCARD")
                        }
                    )
                    is CalendarPayload -> CalendarResultPanel(
                        payload = payload,
                        compactText = prefs.compactStructuredResultText,
                        allowPrimaryAction = allowPrimaryAction,
                        onAddCalendarEvent = {
                            handleOutcome(ResultIntentDispatcher.addEventToCalendar(context, payload))
                        }
                    )
                    is PhonePayload -> PhoneResultPanel(
                        payload = payload,
                        allowPrimaryAction = allowPrimaryAction,
                        onCallNumber = {
                            handleOutcome(ResultIntentDispatcher.dialPhoneNumber(context, payload))
                        },
                        onSaveContact = {
                            handleOutcome(
                                ResultIntentDispatcher.addContactToAddressBook(
                                    context = context,
                                    contact = ContactPayload(fullName = "", phones = listOf(payload.phoneNumber)),
                                    enabledFields = prefs.enabledContactFields
                                )
                            )
                        }
                    )
                    is EmailPayload -> EmailResultPanel(
                        payload = payload,
                        compactText = prefs.compactStructuredResultText,
                        allowPrimaryAction = allowPrimaryAction,
                        onComposeEmail = {
                            handleOutcome(ResultIntentDispatcher.composeEmail(context, payload))
                        }
                    )
                    is SmsPayload -> SmsResultPanel(
                        payload = payload,
                        allowPrimaryAction = allowPrimaryAction,
                        onOpenSms = {
                            handleOutcome(ResultIntentDispatcher.composeSms(context, payload))
                        }
                    )
                    is GeoPayload -> GeoResultPanel(
                        payload = payload,
                        allowPrimaryAction = allowPrimaryAction,
                        onOpenMaps = {
                            handleOutcome(ResultIntentDispatcher.openGeoLocation(context, payload))
                        },
                        onShareCoords = {
                            val coordStr = "${payload.latitude}, ${payload.longitude}"
                            handleOutcome(ResultIntentDispatcher.sharePlainText(context, coordStr, "Share Coordinates"))
                        }
                    )
                    is ProductPayload -> ProductBarcodeResultPanel(
                        payload = payload,
                        checksumValidation = uiState.checksumValidation,
                        searchEngines = uiState.searchEngines,
                        enableProductLookup = prefs.enableProductLookup && allowWebSearch,
                        onSearchWithUrl = { searchUrl ->
                            handleOutcome(ResultIntentDispatcher.openUrlWithPolicy(context, searchUrl, toolbarColor, prefs))
                        },
                        onManageSearchEngines = onOpenSearchEngines
                    )
                    is TextPayload -> PlainTextResultPanel(payload = payload)
                    null -> Unit
                }

                if (ResultActionType.NOTES in prefs.enabledResultActions) {
                    var dragAccumulated by remember { mutableFloatStateOf(0f) }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragAccumulated = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        dragAccumulated += dragAmount
                                        if (dragAccumulated < -36f) {
                                            detailsExpanded = true
                                        } else if (dragAccumulated > 36f) {
                                            detailsExpanded = false
                                        }
                                    }
                                )
                            }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { detailsExpanded = !detailsExpanded }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.outline)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = QRLensIcons.Inventory2,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (uiState.isInventoryItem) {
                                                "Inventory & Raw Details • Qty ${uiState.inventoryQuantity}"
                                            } else {
                                                "Notes, Inventory & Raw Value"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Icon(
                                        imageVector = if (detailsExpanded) QRLensIcons.ExpandLess else QRLensIcons.ExpandMore,
                                        contentDescription = "Expand details"
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = detailsExpanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Notes & Inventory", style = MaterialTheme.typography.labelLarge)
                                        TextButton(
                                            onClick = {
                                                viewModel.ensureRecordSavedForAnnotation { id ->
                                                    onOpenAnnotationEditor(id)
                                                }
                                            },
                                            modifier = Modifier.testTag("result_edit_annotation_button")
                                        ) {
                                            Icon(
                                                QRLensIcons.EditNote,
                                                contentDescription = null,
                                                tint = accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Edit", color = accent, fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    if (uiState.isInventoryItem) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
                                        ) {
                                            Text(
                                                text = buildString {
                                                    append("Qty: ${uiState.inventoryQuantity}")
                                                    if (uiState.inventorySku.isNotBlank()) append(" • SKU: ${uiState.inventorySku}")
                                                    if (uiState.inventoryCategory.isNotBlank()) append(" • ${uiState.inventoryCategory}")
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    if (uiState.productDescription.isNotBlank()) {
                                        Text(uiState.productDescription, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (uiState.note.isNotBlank()) {
                                        Text(
                                            text = uiState.note,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else if (!uiState.isInventoryItem && uiState.productDescription.isBlank()) {
                                        Text(
                                            text = "Tap Edit to attach notes, SKU tags, or stock quantities.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Text(
                                        text = "ORIGINAL SCANNED VALUE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    SelectionContainer {
                                        Text(text = summaryDisplayRaw, style = MonoCodeStyle)
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun CircularActionButton(
    label: String,
    icon: ImageVector,
    highlighted: Boolean,
    reducedMotion: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = if (highlighted) accent else MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = if (highlighted) onAccent else MaterialTheme.colorScheme.onSurface,
            shape = CircleShape,
            border = if (!highlighted) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .pressBounceScale(interactionSource, reducedMotion)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick
                )
                .minimumInteractiveComponentSize()
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(22.dp))
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (highlighted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (highlighted) FontWeight.Bold else FontWeight.Medium
        )
    }
}
