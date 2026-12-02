package com.qrlens.dip.settings

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.ui.icons.QRLensIcons
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsStudioHistoryAndResultSection(
    query: String,
    prefs: UserPreferences,
    hasDefaultLogo: Boolean,
    viewModel: SettingsViewModel,
    onPickDefaultLogo: () -> Unit,
    onClearDefaultLogo: () -> Unit,
    onLaunchBackupSave: () -> Unit,
    onLaunchBackupRestoreReplace: () -> Unit,
    onLaunchBackupRestoreMerge: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val chips = settingsChipColors()
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    val showGenerator = matchesSearch(
        query,
        "generator", "error correction", "export size", "export format", "png", "jpeg", "webp", "svg",
        "qr color", "default logo", "logo size", "quiet zone", "contrast warning", "length warning", "print"
    )
    if (showGenerator) {
        SettingsSectionBlock(title = "QR Studio & Printing (31–40)") {
            SettingsChipRow(
                title = "Default Error Correction",
                options = QrErrorCorrection.entries,
                selected = prefs.defaultQrErrorCorrection,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultQrErrorCorrection
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Export Resolution",
                options = listOf(512, 1024, 2048),
                selected = prefs.defaultExportSizePx,
                labelOf = { "${it}px" },
                onSelect = viewModel::setDefaultExportSizePx
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Export Format",
                options = QrExportFormatOption.entries,
                selected = prefs.defaultExportFormat,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultExportFormat
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Default QR Foreground & Background Colors", style = MaterialTheme.typography.titleSmall)
                val fgChoices = listOf(
                    AndroidColor.BLACK,
                    AndroidColor.parseColor("#1B4965"),
                    AndroidColor.parseColor("#7B2CBF"),
                    AndroidColor.parseColor("#007F5F"),
                    AndroidColor.WHITE
                )
                val bgChoices = listOf(
                    AndroidColor.WHITE,
                    AndroidColor.parseColor("#FFF8DC"),
                    AndroidColor.parseColor("#EBF5FB"),
                    AndroidColor.parseColor("#191919")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("FG:", style = MaterialTheme.typography.labelMedium)
                    fgChoices.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (prefs.defaultQrForegroundArgb == c) 2.5.dp else 1.dp,
                                    color = if (prefs.defaultQrForegroundArgb == c) accent else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.setDefaultQrColors(c, prefs.defaultQrBackgroundArgb) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("BG:", style = MaterialTheme.typography.labelMedium)
                    bgChoices.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(
                                    width = if (prefs.defaultQrBackgroundArgb == c) 2.5.dp else 1.dp,
                                    color = if (prefs.defaultQrBackgroundArgb == c) accent else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { viewModel.setDefaultQrColors(prefs.defaultQrForegroundArgb, c) }
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default Center Logo", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (hasDefaultLogo) "Saved logo ready for new QR codes" else "No default center logo saved",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = prefs.defaultLogoEnabled && hasDefaultLogo,
                        enabled = hasDefaultLogo,
                        onCheckedChange = viewModel::setDefaultLogoEnabled
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPickDefaultLogo) {
                        Text(if (hasDefaultLogo) "Change Logo" else "Choose Logo")
                    }
                    if (hasDefaultLogo) {
                        TextButton(onClick = onClearDefaultLogo) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Center Logo Size",
                options = listOf(14, 18, 21, 25, 28),
                selected = prefs.defaultLogoSizePercent,
                labelOf = { "$it%" },
                onSelect = viewModel::setDefaultLogoSizePercent
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Quiet Zone Border",
                options = listOf(1, 2, 3, 4, 6),
                selected = prefs.defaultQuietZoneModules,
                labelOf = { "${it} modules" },
                onSelect = viewModel::setDefaultQuietZoneModules
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Content Density / Length Warning",
                subtitle = "Warn before encoding overly dense QR payloads",
                checked = prefs.showContentLengthWarning,
                onCheckedChange = viewModel::setShowContentLengthWarning
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Color Contrast Warning",
                subtitle = "Alert when foreground and background colors have low contrast",
                checked = prefs.showContrastWarning,
                onCheckedChange = viewModel::setShowContrastWarning
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Default Print Sheet Layout", style = MaterialTheme.typography.titleSmall)
                Text("Print Scale: ${prefs.printScalePercent}%", style = MaterialTheme.typography.bodySmall)
                Slider(
                    value = prefs.printScalePercent.toFloat(),
                    onValueChange = {
                        viewModel.setPrintLayoutOptions(
                            scalePercent = (it / 5f).roundToInt() * 5,
                            copiesPerPage = prefs.printCopiesPerPage,
                            includeCaption = prefs.printIncludeCaption
                        )
                    },
                    valueRange = 40f..90f,
                    steps = 9,
                    colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 4).forEach { copies ->
                        FilterChip(
                            selected = prefs.printCopiesPerPage == copies,
                            onClick = {
                                viewModel.setPrintLayoutOptions(
                                    scalePercent = prefs.printScalePercent,
                                    copiesPerPage = copies,
                                    includeCaption = prefs.printIncludeCaption
                                )
                            },
                            label = { Text("$copies/page") },
                            colors = chips
                        )
                    }
                    FilterChip(
                        selected = prefs.printIncludeCaption,
                        onClick = {
                            viewModel.setPrintLayoutOptions(
                                scalePercent = prefs.printScalePercent,
                                copiesPerPage = prefs.printCopiesPerPage,
                                includeCaption = !prefs.printIncludeCaption
                            )
                        },
                        label = { Text("Include Caption") },
                        colors = chips
                    )
                }
            }
        }
    }

    val showBatch = matchesSearch(
        query,
        "batch", "deduplicate", "prefix", "zip", "checkpoint", "csv"
    )
    if (showBatch) {
        var prefixDraft by remember(prefs.batchDefaultPrefix) { mutableStateOf(prefs.batchDefaultPrefix) }
        SettingsSectionBlock(title = "Batch Operations (41–50)") {
            SettingsSwitchRow(
                title = "Batch Duplicate Filtering",
                subtitle = "Skip repeated payloads across batch scanning and batch studio",
                checked = prefs.batchDeduplicate,
                onCheckedChange = viewModel::setBatchDeduplicate
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Default Batch File Prefix", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = prefixDraft,
                        onValueChange = { prefixDraft = it.take(24) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            viewModel.setBatchDefaultPrefix(prefixDraft)
                            onShowMessage("Batch prefix saved")
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent)
                    ) { Text("Save") }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Batch ZIP Format",
                options = listOf(QrExportFormatOption.PNG, QrExportFormatOption.JPEG, QrExportFormatOption.SVG),
                selected = prefs.batchExportFormat,
                labelOf = { it.name },
                onSelect = viewModel::setBatchExportFormat
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Batch Image Resolution",
                options = listOf(512, 1024, 2048),
                selected = prefs.batchExportSizePx,
                labelOf = { "${it}px" },
                onSelect = viewModel::setBatchExportSizePx
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Clear Saved Batch Studio Checkpoint",
                subtitle = "Discard any paused batch generation recovery state",
                icon = QRLensIcons.PlaylistAddCheck,
                onClick = {
                    viewModel.clearBatchCheckpoint(context)
                    onShowMessage("Cleared batch recovery checkpoint")
                }
            )
        }
    }

    val showHistory = matchesSearch(
        query,
        "history", "retention", "auto delete", "limit", "max items", "group", "density",
        "compact", "export", "csv", "json", "backup", "restore", "merge", "exclude",
        "deletion protection", "sort", "inventory", "bom"
    )
    if (showHistory) {
        SettingsSectionBlock(title = "History, Export & Backup (51–60)") {
            SettingsSwitchRow(
                title = "Save Scan History",
                subtitle = "Automatically persist every scan locally",
                checked = prefs.saveScanHistory,
                onCheckedChange = viewModel::setSaveHistory
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Confirm Before Deleting",
                subtitle = "Ask before removing scans from history",
                checked = prefs.confirmBeforeDelete,
                onCheckedChange = viewModel::setConfirmBeforeDelete
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "History Auto-Retention Window",
                options = HistoryRetentionOption.entries,
                selected = HistoryRetentionOption.entries.firstOrNull { it.days == prefs.historyRetentionDays }
                    ?: HistoryRetentionOption.NEVER,
                labelOf = { it.label },
                onSelect = { viewModel.setHistoryRetentionDays(it.days) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Maximum History Items",
                options = HistoryMaxItemsOption.entries,
                selected = HistoryMaxItemsOption.entries.firstOrNull { it.maxCount == prefs.historyMaxItems }
                    ?: HistoryMaxItemsOption.UNLIMITED,
                labelOf = { it.label },
                onSelect = { viewModel.setHistoryMaxItems(it.maxCount) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "History Grouping",
                options = HistoryGroupingOption.entries,
                selected = prefs.historyGrouping,
                labelOf = { it.label },
                onSelect = viewModel::setHistoryGrouping
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "History Card Density",
                options = HistoryDensityOption.entries,
                selected = prefs.historyDensity,
                labelOf = { it.label },
                onSelect = viewModel::setHistoryDensity
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default History Sort",
                options = HistorySortOrder.entries,
                selected = prefs.defaultSortOrder,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultSortOrder
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default History Export Format",
                options = HistoryExportFormatOption.entries,
                selected = prefs.defaultHistoryExportFormat,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultHistoryExportFormat
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Export Inventory Columns",
                subtitle = "Include SKU, quantity, category, and descriptions in CSV",
                checked = prefs.csvIncludeInventoryColumns,
                onCheckedChange = viewModel::setCsvIncludeInventory
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "CSV UTF-8 BOM Header",
                subtitle = "Improves spreadsheet compatibility in Excel",
                checked = prefs.csvIncludeUtf8Bom,
                onCheckedChange = viewModel::setCsvIncludeBom
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Exclude Types From Auto-History", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(ContentType.WIFI, ContentType.PAYMENT, ContentType.CONTACT, ContentType.PHONE, ContentType.EMAIL).forEach { type ->
                        val excluded = type in prefs.excludedSensitiveTypes
                        FilterChip(
                            selected = excluded,
                            onClick = { viewModel.toggleExcludedSensitiveType(type, !excluded) },
                            label = { Text(type.displayName) },
                            colors = chips
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSliderRow(
                title = "Bulk Deletion Safety Guard Threshold: ${prefs.deletionProtectionThreshold}+ items",
                value = prefs.deletionProtectionThreshold.toFloat(),
                valueRange = 2f..20f,
                steps = 17,
                onValueChange = { viewModel.setDeletionProtectionThreshold(it.roundToInt()) }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Export Full JSON Backup",
                subtitle = "Backup history, batch sessions, presets, engines & settings",
                icon = QRLensIcons.FileDownload,
                onClick = onLaunchBackupSave
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Merge Import JSON Backup",
                subtitle = "Add missing scans and presets without overwriting existing data",
                icon = QRLensIcons.FileUpload,
                onClick = onLaunchBackupRestoreMerge
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsActionRow(
                title = "Full Restore From JSON Backup",
                subtitle = "Replace local database & preferences with a backup archive",
                icon = QRLensIcons.RestartAlt,
                onClick = onLaunchBackupRestoreReplace
            )
        }
    }

    val showResults = matchesSearch(
        query,
        "result", "normalize url", "tracking", "utm", "url preview", "result actions",
        "default action", "copy format", "auto label", "compact text", "contact fields",
        "wifi confirmation", "product lookup"
    )
    if (showResults) {
        SettingsSectionBlock(title = "Result Processing & Smart Actions (61–70)") {
            SettingsSwitchRow(
                title = "Strip URL Tracking Parameters",
                subtitle = "Remove utm_*, fbclid, gclid, igshid, and ref tokens from links",
                checked = prefs.normalizeScannedUrls,
                onCheckedChange = viewModel::setNormalizeScannedUrls
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Show URL Structure Breakdown",
                subtitle = "Display scheme encryption, host, path, and query details",
                checked = prefs.showUrlPreviewCard,
                onCheckedChange = viewModel::setShowUrlPreviewCard
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Enabled Result Actions", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ResultActionType.entries.forEach { action ->
                        val enabled = action in prefs.enabledResultActions
                        FilterChip(
                            selected = enabled,
                            onClick = { viewModel.toggleResultAction(action, !enabled) },
                            label = { Text(action.label) },
                            colors = chips
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Default Result Action Emphasis",
                options = DefaultResultActionOption.entries,
                selected = prefs.defaultResultAction,
                labelOf = { it.label },
                onSelect = viewModel::setDefaultResultAction
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsChipRow(
                title = "Clipboard Copy Format",
                options = CopyFormatOption.entries,
                selected = prefs.copyFormat,
                labelOf = { it.label },
                onSelect = viewModel::setCopyFormat
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Auto-Label Results by Content",
                subtitle = "Show meaningful domain, SSID, or contact names in headers",
                checked = prefs.autoLabelResults,
                onCheckedChange = viewModel::setAutoLabelResults
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Compact Structured Result Cards",
                subtitle = "Condense secondary email/contact/calendar metadata",
                checked = prefs.compactStructuredResultText,
                onCheckedChange = viewModel::setCompactStructuredResultText
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Contact Fields Displayed & Saved", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ContactFieldOption.entries.forEach { field ->
                        val active = field in prefs.enabledContactFields
                        FilterChip(
                            selected = active,
                            onClick = { viewModel.toggleContactField(field, !active) },
                            label = { Text(field.label) },
                            colors = chips
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Confirm Wi-Fi Details Before Connect",
                subtitle = "Show security & SSID prompt before opening Android Wi-Fi flow",
                checked = prefs.showWifiDetailsBeforeConnect,
                onCheckedChange = viewModel::setShowWifiDetailsBeforeConnect
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            SettingsSwitchRow(
                title = "Enable Product Web Lookup",
                subtitle = "Allow product barcodes to open external search providers",
                checked = prefs.enableProductLookup,
                onCheckedChange = viewModel::setEnableProductLookup
            )
        }
    }
}
