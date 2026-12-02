package com.qrlens.dip.generator

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.security.BatchCheckpointStore
import com.qrlens.dip.security.BatchGenerationCheckpoint
import com.qrlens.dip.settings.QrExportFormatOption
import com.qrlens.dip.settings.UserPreferences
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.WarningYellow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchGeneratorSheet(
    activeFormatLabel: String,
    activeFormat: BarcodeFormatType = BarcodeFormatType.QR_CODE,
    prefs: UserPreferences = UserPreferences(),
    batchCheckpointStore: BatchCheckpointStore? = null,
    onGenerateEntries: suspend (
        lines: List<String>,
        targetFormat: BarcodeFormatType,
        exportSizePx: Int,
        exportFormat: QrExportFormatOption,
        titles: List<String>?,
        onProgress: (Int) -> Unit
    ) -> List<BatchExportEntry>,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    var rawLines by remember { mutableStateOf("") }
    var targetFormat by remember {
        mutableStateOf(
            if (activeFormat in BarcodeFormatType.generatable1DFormats) activeFormat else BarcodeFormatType.QR_CODE
        )
    }
    var exportFormat by remember {
        mutableStateOf(
            if (prefs.batchExportFormat == QrExportFormatOption.WEBP) QrExportFormatOption.PNG else prefs.batchExportFormat
        )
    }
    var exportSizePx by remember { mutableIntStateOf(prefs.batchExportSizePx) }
    var filePrefix by remember { mutableStateOf(prefs.batchDefaultPrefix.ifBlank { "qr" }) }
    var isExporting by remember { mutableStateOf(false) }
    var progressCount by remember { mutableIntStateOf(0) }

    // CSV SAF Import state (#47)
    var csvTable by remember { mutableStateOf<List<List<String>>?>(null) }
    var csvHasHeader by remember { mutableStateOf(true) }
    var selectedPayloadCol by remember { mutableIntStateOf(0) }
    var selectedTitleCol by remember { mutableStateOf<Int?>(null) }
    var importedTitles by remember { mutableStateOf<List<String>?>(null) }

    // Checkpoint recovery state (#50)
    var savedCheckpoint by remember { mutableStateOf(batchCheckpointStore?.loadCheckpoint()) }

    val availableFormats = remember {
        listOf(BarcodeFormatType.QR_CODE) + BarcodeFormatType.generatable1DFormats
    }

    val rawParsedLines = remember(rawLines) {
        rawLines.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(50)
    }

    val validCount = remember(rawParsedLines, targetFormat) {
        if (targetFormat == BarcodeFormatType.QR_CODE) {
            rawParsedLines.size
        } else {
            rawParsedLines.count { QrPayloadBuilder.validateAndNormalize1D(targetFormat, it).second == null }
        }
    }

    fun applyCsvSelection() {
        val rows = csvTable ?: return
        val dataRows = if (csvHasHeader && rows.size > 1) rows.drop(1) else rows
        val payloads = mutableListOf<String>()
        val titles = mutableListOf<String>()
        dataRows.take(50).forEach { cols ->
            val p = cols.getOrNull(selectedPayloadCol)?.trim().orEmpty()
            if (p.isNotEmpty()) {
                payloads += p
                val t = selectedTitleCol?.let { cols.getOrNull(it)?.trim() }.orEmpty()
                titles += t
            }
        }
        rawLines = payloads.joinToString("\n")
        importedTitles = if (selectedTitleCol != null) titles else null
        csvTable = null
    }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val parsed = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            reader.readLines()
                                .filter { it.isNotBlank() }
                                .map(::parseCsvLine)
                                .filter { it.isNotEmpty() }
                        }
                    }.getOrNull()
                }
                if (parsed.isNullOrEmpty()) {
                    onMessage("Selected CSV file contained no rows.")
                } else {
                    csvTable = parsed
                    selectedPayloadCol = 0
                    selectedTitleCol = if ((parsed.firstOrNull()?.size ?: 0) > 1) 1 else null
                }
            }
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            isExporting = true
            progressCount = 0
            scope.launch {
                batchCheckpointStore?.saveCheckpoint(
                    BatchGenerationCheckpoint(
                        payloads = rawParsedLines,
                        completedCount = 0,
                        formatName = targetFormat.name,
                        exportFormatName = exportFormat.name,
                        prefix = filePrefix,
                        sizePx = exportSizePx,
                        savedAtMillis = System.currentTimeMillis()
                    )
                )

                val entries = onGenerateEntries(
                    rawParsedLines,
                    targetFormat,
                    exportSizePx,
                    exportFormat,
                    importedTitles
                ) { done ->
                    progressCount = done
                    if (done % 5 == 0 || done == rawParsedLines.size) {
                        batchCheckpointStore?.saveCheckpoint(
                            BatchGenerationCheckpoint(
                                payloads = rawParsedLines,
                                completedCount = done,
                                formatName = targetFormat.name,
                                exportFormatName = exportFormat.name,
                                prefix = filePrefix,
                                sizePx = exportSizePx,
                                savedAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                }
                if (entries.isEmpty()) {
                    isExporting = false
                    onMessage("No valid codes found for ${targetFormat.displayName}.")
                    return@launch
                }
                QrImageExporter.exportBatchZipToUri(
                    context = context,
                    uri = uri,
                    entries = entries,
                    format = exportFormat,
                    filePrefix = filePrefix
                ).onSuccess { count ->
                    batchCheckpointStore?.clearCheckpoint()
                    savedCheckpoint = null
                    onMessage("Exported $count ${exportFormat.extension.uppercase()} codes + manifest ZIP.")
                    onDismiss()
                }.onFailure {
                    onMessage("Batch ZIP export failed. Checkpoint kept for resume.")
                }
                isExporting = false
            }
        }
    }

    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = accent,
        selectedLabelColor = onAccent
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(QRLensIcons.Layers, contentDescription = null, tint = accent)
                    Column {
                        Text("Batch Generator", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Up to 50 rows • ${targetFormat.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        csvImportLauncher.launch(arrayOf("text/*", "text/csv", "text/comma-separated-values", "application/csv"))
                    },
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("batch_import_csv_button")
                ) {
                    Icon(QRLensIcons.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Import CSV")
                }
            }

            // Resume Interrupted Batch Banner (#50)
            savedCheckpoint?.let { cp ->
                Surface(
                    color = WarningYellow.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, WarningYellow.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("batch_checkpoint_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Saved Batch Draft (${cp.completedCount}/${cp.payloads.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Format: ${cp.formatName} • ${cp.exportFormatName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = {
                            rawLines = cp.payloads.joinToString("\n")
                            targetFormat = BarcodeFormatType.entries.firstOrNull { it.name == cp.formatName } ?: BarcodeFormatType.QR_CODE
                            exportFormat = QrExportFormatOption.entries.firstOrNull { it.name == cp.exportFormatName } ?: QrExportFormatOption.PNG
                            filePrefix = cp.prefix
                            exportSizePx = cp.sizePx
                            onMessage("Restored ${cp.payloads.size} batch entries.")
                        }) {
                            Text("Resume", color = accent, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = {
                            batchCheckpointStore?.clearCheckpoint()
                            savedCheckpoint = null
                        }) {
                            Text("Discard", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // CSV Column Picker Card (#47)
            csvTable?.let { rows ->
                val headers = rows.firstOrNull().orEmpty()
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CSV Column Mapping (${rows.size} rows)", style = MaterialTheme.typography.titleSmall, color = accent)
                            TextButton(onClick = { csvHasHeader = !csvHasHeader }) {
                                Text(if (csvHasHeader) "Skip Header: On" else "Skip Header: Off", color = accent)
                            }
                        }
                        Text("Payload Column", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            headers.forEachIndexed { idx, col ->
                                FilterChip(
                                    selected = selectedPayloadCol == idx,
                                    onClick = { selectedPayloadCol = idx },
                                    label = { Text(col.take(18).ifBlank { "Col ${idx + 1}" }) },
                                    colors = chipColors
                                )
                            }
                        }
                        Text("Title / Label Column (Optional)", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = selectedTitleCol == null,
                                onClick = { selectedTitleCol = null },
                                label = { Text("Auto") },
                                colors = chipColors
                            )
                            headers.forEachIndexed { idx, col ->
                                FilterChip(
                                    selected = selectedTitleCol == idx,
                                    onClick = { selectedTitleCol = idx },
                                    label = { Text(col.take(18).ifBlank { "Col ${idx + 1}" }) },
                                    colors = chipColors
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = ::applyCsvSelection,
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                                modifier = Modifier.weight(1f)
                            ) { Text("Load Rows", fontWeight = FontWeight.Bold) }
                            OutlinedButton(
                                onClick = { csvTable = null },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) { Text("Cancel") }
                        }
                    }
                }
            }

            // Target Format Selector (#48)
            Text("Target Code Format", style = MaterialTheme.typography.labelMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                availableFormats.forEach { fmt ->
                    FilterChip(
                        selected = targetFormat == fmt,
                        onClick = { targetFormat = fmt },
                        label = { Text(fmt.displayName) },
                        colors = chipColors
                    )
                }
            }

            OutlinedTextField(
                value = rawLines,
                onValueChange = {
                    rawLines = it
                    importedTitles = null
                },
                label = { Text("Batch Entries (one per line)") },
                placeholder = { Text("https://example.com/1\nhttps://example.com/2") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedLabelColor = accent,
                    cursorColor = accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("batch_lines_input")
            )

            // Export Format, Resolution & Prefix (#49)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = filePrefix,
                    onValueChange = { filePrefix = it.replace(Regex("[^A-Za-z0-9_-]"), "").take(20) },
                    label = { Text("File Prefix") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(QrExportFormatOption.PNG, QrExportFormatOption.JPEG, QrExportFormatOption.SVG).forEach { fmt ->
                    FilterChip(
                        selected = exportFormat == fmt,
                        onClick = { exportFormat = fmt },
                        label = { Text(fmt.extension.uppercase()) },
                        colors = chipColors
                    )
                }
                listOf(512, 1024, 2048).forEach { px ->
                    FilterChip(
                        selected = exportSizePx == px,
                        onClick = { exportSizePx = px },
                        label = { Text("${px}px") },
                        colors = chipColors
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                val invalidCount = rawParsedLines.size - validCount
                val statusText = buildString {
                    append("$validCount valid of ${rawParsedLines.size} row(s)")
                    if (invalidCount > 0) append(" ($invalidCount invalid for ${targetFormat.displayName})")
                    if (prefs.batchDeduplicate) append(" • Auto-dedupe on")
                    append(" • Exports ${exportFormat.extension.uppercase()} + batch_manifest.csv")
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Button(
                onClick = {
                    val cleanPrefix = filePrefix.ifBlank { "qrlens_batch" }
                    createZipLauncher.launch("${cleanPrefix}_${System.currentTimeMillis()}.zip")
                },
                enabled = validCount > 0 && !isExporting,
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("batch_export_zip_button")
            ) {
                if (isExporting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = onAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating $progressCount/${rawParsedLines.size}...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(QRLensIcons.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Batch ZIP ($validCount)", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private fun parseCsvLine(line: String): List<String> {
    val result = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
        val c = line[i]
        when {
            c == '"' -> {
                if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                    sb.append('"')
                    i++
                } else {
                    inQuotes = !inQuotes
                }
            }
            c == ',' && !inQuotes -> {
                result += sb.toString()
                sb.clear()
            }
            else -> sb.append(c)
        }
        i++
    }
    result += sb.toString()
    return result
}
