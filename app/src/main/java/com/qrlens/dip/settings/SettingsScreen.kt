package com.qrlens.dip.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.R
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onOpenSearchEngines: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val engines by viewModel.searchEngines.collectAsStateWithLifecycle()
    val storageStats by viewModel.storageStats.collectAsStateWithLifecycle()
    val hasDefaultLogo by viewModel.hasDefaultLogo.collectAsStateWithLifecycle()
    val defaultEngine = engines.firstOrNull { it.isDefault } ?: engines.firstOrNull()
    val caps = remember(context) { DeviceCapabilityChecker.inspect(context) }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    var showFormatDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showPermissionDashboard by remember { mutableStateOf(false) }
    var showCapabilityMatrix by remember { mutableStateOf(false) }
    var showBackupReplaceConfirm by remember { mutableStateOf(false) }
    var showGranularClearDialog by remember { mutableStateOf(false) }
    var showResetSettingsDialog by remember { mutableStateOf(false) }

    fun showMessage(msg: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.saveDefaultLogoFromUri(context, uri) { ok ->
                showMessage(if (ok) "Default center logo saved" else "Unable to decode selected image")
            }
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullBackup(context, uri) { res ->
                res.onSuccess { count ->
                    showMessage("Exported full JSON backup ($count scan records)")
                }.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Backup export failed")
                }
            }
        }
    }

    val backupMergeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreOrMergeBackup(context, uri, merge = true) { res ->
                res.onSuccess { summary ->
                    showMessage("Merged ${summary.scansImported} scans, ${summary.generatedCodesImported} generated codes")
                }.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Backup merge failed")
                }
            }
        }
    }

    val backupReplaceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreOrMergeBackup(context, uri, merge = false) { res ->
                res.onSuccess { summary ->
                    showMessage("Restored ${summary.scansImported} scans & preferences")
                }.onFailure { err ->
                    showMessage(err.localizedMessage ?: "Backup restore failed")
                }
            }
        }
    }

    val settingsExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportSettingsOnlyToUri(context, uri) { ok ->
                showMessage(if (ok) "Settings JSON exported" else "Failed to export settings JSON")
            }
        }
    }

    val settingsImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importSettingsOnlyFromUri(context, uri) { ok ->
                showMessage(if (ok) "Settings JSON imported" else "Invalid settings JSON file")
            }
        }
    }

    BackHandler { onNavigateBack() }

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    if (showFormatDialog) {
        AlertDialog(
            onDismissRequest = { showFormatDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Supported Barcode Formats") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { viewModel.setAllFormatsEnabled(true) }) {
                            Text("Enable All", color = accent)
                        }
                        TextButton(onClick = { viewModel.setAllFormatsEnabled(false) }) {
                            Text("QR Only", color = accent)
                        }
                    }
                    BarcodeFormatType.selectableFormats.forEach { format ->
                        val checked = format in prefs.enabledFormats
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { viewModel.toggleFormat(format, !checked) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { viewModel.toggleFormat(format, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = accent,
                                    checkmarkColor = onAccent
                                )
                            )
                            Column {
                                Text(format.displayName, style = MaterialTheme.typography.bodyMedium)
                                val note = when {
                                    format == BarcodeFormatType.GS1_DATABAR -> "1D • GS1 DataBar (RSS-14 & Expanded)"
                                    format == BarcodeFormatType.MAXICODE -> "2D • Logistics MaxiCode (ZXing)"
                                    format.is2D -> "2D Matrix"
                                    else -> "1D Linear"
                                }
                                Text(
                                    note,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFormatDialog = false }) {
                    Text("Done", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Privacy Policy & Permissions") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.about_privacy_summary))
                    Text(
                        text = "• Offline-First Core: No INTERNET permission requested. All scanning, QR generation, and history stay strictly on-device.\n" +
                            "• Camera: Used exclusively while the Scan tab is active to decode barcodes locally.\n" +
                            "• Photo Picking: Uses Android's zero-permission Photo Picker.\n" +
                            "• File Exports: Uses Storage Access Framework so only files you pick are accessed.\n" +
                            "• External Links: Opening URLs or product search launches your external browser only on explicit tap (unless Offline-Only mode is enabled).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text("Close", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPermissionDashboard) {
        val rows = remember(context, prefs.offlineOnlyMode) {
            DeviceCapabilityChecker.buildPermissionDashboard(context)
        }
        AlertDialog(
            onDismissRequest = { showPermissionDashboard = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Permission Audit Dashboard") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rows.forEachIndexed { idx, row ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(row.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                row.statusLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (row.isGrantedOrActive) accent else MaterialTheme.colorScheme.error
                            )
                            Text(
                                row.purpose,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPermissionDashboard = false }) {
                    Text("Done", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showCapabilityMatrix) {
        val matrix = remember(context, prefs) {
            DeviceCapabilityChecker.buildFeatureMatrix(context, prefs)
        }
        AlertDialog(
            onDismissRequest = { showCapabilityMatrix = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Hardware & Capability Matrix") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    matrix.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(item.feature, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = if (item.available) "YES" else "NO",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (item.available) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (idx < matrix.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCapabilityMatrix = false }) {
                    Text("Close", color = accent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showBackupReplaceConfirm) {
        AlertDialog(
            onDismissRequest = { showBackupReplaceConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Replace With Full Backup?") },
            text = {
                Text(
                    "Full Restore replaces your existing scan history, generated QR items, batch sessions, search engines, and preferences with the archive you pick. Use Merge Import if you want to keep existing items."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showBackupReplaceConfirm = false
                    backupReplaceLauncher.launch(arrayOf("application/json", "*/*"))
                }) {
                    Text("Choose Backup", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBackupReplaceConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showGranularClearDialog) {
        var clearScans by remember { mutableStateOf(false) }
        var clearGenerated by remember { mutableStateOf(false) }
        var clearBatchSessions by remember { mutableStateOf(false) }
        var clearTempCache by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showGranularClearDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Selective Privacy Clear") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    @Composable
                    fun checkRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggle(!checked) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = onToggle,
                                colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = onAccent)
                            )
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    checkRow("Scan History & Annotations", clearScans) { clearScans = it }
                    checkRow("Generated QR History & Presets", clearGenerated) { clearGenerated = it }
                    checkRow("Saved Batch Sessions", clearBatchSessions) { clearBatchSessions = it }
                    checkRow("Temp Share & Export Cache", clearTempCache) { clearTempCache = it }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = clearScans || clearGenerated || clearBatchSessions || clearTempCache,
                    onClick = {
                        showGranularClearDialog = false
                        viewModel.clearGranularData(
                            context = context,
                            clearScans = clearScans,
                            clearGenerated = clearGenerated,
                            clearBatchSessions = clearBatchSessions,
                            clearTempCache = clearTempCache
                        ) { msg -> showMessage(msg) }
                    }
                ) {
                    Text("Clear Selected", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGranularClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showResetSettingsDialog) {
        var alsoClearHistory by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showResetSettingsDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Reset All Settings?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Restore all 100 scanner, generator, result, security, theme, and performance preferences to factory defaults.")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { alsoClearHistory = !alsoClearHistory },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = alsoClearHistory,
                            onCheckedChange = { alsoClearHistory = it },
                            colors = CheckboxDefaults.colors(checkedColor = accent, checkmarkColor = onAccent)
                        )
                        Text("Also delete all saved scan history", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetSettingsDialog = false
                    viewModel.resetAllSettings(alsoClearHistory = alsoClearHistory, context = context) {
                        showMessage(
                            if (alsoClearHistory) "All settings reset & scan history cleared"
                            else "All settings restored to factory defaults"
                        )
                    }
                }) {
                    Text("Reset", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetSettingsDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = "Settings",
                onBack = onNavigateBack,
                backTestTag = "settings_back_button"
            )
        },
        modifier = modifier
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
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search settings (zoom, backup, lock, contrast…)") },
                    leadingIcon = {
                        Icon(
                            imageVector = QRLensIcons.Search,
                            contentDescription = "Search settings"
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = QRLensIcons.Clear,
                                    contentDescription = "Clear search"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                        cursorColor = accent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )

                SettingsScannerCoreAndAdvancedSection(
                    query = searchQuery,
                    prefs = prefs,
                    caps = caps,
                    viewModel = viewModel,
                    onOpenFormatDialog = { showFormatDialog = true }
                )

                SettingsStudioHistoryAndResultSection(
                    query = searchQuery,
                    prefs = prefs,
                    hasDefaultLogo = hasDefaultLogo,
                    viewModel = viewModel,
                    onPickDefaultLogo = {
                        logoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClearDefaultLogo = {
                        viewModel.clearDefaultLogo()
                        showMessage("Cleared default center logo")
                    },
                    onLaunchBackupSave = {
                        backupExportLauncher.launch("qrlens_backup_${System.currentTimeMillis()}.json")
                    },
                    onLaunchBackupRestoreReplace = {
                        showBackupReplaceConfirm = true
                    },
                    onLaunchBackupRestoreMerge = {
                        backupMergeLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onShowMessage = ::showMessage
                )

                SettingsPrivacyPersonalizationSystemSection(
                    query = searchQuery,
                    prefs = prefs,
                    caps = caps,
                    storageStats = storageStats,
                    defaultEngine = defaultEngine,
                    viewModel = viewModel,
                    onOpenSearchEngines = onOpenSearchEngines,
                    onOpenHelp = onOpenHelp,
                    onOpenAbout = onOpenAbout,
                    onOpenPrivacyDialog = { showPrivacyDialog = true },
                    onOpenPermissionDashboard = { showPermissionDashboard = true },
                    onOpenCapabilityMatrix = { showCapabilityMatrix = true },
                    onOpenGranularClearDialog = { showGranularClearDialog = true },
                    onOpenResetSettingsDialog = { showResetSettingsDialog = true },
                    onExportSettingsJson = {
                        settingsExportLauncher.launch("qrlens_settings_${System.currentTimeMillis()}.json")
                    },
                    onImportSettingsJson = {
                        settingsImportLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onShowMessage = ::showMessage
                )

                if (searchQuery.isNotBlank() && !hasAnyMatchingSetting(searchQuery)) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("No matching settings", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Try searching for zoom, frame, backup, contrast, offline, or reset.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
