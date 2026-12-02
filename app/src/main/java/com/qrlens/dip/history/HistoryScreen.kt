package com.qrlens.dip.history

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.security.AppLockManager
import com.qrlens.dip.settings.HistoryDensityOption
import com.qrlens.dip.settings.HistoryGroupingOption
import com.qrlens.dip.settings.HistorySortOrder
import com.qrlens.dip.ui.components.ContentTypeBadge
import com.qrlens.dip.ui.components.FormatChip
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.MonoCodeStyle
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    bottomDockInset: Dp = 0.dp,
    isVaultUnlocked: Boolean = true,
    onUnlockVault: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenRecord: (ScanRecordEntity) -> Unit,
    onOpenAnnotationEditor: (Long) -> Unit,
    onOpenCsvExport: (selectedIds: List<Long>, scope: String) -> Unit,
    onCompareScans: (firstId: Long, secondId: Long) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var showFilterSheet by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showClearAllConfirm by remember { mutableStateOf(false) }
    var clearAllProtectedConfirmed by remember { mutableStateOf(false) }
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    var batchProtectedConfirmed by remember { mutableStateOf(false) }
    var expandedRecordId by remember { mutableStateOf<Long?>(null) }
    var revealedSensitiveIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingExportRequest by remember { mutableStateOf<Pair<List<Long>, String>?>(null) }
    var lockError by remember { mutableStateOf<String?>(null) }

    val credentialLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            lockError = null
            onUnlockVault()
        } else {
            lockError = "Device authentication cancelled."
        }
    }

    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    fun showUndoSnackbar(message: String) {
        coroutineScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.restoreLastDeleted()
            }
        }
    }

    fun requestExport(ids: List<Long>, scope: String) {
        val targetItems = if (ids.isNotEmpty()) {
            uiState.items.filter { it.id in ids }
        } else {
            uiState.items
        }
        if (uiState.exportPrivacyWarning && targetItems.any { it.isSensitiveType() }) {
            pendingExportRequest = ids to scope
        } else {
            onOpenCsvExport(ids, scope)
        }
    }

    if (uiState.appLockEnabled && !isVaultUnlocked) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                MinimalHeaderBar(
                    title = "History",
                    onOpenSettings = onOpenSettings,
                    settingsTestTag = "history_settings_button"
                )
            },
            modifier = modifier
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(start = 24.dp, end = 24.dp, bottom = bottomDockInset),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = QRLensIcons.Lock,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = "History Vault Locked",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "App Lock is active. Verify your device PIN or biometrics to view saved scan history.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (lockError != null) {
                            Text(
                                text = lockError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                        Button(
                            onClick = {
                                AppLockManager.authenticate(
                                    context = context,
                                    onSuccess = {
                                        lockError = null
                                        onUnlockVault()
                                    },
                                    onError = { msg -> lockError = msg },
                                    onFallbackCredentialIntent = { intent -> credentialLauncher.launch(intent) }
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("history_unlock_button")
                        ) {
                            Text("Unlock History", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        return
    }

    pendingExportRequest?.let { (ids, scope) ->
        AlertDialog(
            onDismissRequest = { pendingExportRequest = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Sensitive Records Detected") },
            text = {
                Text(
                    "Your export includes sensitive entries such as Wi-Fi credentials, payment payloads, or contact cards. Only share exported files with trusted destinations."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingExportRequest = null
                        onOpenCsvExport(ids, scope)
                    }
                ) { Text("Proceed to Export", color = accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingExportRequest = null }) { Text("Cancel") }
            }
        )
    }

    if (showClearAllConfirm) {
        val requiresExtraGuard = uiState.allCount >= uiState.deletionProtectionThreshold
        AlertDialog(
            onDismissRequest = {
                showClearAllConfirm = false
                clearAllProtectedConfirmed = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Clear History?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Delete all ${uiState.allCount} saved scans or keep your favorited items.")
                    if (requiresExtraGuard) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = clearAllProtectedConfirmed,
                                onCheckedChange = { clearAllProtectedConfirmed = it }
                            )
                            Text(
                                "Confirm bulk deletion (${uiState.allCount} ≥ threshold ${uiState.deletionProtectionThreshold})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !requiresExtraGuard || clearAllProtectedConfirmed,
                    onClick = {
                        showClearAllConfirm = false
                        clearAllProtectedConfirmed = false
                        val count = uiState.allCount
                        viewModel.clearAllHistory()
                        showUndoSnackbar("Cleared $count scan(s)")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear All", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            showClearAllConfirm = false
                            clearAllProtectedConfirmed = false
                            viewModel.clearNonFavorites()
                            showUndoSnackbar("Cleared non-favorite scans")
                        }
                    ) { Text("Keep Favorites", color = accent) }
                    TextButton(onClick = {
                        showClearAllConfirm = false
                        clearAllProtectedConfirmed = false
                    }) { Text("Cancel") }
                }
            }
        )
    }

    if (showBatchDeleteConfirm) {
        val count = uiState.selectedIds.size
        val requiresExtraGuard = count >= uiState.deletionProtectionThreshold
        AlertDialog(
            onDismissRequest = {
                showBatchDeleteConfirm = false
                batchProtectedConfirmed = false
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Delete $count Selected Scans?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Selected records will be removed from local history.")
                    if (requiresExtraGuard) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = batchProtectedConfirmed,
                                onCheckedChange = { batchProtectedConfirmed = it }
                            )
                            Text(
                                "I confirm deleting $count items (protection threshold: ${uiState.deletionProtectionThreshold})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !requiresExtraGuard || batchProtectedConfirmed,
                    onClick = {
                        showBatchDeleteConfirm = false
                        batchProtectedConfirmed = false
                        viewModel.deleteSelected()
                        showUndoSnackbar("Deleted $count scan(s)")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBatchDeleteConfirm = false
                    batchProtectedConfirmed = false
                }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteId?.let { idToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text("Delete Scan?") },
            text = { Text("Remove this scan record from local history?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteId = null
                        viewModel.deleteItem(idToDelete)
                        showUndoSnackbar("Scan removed")
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            HistoryFilterSheetContent(
                filter = uiState.filter,
                effectiveSort = uiState.effectiveSortOrder,
                onSelectContentType = viewModel::setContentTypeFilter,
                onSelectFormat = viewModel::setFormatFilter,
                onSelectDateRange = viewModel::setDateRangeFilter,
                onToggleFavorites = viewModel::setFavoritesOnly,
                onToggleInventory = viewModel::setInventoryOnly,
                onSelectSort = viewModel::setSortOrder,
                onReset = viewModel::resetFilters,
                onClose = { showFilterSheet = false }
            )
        }
    }

    if (showStatsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showStatsSheet = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            HistoryStatsSheetContent(
                stats = uiState.stats,
                onClose = { showStatsSheet = false }
            )
        }
    }

    val isCompact = uiState.density == HistoryDensityOption.COMPACT

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = bottomDockInset)
            )
        },
        topBar = {
            MinimalHeaderBar(
                title = "History",
                onOpenSettings = onOpenSettings,
                settingsTestTag = "history_settings_button",
                trailingContent = {
                    IconButton(
                        onClick = { showStatsSheet = true },
                        enabled = uiState.allCount > 0,
                        modifier = Modifier.testTag("history_stats_button")
                    ) {
                        Icon(QRLensIcons.BarChart, contentDescription = "Scan statistics")
                    }
                    IconButton(
                        onClick = {
                            val scope = if (uiState.filter.activeFilterCount > 0 || uiState.filter.searchQuery.isNotBlank()) {
                                "FILTERED"
                            } else {
                                "ALL"
                            }
                            requestExport(emptyList(), scope)
                        },
                        enabled = uiState.allCount > 0,
                        modifier = Modifier.testTag("history_export_button")
                    ) {
                        Icon(QRLensIcons.FileDownload, contentDescription = "Export History")
                    }
                    IconButton(
                        onClick = { showClearAllConfirm = true },
                        enabled = uiState.allCount > 0,
                        modifier = Modifier.testTag("history_clear_all_button")
                    ) {
                        Icon(QRLensIcons.DeleteSweep, contentDescription = "Clear all history")
                    }
                }
            )
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.filter.searchQuery,
                        onValueChange = viewModel::setSearchQuery,
                        placeholder = { Text("Search content, notes, SKU, session...") },
                        leadingIcon = { Icon(QRLensIcons.Search, contentDescription = null) },
                        trailingIcon = {
                            if (uiState.filter.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(QRLensIcons.Clear, contentDescription = "Clear search")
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
                            .testTag("history_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showFilterSheet = true },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("history_filter_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (uiState.filter.activeFilterCount > 0) {
                                        Badge(containerColor = accent, contentColor = onAccent) {
                                            Text("${uiState.filter.activeFilterCount}")
                                        }
                                    }
                                }
                            ) {
                                Icon(QRLensIcons.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Filters", color = MaterialTheme.colorScheme.onSurface)
                        }

                        FilterChip(
                            selected = uiState.filter.inventoryOnly,
                            onClick = { viewModel.setInventoryOnly(!uiState.filter.inventoryOnly) },
                            label = { Text("Inventory") },
                            leadingIcon = { Icon(QRLensIcons.Inventory2, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = accent,
                                selectedLabelColor = onAccent,
                                selectedLeadingIconColor = onAccent
                            )
                        )
                    }

                    if (uiState.isSelectionMode) {
                        Surface(
                            color = accent,
                            contentColor = onAccent,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${uiState.selectedIds.size} selected",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (uiState.selectedIds.size == 2) {
                                        IconButton(
                                            onClick = {
                                                val ids = uiState.selectedIds.toList()
                                                viewModel.clearSelection()
                                                onCompareScans(ids[0], ids[1])
                                            },
                                            modifier = Modifier.testTag("history_compare_button")
                                        ) {
                                            Icon(QRLensIcons.CompareArrows, contentDescription = "Compare 2 scans")
                                        }
                                    }
                                    IconButton(onClick = viewModel::selectAllVisible) {
                                        Icon(QRLensIcons.SelectAll, contentDescription = "Select all")
                                    }
                                    IconButton(
                                        onClick = { requestExport(uiState.selectedIds.toList(), "SELECTED") }
                                    ) {
                                        Icon(QRLensIcons.FileDownload, contentDescription = "Export selected")
                                    }
                                    IconButton(
                                        onClick = {
                                            if (uiState.confirmBeforeDelete || uiState.selectedIds.size >= uiState.deletionProtectionThreshold) {
                                                showBatchDeleteConfirm = true
                                            } else {
                                                val count = uiState.selectedIds.size
                                                viewModel.deleteSelected()
                                                showUndoSnackbar("Deleted $count scan(s)")
                                            }
                                        }
                                    ) {
                                        Icon(QRLensIcons.DeleteOutline, contentDescription = "Delete selected")
                                    }
                                    TextButton(onClick = viewModel::clearSelection) {
                                        Text("Done", color = onAccent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }

                if (uiState.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 24.dp, end = 24.dp, bottom = bottomDockInset),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = QRLensIcons.History,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(56.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (uiState.allCount == 0) "No Scans Yet" else "No Matching Records",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (uiState.allCount == 0) {
                                    "Point the camera at any QR code or barcode to save it automatically."
                                } else {
                                    "Try clearing your search query or adjusting filters."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (uiState.filter.activeFilterCount > 0 || uiState.filter.searchQuery.isNotBlank()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = {
                                        viewModel.setSearchQuery("")
                                        viewModel.resetFilters()
                                    },
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text("Reset Search & Filters")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomDockInset + 20.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 10.dp)
                    ) {
                        uiState.sections.forEach { section ->
                            if (section.header.isNotBlank()) {
                                item(key = "hdr_${section.header}") {
                                    Text(
                                        text = section.header.uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp, start = 4.dp)
                                    )
                                }
                            }
                            items(section.items, key = { it.id }) { item ->
                                val isSelected = item.id in uiState.selectedIds
                                val isExpanded = expandedRecordId == item.id
                                val isMasked = uiState.maskSensitiveResults &&
                                    item.isSensitiveType() &&
                                    item.id !in revealedSensitiveIds

                                val dismissState = rememberSwipeToDismissBoxState(
                                    confirmValueChange = { value ->
                                        if (value == SwipeToDismissBoxValue.EndToStart) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            if (uiState.confirmBeforeDelete) {
                                                pendingDeleteId = item.id
                                                false
                                            } else {
                                                viewModel.deleteItem(item.id)
                                                showUndoSnackbar("Scan removed")
                                                true
                                            }
                                        } else {
                                            false
                                        }
                                    }
                                )

                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = false,
                                    enableDismissFromEndToStart = !uiState.isSelectionMode,
                                    backgroundContent = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(if (isCompact) 14.dp else 20.dp))
                                                .background(MaterialTheme.colorScheme.errorContainer)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Icon(
                                                imageVector = QRLensIcons.DeleteOutline,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                ) {
                                    HistoryItemCard(
                                        item = item,
                                        isSelected = isSelected,
                                        isExpanded = isExpanded,
                                        isCompact = isCompact,
                                        isMasked = isMasked,
                                        selectionMode = uiState.isSelectionMode,
                                        onToggleMaskReveal = {
                                            revealedSensitiveIds = if (item.id in revealedSensitiveIds) {
                                                revealedSensitiveIds - item.id
                                            } else {
                                                revealedSensitiveIds + item.id
                                            }
                                        },
                                        onClick = {
                                            if (uiState.isSelectionMode) {
                                                viewModel.toggleSelection(item.id)
                                            } else {
                                                onOpenRecord(item)
                                            }
                                        },
                                        onToggleExpand = {
                                            expandedRecordId = if (isExpanded) null else item.id
                                        },
                                        onLongClick = {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            viewModel.toggleSelection(item.id)
                                        },
                                        onCopyRaw = {
                                            ResultIntentDispatcher.copyToClipboard(
                                                context = context,
                                                label = "Scanned Value",
                                                value = item.rawValue,
                                                isSensitive = item.isSensitiveType()
                                            )
                                            coroutineScope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
                                        },
                                        onToggleFavorite = { viewModel.toggleFavorite(item.id, item.isFavorite) },
                                        onEditAnnotation = { onOpenAnnotationEditor(item.id) },
                                        onDelete = {
                                            if (uiState.confirmBeforeDelete) {
                                                pendingDeleteId = item.id
                                            } else {
                                                viewModel.deleteItem(item.id)
                                                showUndoSnackbar("Scan removed")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryItemCard(
    item: ScanRecordEntity,
    isSelected: Boolean,
    isExpanded: Boolean,
    isCompact: Boolean,
    isMasked: Boolean,
    selectionMode: Boolean,
    onToggleMaskReveal: () -> Unit,
    onClick: () -> Unit,
    onToggleExpand: () -> Unit,
    onLongClick: () -> Unit,
    onCopyRaw: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditAnnotation: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val dateLabel = remember(item.timestampMillis) {
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
            .format(Date(item.timestampMillis))
    }
    val displayedRaw = remember(item.rawValue, item.contentType, isMasked) {
        if (isMasked) ScanRecordEntity.maskRawValue(item.rawValue, item.contentTypeEnum()) else item.rawValue
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(if (isCompact) 14.dp else 20.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) accent else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(if (isCompact) 14.dp else 20.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("history_item_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(if (isCompact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 4.dp else 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (selectionMode) {
                        Icon(
                            imageVector = if (isSelected) QRLensIcons.CheckBox else QRLensIcons.CheckBoxOutlineBlank,
                            contentDescription = "Select item",
                            tint = accent
                        )
                    }
                    ContentTypeBadge(contentType = item.contentTypeEnum())
                    if (!isCompact) {
                        FormatChip(format = item.formatEnum(), subtype = item.subtypeEnum())
                    }
                }
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayTitle,
                        style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = displayedRaw,
                        style = MonoCodeStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (isExpanded) 5 else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (item.isSensitiveType() && (isMasked || isExpanded)) {
                        IconButton(onClick = onToggleMaskReveal) {
                            Icon(
                                imageVector = if (isMasked) QRLensIcons.Visibility else QRLensIcons.VisibilityOff,
                                contentDescription = if (isMasked) "Reveal value" else "Mask value"
                            )
                        }
                    }
                    IconButton(onClick = onToggleExpand) {
                        Icon(
                            imageVector = if (isExpanded) QRLensIcons.ExpandLess else QRLensIcons.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse details" else "Expand details"
                        )
                    }
                }
            }

            if (item.sessionName.isNotBlank() && !isCompact) {
                Text(
                    text = "Batch: ${item.sessionName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }

            if (item.isInventoryItem || item.note.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.isInventoryItem) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = accent,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = buildString {
                                    append("Qty: ${item.inventoryQuantity}")
                                    if (item.inventorySku.isNotBlank()) append(" • ${item.inventorySku}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (item.note.isNotBlank()) {
                        Text(
                            text = item.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (isExpanded) 3 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onCopyRaw) {
                            Icon(QRLensIcons.ContentCopy, contentDescription = "Copy value")
                        }
                        IconButton(onClick = onEditAnnotation) {
                            Icon(QRLensIcons.EditNote, contentDescription = "Edit annotation")
                        }
                        IconButton(onClick = onToggleFavorite) {
                            Icon(
                                imageVector = if (item.isFavorite) QRLensIcons.Favorite else QRLensIcons.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = if (item.isFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onDelete) {
                            Icon(QRLensIcons.DeleteOutline, contentDescription = "Delete")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryFilterSheetContent(
    filter: HistoryFilterState,
    effectiveSort: HistorySortOrder,
    onSelectContentType: (ContentType?) -> Unit,
    onSelectFormat: (BarcodeFormatType?) -> Unit,
    onSelectDateRange: (HistoryDateRangeOption) -> Unit,
    onToggleFavorites: (Boolean) -> Unit,
    onToggleInventory: (Boolean) -> Unit,
    onSelectSort: (HistorySortOrder?) -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = accent,
        selectedLabelColor = onAccent
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Filter & Sort", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = onReset) { Text("Reset", color = accent) }
        }

        Text("Quick Toggles", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filter.favoritesOnly,
                onClick = { onToggleFavorites(!filter.favoritesOnly) },
                label = { Text("Favorites Only") },
                colors = chipColors
            )
            FilterChip(
                selected = filter.inventoryOnly,
                onClick = { onToggleInventory(!filter.inventoryOnly) },
                label = { Text("Inventory Items") },
                colors = chipColors
            )
        }

        Text("Date Range", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryDateRangeOption.entries.forEach { range ->
                FilterChip(
                    selected = filter.dateRange == range,
                    onClick = { onSelectDateRange(range) },
                    label = { Text(range.label) },
                    colors = chipColors
                )
            }
        }

        Text("Sort Order", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistorySortOrder.entries.forEach { order ->
                FilterChip(
                    selected = effectiveSort == order,
                    onClick = { onSelectSort(order) },
                    label = { Text(order.label) },
                    colors = chipColors
                )
            }
        }

        Text("Content Type", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filter.selectedContentType == null,
                onClick = { onSelectContentType(null) },
                label = { Text("All Types") },
                colors = chipColors
            )
            ContentType.entries.forEach { type ->
                FilterChip(
                    selected = filter.selectedContentType == type,
                    onClick = {
                        onSelectContentType(if (filter.selectedContentType == type) null else type)
                    },
                    label = { Text(type.displayName) },
                    colors = chipColors
                )
            }
        }

        Text("Barcode Format", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = filter.selectedFormat == null,
                onClick = { onSelectFormat(null) },
                label = { Text("All Formats") },
                colors = chipColors
            )
            BarcodeFormatType.selectableFormats.forEach { fmt ->
                FilterChip(
                    selected = filter.selectedFormat == fmt,
                    onClick = {
                        onSelectFormat(if (filter.selectedFormat == fmt) null else fmt)
                    },
                    label = { Text(fmt.displayName) },
                    colors = chipColors
                )
            }
        }

        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(top = 4.dp)
        ) {
            Text("Apply Filters", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun HistoryStatsSheetContent(
    stats: HistoryStatsSnapshot,
    onClose: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .testTag("history_stats_sheet"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Scan Statistics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMetricTile(label = "Total Scans", value = stats.totalScans.toString(), modifier = Modifier.weight(1f))
            StatMetricTile(label = "2D / QR", value = stats.qrAnd2DCount.toString(), modifier = Modifier.weight(1f))
            StatMetricTile(label = "1D Barcodes", value = stats.barcode1DCount.toString(), modifier = Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatMetricTile(label = "Favorites", value = stats.favoriteCount.toString(), modifier = Modifier.weight(1f))
            StatMetricTile(label = "Inventory", value = stats.inventoryCount.toString(), modifier = Modifier.weight(1f))
            StatMetricTile(
                label = "Avg Latency",
                value = if (stats.avgLatencyMs > 0L) "${stats.avgLatencyMs}ms" else "—",
                modifier = Modifier.weight(1f)
            )
        }

        if (stats.topContentTypes.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TOP CONTENT TYPES",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    stats.topContentTypes.forEach { (type, count) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(type.displayName, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onClose,
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = onAccent),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
