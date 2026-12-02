package com.qrlens.dip.export

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.history.HistoryBackupManager
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.HistoryViewModel
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.settings.HistoryExportFormatOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.MonoCodeStyle
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CsvExportScreen(
    historyViewModel: HistoryViewModel,
    historyRepository: HistoryRepository,
    settingsRepository: SettingsRepository,
    historyBackupManager: HistoryBackupManager? = null,
    selectedIdsArg: List<Long>,
    initialScopeName: String,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val historyState by historyViewModel.uiState.collectAsStateWithLifecycle()
    val allRecords by historyRepository.allScans.collectAsStateWithLifecycle(initialValue = emptyList())
    val prefs by settingsRepository.preferences.collectAsStateWithLifecycle(initialValue = settingsRepository.currentSnapshot)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    var scope by remember {
        mutableStateOf(
            CsvExportScope.entries.firstOrNull { it.name == initialScopeName }
                ?: if (selectedIdsArg.isNotEmpty()) CsvExportScope.SELECTED else CsvExportScope.ALL
        )
    }
    var exportFormat by remember(prefs.defaultHistoryExportFormat) {
        mutableStateOf(prefs.defaultHistoryExportFormat)
    }

    val recordsToExport = remember(scope, allRecords, historyState.items, selectedIdsArg) {
        when (scope) {
            CsvExportScope.ALL -> allRecords
            CsvExportScope.FILTERED -> historyState.items
            CsvExportScope.SELECTED -> {
                val idSet = if (selectedIdsArg.isNotEmpty()) selectedIdsArg.toSet() else historyState.selectedIds
                allRecords.filter { it.id in idSet }
            }
        }
    }

    val exportedPayload = remember(
        recordsToExport,
        exportFormat,
        prefs.csvIncludeInventoryColumns,
        prefs.csvIncludeUtf8Bom
    ) {
        if (exportFormat == HistoryExportFormatOption.JSON && historyBackupManager != null) {
            historyBackupManager.buildHistoryRecordsJson(recordsToExport)
        } else {
            CsvExporter.generateCsvString(
                records = recordsToExport,
                includeInventoryColumns = prefs.csvIncludeInventoryColumns,
                includeUtf8Bom = prefs.csvIncludeUtf8Bom
            )
        }
    }

    val mimeType = if (exportFormat == HistoryExportFormatOption.JSON) "application/json" else "text/csv"

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(mimeType)
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                CsvExporter.writeCsvToUri(context, uri, exportedPayload)
                    .onSuccess {
                        snackbarHostState.showSnackbar("Exported ${recordsToExport.size} records to ${exportFormat.name}")
                    }
                    .onFailure { snackbarHostState.showSnackbar("Failed to write ${exportFormat.name} file") }
            }
        }
    }

    BackHandler { onNavigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = "Export History",
                onBack = onNavigateBack,
                backTestTag = "csv_export_back_button"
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
                    .widthIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "EXPORT FORMAT",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistoryExportFormatOption.entries.forEach { option ->
                        FilterChip(
                            selected = exportFormat == option,
                            onClick = { exportFormat = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = accent,
                                selectedLabelColor = onAccent
                            )
                        )
                    }
                }

                Text(
                    "RECORDS TO EXPORT",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CsvExportScope.entries.forEach { option ->
                        val enabled = option != CsvExportScope.SELECTED ||
                            selectedIdsArg.isNotEmpty() ||
                            historyState.selectedIds.isNotEmpty()
                        FilterChip(
                            selected = scope == option,
                            onClick = { if (enabled) scope = option },
                            enabled = enabled,
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = accent,
                                selectedLabelColor = onAccent
                            )
                        )
                    }
                }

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
                        Text(
                            text = "Ready to export ${recordsToExport.size} scan record(s) as ${exportFormat.name}",
                            style = MaterialTheme.typography.titleSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold
                        )
                        if (exportFormat == HistoryExportFormatOption.CSV) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Include Inventory Columns (SKU, Qty, Category)", modifier = Modifier.weight(1f).padding(end = 12.dp))
                                Switch(
                                    checked = prefs.csvIncludeInventoryColumns,
                                    onCheckedChange = { v ->
                                        coroutineScope.launch { settingsRepository.setCsvIncludeInventory(v) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccent,
                                        checkedTrackColor = accent
                                    )
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Include UTF-8 BOM (Excel Compatibility)", modifier = Modifier.weight(1f).padding(end = 12.dp))
                                Switch(
                                    checked = prefs.csvIncludeUtf8Bom,
                                    onCheckedChange = { v ->
                                        coroutineScope.launch { settingsRepository.setCsvIncludeBom(v) }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = onAccent,
                                        checkedTrackColor = accent
                                    )
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            createDocLauncher.launch("qrlens_scans_${System.currentTimeMillis()}.${exportFormat.extension}")
                        },
                        enabled = recordsToExport.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = onAccent
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("csv_save_button")
                    ) {
                        Icon(QRLensIcons.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save ${exportFormat.name}", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            coroutineScope.launch {
                                CsvExporter.writeTempShareCsv(
                                    context = context,
                                    csvContent = exportedPayload,
                                    fileName = "qrlens_export.${exportFormat.extension}"
                                )
                                    .onSuccess { uri ->
                                        ResultIntentDispatcher.shareFileUri(context, uri, mimeType, "Share ${exportFormat.name} Export")
                                    }
                                    .onFailure {
                                        snackbarHostState.showSnackbar("Unable to prepare export share file")
                                    }
                            }
                        },
                        enabled = recordsToExport.isNotEmpty(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("csv_share_button")
                    ) {
                        Icon(QRLensIcons.Share, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share ${exportFormat.name}", color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${exportFormat.name} PREVIEW (FIRST 8 LINES)", style = MaterialTheme.typography.labelMedium, color = accent)
                        val previewSnippet = remember(exportedPayload) {
                            exportedPayload.trimStart('\uFEFF').lines().take(8).joinToString("\n")
                        }
                        Text(text = previewSnippet, style = MonoCodeStyle)
                    }
                }
            }
        }
    }
}
