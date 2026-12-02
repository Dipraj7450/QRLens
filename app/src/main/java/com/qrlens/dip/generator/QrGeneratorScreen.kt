package com.qrlens.dip.generator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.QRLensApplication
import com.qrlens.dip.barcode.WifiEncryption
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.security.BatchCheckpointStore
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.WarningYellow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrGeneratorScreen(
    viewModel: GeneratorViewModel,
    bottomDockInset: Dp = 0.dp,
    batchCheckpointStore: BatchCheckpointStore? = null,
    onOpenSettings: (() -> Unit)? = null,
    onOpenPreview: (
        content: String,
        title: String,
        fgArgb: Int,
        bgArgb: Int,
        ecName: String,
        formatName: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val resolvedCheckpointStore = remember(context, batchCheckpointStore) {
        batchCheckpointStore ?: (context.applicationContext as? QRLensApplication)?.container?.batchCheckpointStore
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val myProfile by viewModel.myContactProfile.collectAsStateWithLifecycle()
    val recentTypes by viewModel.recentTypes.collectAsStateWithLifecycle()
    val savedCodes by viewModel.savedGeneratedCodes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showBatchSheet by remember { mutableStateOf(false) }
    var showSavedSheet by remember { mutableStateOf(false) }

    if (showBatchSheet) {
        BatchGeneratorSheet(
            activeFormatLabel = uiState.selectedType.label,
            activeFormat = uiState.selectedType.barcodeFormat,
            prefs = prefs,
            batchCheckpointStore = resolvedCheckpointStore,
            onGenerateEntries = viewModel::generateBatchEntries,
            onDismiss = { showBatchSheet = false },
            onMessage = { msg ->
                coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }

    if (showSavedSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSavedSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Generated History (${savedCodes.size})", style = MaterialTheme.typography.titleLarge)
                if (savedCodes.isEmpty()) {
                    Text(
                        text = "Codes you save from Create QR or Preview appear here for quick reuse.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(savedCodes, key = { it.id }) { item ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.loadFromGeneratedCode(item)
                                        showSavedSheet = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.payload,
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteGeneratedCode(item.id) }) {
                                        Icon(QRLensIcons.DeleteOutline, contentDescription = "Delete saved code", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = "Create QR",
                onOpenSettings = onOpenSettings,
                settingsTestTag = "create_settings_button",
                trailingContent = {
                    IconButton(
                        onClick = { showBatchSheet = true },
                        modifier = Modifier.testTag("gen_batch_button")
                    ) {
                        Icon(QRLensIcons.Layers, contentDescription = "Batch Generate")
                    }
                    IconButton(
                        onClick = { showSavedSheet = true },
                        modifier = Modifier.testTag("gen_saved_history_button")
                    ) {
                        Icon(QRLensIcons.BookmarkAdded, contentDescription = "Generated History")
                    }
                }
            )
        },
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            val isWide = maxWidth >= 760.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.2f)
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = bottomDockInset + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GeneratorFormSection(
                            uiState = uiState,
                            recentTypes = recentTypes,
                            hasSavedContact = myProfile.fullName.isNotBlank() || myProfile.phone.isNotBlank() || myProfile.email.isNotBlank(),
                            onSelectType = viewModel::selectType,
                            onUpdate = viewModel::updateField,
                            onLoadMyContact = viewModel::loadMyContactProfile,
                            onSaveMyContact = {
                                viewModel.saveCurrentAsMyContactProfile()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Saved as My Contact Card") }
                            }
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.9f)
                            .padding(bottom = bottomDockInset + 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        GeneratorPreviewCard(
                            uiState = uiState,
                            onRegenerate = viewModel::regenerate,
                            onSaveHistory = {
                                viewModel.saveCurrentToGeneratedHistory()
                                coroutineScope.launch { snackbarHostState.showSnackbar("Saved to Generated History") }
                            },
                            onCopyPayload = {
                                ResultIntentDispatcher.copyToClipboard(context, "QR Content", uiState.generatedPayload)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Content copied") }
                            },
                            onOpenPreview = {
                                onOpenPreview(
                                    uiState.generatedPayload,
                                    uiState.selectedType.label,
                                    uiState.foregroundArgb,
                                    uiState.backgroundArgb,
                                    uiState.errorCorrection.name,
                                    uiState.selectedType.barcodeFormat.name
                                )
                            }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomDockInset + 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GeneratorFormSection(
                        uiState = uiState,
                        recentTypes = recentTypes,
                        hasSavedContact = myProfile.fullName.isNotBlank() || myProfile.phone.isNotBlank() || myProfile.email.isNotBlank(),
                        onSelectType = viewModel::selectType,
                        onUpdate = viewModel::updateField,
                        onLoadMyContact = viewModel::loadMyContactProfile,
                        onSaveMyContact = {
                            viewModel.saveCurrentAsMyContactProfile()
                            coroutineScope.launch { snackbarHostState.showSnackbar("Saved as My Contact Card") }
                        }
                    )
                    GeneratorPreviewCard(
                        uiState = uiState,
                        onRegenerate = viewModel::regenerate,
                        onSaveHistory = {
                            viewModel.saveCurrentToGeneratedHistory()
                            coroutineScope.launch { snackbarHostState.showSnackbar("Saved to Generated History") }
                        },
                        onCopyPayload = {
                            ResultIntentDispatcher.copyToClipboard(context, "QR Content", uiState.generatedPayload)
                            coroutineScope.launch { snackbarHostState.showSnackbar("Content copied") }
                        },
                        onOpenPreview = {
                            onOpenPreview(
                                uiState.generatedPayload,
                                uiState.selectedType.label,
                                uiState.foregroundArgb,
                                uiState.backgroundArgb,
                                uiState.errorCorrection.name,
                                uiState.selectedType.barcodeFormat.name
                            )
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratorFormSection(
    uiState: GeneratorUiState,
    recentTypes: List<GeneratorType>,
    hasSavedContact: Boolean,
    onSelectType: (GeneratorType) -> Unit,
    onUpdate: ((GeneratorUiState) -> GeneratorUiState) -> Unit,
    onLoadMyContact: () -> Unit,
    onSaveMyContact: () -> Unit
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )

    if (recentTypes.isNotEmpty()) {
        Text(
            text = "RECENT",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(recentTypes) { type ->
                FilterChip(
                    selected = uiState.selectedType == type,
                    onClick = { onSelectType(type) },
                    label = { Text(type.label) },
                    colors = chipColors
                )
            }
        }
    }

    Text(
        text = "CATEGORY",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(GeneratorType.entries) { type ->
            FilterChip(
                selected = uiState.selectedType == type,
                onClick = { onSelectType(type) },
                label = {
                    Text(
                        text = type.label,
                        fontWeight = if (uiState.selectedType == type) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = uiState.selectedType == type,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.testTag("gen_type_${type.name.lowercase()}")
            )
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (uiState.selectedType) {
                GeneratorType.URL -> {
                    LockedTextField(
                        value = uiState.urlInput,
                        onValueChange = { v -> onUpdate { it.copy(urlInput = v) } },
                        label = "Website URL",
                        placeholder = "https://example.com",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_url_input")
                    )
                }

                GeneratorType.TEXT -> {
                    LockedTextField(
                        value = uiState.plainTextInput,
                        onValueChange = { v -> onUpdate { it.copy(plainTextInput = v) } },
                        label = "Plain Text",
                        placeholder = "Enter any text, note, or identifier...",
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_text_input")
                    )
                }

                GeneratorType.WIFI -> {
                    LockedTextField(
                        value = uiState.wifiSsid,
                        onValueChange = { v -> onUpdate { it.copy(wifiSsid = v) } },
                        label = "Network Name (SSID)",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_wifi_ssid_input")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WifiEncryption.entries.forEach { enc ->
                            FilterChip(
                                selected = uiState.wifiEncryption == enc,
                                onClick = { onUpdate { it.copy(wifiEncryption = enc) } },
                                label = { Text(enc.name) },
                                colors = chipColors
                            )
                        }
                    }
                    if (uiState.wifiEncryption != WifiEncryption.OPEN) {
                        LockedTextField(
                            value = uiState.wifiPassword,
                            onValueChange = { v -> onUpdate { it.copy(wifiPassword = v) } },
                            label = "Password",
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gen_wifi_pass_input")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onUpdate { it.copy(wifiHidden = !it.wifiHidden) } }
                    ) {
                        Checkbox(
                            checked = uiState.wifiHidden,
                            onCheckedChange = { checked -> onUpdate { it.copy(wifiHidden = checked) } },
                            colors = CheckboxDefaults.colors(
                                checkedColor = MaterialTheme.colorScheme.primary,
                                checkmarkColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                        Text("Hidden network", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                GeneratorType.VCARD, GeneratorType.MECARD -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasSavedContact) {
                            OutlinedButton(
                                onClick = onLoadMyContact,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(QRLensIcons.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Fill My Card", color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                        TextButton(
                            onClick = onSaveMyContact,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(QRLensIcons.BookmarkAdded, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save as My Card", color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    LockedTextField(
                        value = uiState.contactName,
                        onValueChange = { v -> onUpdate { it.copy(contactName = v) } },
                        label = "Full Name",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.contactOrg,
                        onValueChange = { v -> onUpdate { it.copy(contactOrg = v) } },
                        label = "Company / Organization",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.contactPhone,
                        onValueChange = { v -> onUpdate { it.copy(contactPhone = v) } },
                        label = "Phone Number",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.contactEmail,
                        onValueChange = { v -> onUpdate { it.copy(contactEmail = v) } },
                        label = "Email",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.contactAddress,
                        onValueChange = { v -> onUpdate { it.copy(contactAddress = v) } },
                        label = "Address",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.contactWebsite,
                        onValueChange = { v -> onUpdate { it.copy(contactWebsite = v) } },
                        label = "Website",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.EMAIL -> {
                    LockedTextField(
                        value = uiState.emailRecipient,
                        onValueChange = { v -> onUpdate { it.copy(emailRecipient = v) } },
                        label = "Recipient Email",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.emailSubject,
                        onValueChange = { v -> onUpdate { it.copy(emailSubject = v) } },
                        label = "Subject",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.emailBody,
                        onValueChange = { v -> onUpdate { it.copy(emailBody = v) } },
                        label = "Message Body",
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.SMS -> {
                    LockedTextField(
                        value = uiState.smsPhone,
                        onValueChange = { v -> onUpdate { it.copy(smsPhone = v) } },
                        label = "Phone Number",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.smsMessage,
                        onValueChange = { v -> onUpdate { it.copy(smsMessage = v) } },
                        label = "SMS Message",
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.PHONE -> {
                    LockedTextField(
                        value = uiState.phoneInput,
                        onValueChange = { v -> onUpdate { it.copy(phoneInput = v) } },
                        label = "Phone Number",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.CALENDAR -> {
                    LockedTextField(
                        value = uiState.eventTitle,
                        onValueChange = { v -> onUpdate { it.copy(eventTitle = v) } },
                        label = "Event Title",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedTextField(
                            value = uiState.eventStartDate,
                            onValueChange = { v -> onUpdate { it.copy(eventStartDate = v) } },
                            label = "Start (YYYY-MM-DD)",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        LockedTextField(
                            value = uiState.eventStartTime,
                            onValueChange = { v -> onUpdate { it.copy(eventStartTime = v) } },
                            label = "Time",
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedTextField(
                            value = uiState.eventEndDate,
                            onValueChange = { v -> onUpdate { it.copy(eventEndDate = v) } },
                            label = "End (YYYY-MM-DD)",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        LockedTextField(
                            value = uiState.eventEndTime,
                            onValueChange = { v -> onUpdate { it.copy(eventEndTime = v) } },
                            label = "Time",
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    LockedTextField(
                        value = uiState.eventLocation,
                        onValueChange = { v -> onUpdate { it.copy(eventLocation = v) } },
                        label = "Location",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.eventDescription,
                        onValueChange = { v -> onUpdate { it.copy(eventDescription = v) } },
                        label = "Description",
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.GEO -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedTextField(
                            value = uiState.geoLatitude,
                            onValueChange = { v -> onUpdate { it.copy(geoLatitude = v) } },
                            label = "Latitude",
                            placeholder = "37.4220",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                        LockedTextField(
                            value = uiState.geoLongitude,
                            onValueChange = { v -> onUpdate { it.copy(geoLongitude = v) } },
                            label = "Longitude",
                            placeholder = "-122.0841",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    LockedTextField(
                        value = uiState.geoLabel,
                        onValueChange = { v -> onUpdate { it.copy(geoLabel = v) } },
                        label = "Location Label (Optional)",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.SOCIAL -> {
                    val platforms = listOf("Instagram", "X / Twitter", "LinkedIn", "GitHub", "YouTube", "TikTok", "Telegram")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        platforms.forEach { p ->
                            FilterChip(
                                selected = uiState.socialPlatform == p,
                                onClick = { onUpdate { it.copy(socialPlatform = p) } },
                                label = { Text(p) },
                                colors = chipColors
                            )
                        }
                    }
                    LockedTextField(
                        value = uiState.socialHandleOrUrl,
                        onValueChange = { v -> onUpdate { it.copy(socialHandleOrUrl = v) } },
                        label = "Username Handle or URL",
                        placeholder = "@username or https://...",
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_social_input")
                    )
                }

                GeneratorType.APP_LINK -> {
                    val stores = listOf("Google Play", "App Store", "Direct URI")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        stores.forEach { s ->
                            FilterChip(
                                selected = uiState.appStoreType == s,
                                onClick = { onUpdate { it.copy(appStoreType = s) } },
                                label = { Text(s) },
                                colors = chipColors
                            )
                        }
                    }
                    LockedTextField(
                        value = uiState.appIdOrUrl,
                        onValueChange = { v -> onUpdate { it.copy(appIdOrUrl = v) } },
                        label = "Package Name / App ID / Link",
                        placeholder = "com.example.app or https://...",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.PAYMENT -> {
                    val methods = listOf("UPI", "SEPA", "Bitcoin", "Ethereum", "Generic")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        methods.forEach { m ->
                            FilterChip(
                                selected = uiState.paymentMethod == m,
                                onClick = { onUpdate { it.copy(paymentMethod = m) } },
                                label = { Text(m) },
                                colors = chipColors
                            )
                        }
                    }
                    LockedTextField(
                        value = uiState.paymentAddress,
                        onValueChange = { v -> onUpdate { it.copy(paymentAddress = v) } },
                        label = when (uiState.paymentMethod) {
                            "UPI" -> "UPI ID (e.g. name@bank)"
                            "SEPA" -> "IBAN"
                            else -> "Wallet / Payment Address"
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_payment_address_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LockedTextField(
                            value = uiState.paymentName,
                            onValueChange = { v -> onUpdate { it.copy(paymentName = v) } },
                            label = "Recipient Name",
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        LockedTextField(
                            value = uiState.paymentAmount,
                            onValueChange = { v -> onUpdate { it.copy(paymentAmount = v) } },
                            label = "Amount (Opt)",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(0.75f)
                        )
                    }
                    LockedTextField(
                        value = uiState.paymentNote,
                        onValueChange = { v -> onUpdate { it.copy(paymentNote = v) } },
                        label = "Reference / Note",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.PRODUCT -> {
                    LockedTextField(
                        value = uiState.productGtin,
                        onValueChange = { v -> onUpdate { it.copy(productGtin = v) } },
                        label = "GTIN / SKU / UPC",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.productName,
                        onValueChange = { v -> onUpdate { it.copy(productName = v) } },
                        label = "Product Name (Optional)",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LockedTextField(
                        value = uiState.productBatch,
                        onValueChange = { v -> onUpdate { it.copy(productBatch = v) } },
                        label = "Batch / Serial (Optional)",
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.CUSTOM -> {
                    LockedTextField(
                        value = uiState.customPayload,
                        onValueChange = { v -> onUpdate { it.copy(customPayload = v) } },
                        label = "Raw Payload String",
                        placeholder = "Enter any protocol URI, JSON, or custom structured string...",
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                GeneratorType.BARCODE_CODE_128,
                GeneratorType.BARCODE_EAN_13,
                GeneratorType.BARCODE_EAN_8,
                GeneratorType.BARCODE_UPC_A,
                GeneratorType.BARCODE_UPC_E,
                GeneratorType.BARCODE_CODE_39,
                GeneratorType.BARCODE_ITF -> {
                    val hintText = when (uiState.selectedType) {
                        GeneratorType.BARCODE_EAN_13 -> "12 or 13 digits (12 auto-computes GS1 check digit)"
                        GeneratorType.BARCODE_EAN_8 -> "7 or 8 digits (7 auto-computes check digit)"
                        GeneratorType.BARCODE_UPC_A -> "11 or 12 digits (11 auto-computes check digit)"
                        GeneratorType.BARCODE_UPC_E -> "8 digits starting with 0 or 1"
                        GeneratorType.BARCODE_CODE_39 -> "Uppercase A-Z, 0-9, and - . $ / + %"
                        GeneratorType.BARCODE_ITF -> "Even number of digits (e.g. 14 digits)"
                        else -> "Any ASCII product SKU, shelf tag, or tracking ID"
                    }
                    LockedTextField(
                        value = uiState.barcode1DInput,
                        onValueChange = { v -> onUpdate { it.copy(barcode1DInput = v) } },
                        label = uiState.selectedType.barcodeFormat.displayName,
                        placeholder = hintText,
                        singleLine = true,
                        keyboardOptions = if (uiState.selectedType in listOf(
                                GeneratorType.BARCODE_EAN_13,
                                GeneratorType.BARCODE_EAN_8,
                                GeneratorType.BARCODE_UPC_A,
                                GeneratorType.BARCODE_UPC_E,
                                GeneratorType.BARCODE_ITF
                            )
                        ) {
                            KeyboardOptions(keyboardType = KeyboardType.Number)
                        } else {
                            KeyboardOptions.Default
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gen_1d_input")
                    )
                    Text(
                        text = hintText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (uiState.validationError != null) {
                Text(
                    text = uiState.validationError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun LockedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            cursorColor = MaterialTheme.colorScheme.primary
        ),
        modifier = modifier
    )
}

@Composable
private fun GeneratorPreviewCard(
    uiState: GeneratorUiState,
    onRegenerate: () -> Unit,
    onSaveHistory: () -> Unit,
    onCopyPayload: () -> Unit,
    onOpenPreview: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (uiState.selectedType.is1DBarcode) "Live Barcode Preview" else "Live QR Preview",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.previewBitmap != null) {
                        IconButton(onClick = onSaveHistory) {
                            Icon(QRLensIcons.BookmarkAdd, contentDescription = "Save to generated history")
                        }
                    }
                    IconButton(onClick = onRegenerate) {
                        Icon(QRLensIcons.Refresh, contentDescription = "Regenerate code")
                    }
                }
            }

            val bmp = uiState.previewBitmap
            if (bmp != null) {
                Box(
                    modifier = Modifier
                        .then(
                            if (uiState.selectedType.is1DBarcode) {
                                Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                            } else {
                                Modifier.size(210.dp)
                            }
                        )
                        .clip(RoundedCornerShape(22.dp))
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
                        .background(if (uiState.transparentBackground) Color.LightGray.copy(alpha = 0.2f) else Color(uiState.backgroundArgb))
                        .clickable { onOpenPreview() }
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Generated code preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                uiState.qualityReport?.let { report ->
                    val warnings = listOfNotNull(report.contrastWarning, report.densityWarning)
                    if (warnings.isNotEmpty()) {
                        Surface(
                            color = WarningYellow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gen_quality_warning_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                warnings.forEach { msg ->
                                    Text(
                                        text = "• $msg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onOpenPreview,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("gen_open_preview_button")
                    ) {
                        Icon(QRLensIcons.Fullscreen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Customize & Export", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onCopyPayload,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Icon(QRLensIcons.ContentCopy, contentDescription = "Copy payload", modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = QRLensIcons.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Complete required fields",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
