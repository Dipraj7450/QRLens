package com.qrlens.dip.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.settings.HistoryDensityOption
import com.qrlens.dip.settings.HistoryExportFormatOption
import com.qrlens.dip.settings.HistoryGroupingOption
import com.qrlens.dip.settings.HistorySortOrder
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.UserPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

enum class HistoryDateRangeOption(val label: String) {
    ALL_DATES("All Dates"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days")
}

data class HistoryStatsSnapshot(
    val totalScans: Int = 0,
    val qrAnd2DCount: Int = 0,
    val barcode1DCount: Int = 0,
    val favoriteCount: Int = 0,
    val inventoryCount: Int = 0,
    val avgLatencyMs: Long = 0L,
    val topContentTypes: List<Pair<ContentType, Int>> = emptyList()
)

data class HistoryFilterState(
    val searchQuery: String = "",
    val selectedContentType: ContentType? = null,
    val selectedFormat: BarcodeFormatType? = null,
    val dateRange: HistoryDateRangeOption = HistoryDateRangeOption.ALL_DATES,
    val favoritesOnly: Boolean = false,
    val inventoryOnly: Boolean = false,
    val sortOrderOverride: HistorySortOrder? = null
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            selectedContentType,
            selectedFormat,
            if (dateRange != HistoryDateRangeOption.ALL_DATES) dateRange else null,
            if (favoritesOnly) true else null,
            if (inventoryOnly) true else null
        ).size
}

data class HistoryGroupSection(
    val header: String,
    val items: List<ScanRecordEntity>
)

data class HistoryUiState(
    val allCount: Int = 0,
    val items: List<ScanRecordEntity> = emptyList(),
    val sections: List<HistoryGroupSection> = emptyList(),
    val filter: HistoryFilterState = HistoryFilterState(),
    val stats: HistoryStatsSnapshot = HistoryStatsSnapshot(),
    val effectiveSortOrder: HistorySortOrder = HistorySortOrder.NEWEST_FIRST,
    val grouping: HistoryGroupingOption = HistoryGroupingOption.NONE,
    val density: HistoryDensityOption = HistoryDensityOption.COMFORTABLE,
    val defaultExportFormat: HistoryExportFormatOption = HistoryExportFormatOption.CSV,
    val selectedIds: Set<Long> = emptySet(),
    val isSelectionMode: Boolean = false,
    val confirmBeforeDelete: Boolean = true,
    val deletionProtectionThreshold: Int = 5,
    val maskSensitiveResults: Boolean = false,
    val exportPrivacyWarning: Boolean = true,
    val appLockEnabled: Boolean = false,
    val canUndoDelete: Boolean = false
)

class HistoryViewModel(
    private val historyRepository: HistoryRepository,
    settingsRepository: SettingsRepository
) : ViewModel() {

    private val filterState = MutableStateFlow(HistoryFilterState())
    private val selectedIdsState = MutableStateFlow<Set<Long>>(emptySet())
    private val lastDeletedState = MutableStateFlow<List<ScanRecordEntity>>(emptyList())

    val uiState: StateFlow<HistoryUiState> = combine(
        historyRepository.allScans,
        filterState,
        selectedIdsState,
        settingsRepository.preferences,
        lastDeletedState
    ) { allItems: List<ScanRecordEntity>, filter: HistoryFilterState, selected: Set<Long>, prefs: UserPreferences, lastDeleted: List<ScanRecordEntity> ->
        val sort = filter.sortOrderOverride ?: prefs.defaultSortOrder
        val query = filter.searchQuery.trim().lowercase()
        val nowMillis = System.currentTimeMillis()
        val minTimestamp = when (filter.dateRange) {
            HistoryDateRangeOption.ALL_DATES -> Long.MIN_VALUE
            HistoryDateRangeOption.TODAY -> {
                Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
            }
            HistoryDateRangeOption.LAST_7_DAYS -> nowMillis - 7L * 86_400_000L
            HistoryDateRangeOption.LAST_30_DAYS -> nowMillis - 30L * 86_400_000L
        }

        val filtered = allItems.filter { item ->
            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                item.rawValue.lowercase().contains(query) ||
                    item.displayTitle.lowercase().contains(query) ||
                    item.note.lowercase().contains(query) ||
                    item.inventorySku.lowercase().contains(query) ||
                    item.inventoryCategory.lowercase().contains(query) ||
                    item.productDescription.lowercase().contains(query) ||
                    item.sessionName.lowercase().contains(query)
            }
            val matchesType = filter.selectedContentType == null ||
                item.contentTypeEnum() == filter.selectedContentType
            val matchesFormat = filter.selectedFormat == null ||
                item.formatEnum() == filter.selectedFormat
            val matchesDate = item.timestampMillis >= minTimestamp
            val matchesFav = !filter.favoritesOnly || item.isFavorite
            val matchesInv = !filter.inventoryOnly || item.isInventoryItem

            matchesQuery && matchesType && matchesFormat && matchesDate && matchesFav && matchesInv
        }

        val sorted = when (sort) {
            HistorySortOrder.NEWEST_FIRST -> filtered.sortedByDescending { it.timestampMillis }
            HistorySortOrder.OLDEST_FIRST -> filtered.sortedBy { it.timestampMillis }
            HistorySortOrder.TITLE_AZ -> filtered.sortedBy { it.displayTitle.lowercase() }
        }

        val sections = buildSections(sorted, prefs.historyGrouping)
        val validSelected = selected.intersect(allItems.map { it.id }.toSet())
        val stats = buildStats(allItems)

        HistoryUiState(
            allCount = allItems.size,
            items = sorted,
            sections = sections,
            filter = filter,
            stats = stats,
            effectiveSortOrder = sort,
            grouping = prefs.historyGrouping,
            density = prefs.historyDensity,
            defaultExportFormat = prefs.defaultHistoryExportFormat,
            selectedIds = validSelected,
            isSelectionMode = validSelected.isNotEmpty(),
            confirmBeforeDelete = prefs.confirmBeforeDelete,
            deletionProtectionThreshold = prefs.deletionProtectionThreshold,
            maskSensitiveResults = prefs.maskSensitiveResults,
            exportPrivacyWarning = prefs.exportPrivacyWarning,
            appLockEnabled = prefs.appLockEnabled,
            canUndoDelete = lastDeleted.isNotEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState()
    )

    private fun buildStats(allItems: List<ScanRecordEntity>): HistoryStatsSnapshot {
        if (allItems.isEmpty()) return HistoryStatsSnapshot()
        var qr2d = 0
        var linear1d = 0
        var favs = 0
        var inv = 0
        var latencySum = 0L
        var latencyCount = 0
        val typeCounts = linkedMapOf<ContentType, Int>()
        for (item in allItems) {
            if (item.formatEnum().is2D) qr2d++ else linear1d++
            if (item.isFavorite) favs++
            if (item.isInventoryItem) inv++
            if (item.scanLatencyMs > 0L) {
                latencySum += item.scanLatencyMs
                latencyCount++
            }
            val ct = item.contentTypeEnum()
            typeCounts[ct] = (typeCounts[ct] ?: 0) + 1
        }
        return HistoryStatsSnapshot(
            totalScans = allItems.size,
            qrAnd2DCount = qr2d,
            barcode1DCount = linear1d,
            favoriteCount = favs,
            inventoryCount = inv,
            avgLatencyMs = if (latencyCount > 0) latencySum / latencyCount else 0L,
            topContentTypes = typeCounts.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { it.key to it.value }
        )
    }

    private fun buildSections(
        items: List<ScanRecordEntity>,
        grouping: HistoryGroupingOption
    ): List<HistoryGroupSection> {
        if (items.isEmpty()) return emptyList()
        if (grouping == HistoryGroupingOption.NONE) {
            return listOf(HistoryGroupSection(header = "", items = items))
        }
        return when (grouping) {
            HistoryGroupingOption.DATE -> {
                val nowCal = Calendar.getInstance()
                val todayYear = nowCal.get(Calendar.YEAR)
                val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)
                val yestCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                val yestYear = yestCal.get(Calendar.YEAR)
                val yestDay = yestCal.get(Calendar.DAY_OF_YEAR)
                val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
                items.groupBy { rec ->
                    val c = Calendar.getInstance().apply { timeInMillis = rec.timestampMillis }
                    val y = c.get(Calendar.YEAR)
                    val d = c.get(Calendar.DAY_OF_YEAR)
                    when {
                        y == todayYear && d == todayDay -> "Today"
                        y == yestYear && d == yestDay -> "Yesterday"
                        else -> df.format(Date(rec.timestampMillis))
                    }
                }.map { (k, v) -> HistoryGroupSection(header = "$k (${v.size})", items = v) }
            }
            HistoryGroupingOption.CONTENT_TYPE -> {
                items.groupBy { it.contentTypeEnum().displayName }
                    .map { (k, v) -> HistoryGroupSection(header = "$k (${v.size})", items = v) }
            }
            HistoryGroupingOption.SESSION -> {
                items.groupBy { it.sessionName.ifBlank { "Single Scans" } }
                    .map { (k, v) -> HistoryGroupSection(header = "$k (${v.size})", items = v) }
            }
            HistoryGroupingOption.NONE -> listOf(HistoryGroupSection("", items))
        }
    }

    fun setSearchQuery(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun setContentTypeFilter(type: ContentType?) {
        filterState.update { it.copy(selectedContentType = type) }
    }

    fun setFormatFilter(format: BarcodeFormatType?) {
        filterState.update { it.copy(selectedFormat = format) }
    }

    fun setDateRangeFilter(range: HistoryDateRangeOption) {
        filterState.update { it.copy(dateRange = range) }
    }

    fun setFavoritesOnly(only: Boolean) {
        filterState.update { it.copy(favoritesOnly = only) }
    }

    fun setInventoryOnly(only: Boolean) {
        filterState.update { it.copy(inventoryOnly = only) }
    }

    fun setSortOrder(order: HistorySortOrder?) {
        filterState.update { it.copy(sortOrderOverride = order) }
    }

    fun resetFilters() {
        filterState.update { HistoryFilterState(searchQuery = it.searchQuery) }
    }

    fun toggleFavorite(id: Long, currentFavorite: Boolean) {
        viewModelScope.launch {
            historyRepository.setFavorite(id, !currentFavorite)
        }
    }

    fun toggleSelection(id: Long) {
        selectedIdsState.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllVisible() {
        val visibleIds = uiState.value.items.map { it.id }.toSet()
        selectedIdsState.value = visibleIds
    }

    fun clearSelection() {
        selectedIdsState.value = emptySet()
    }

    fun deleteItem(id: Long) {
        viewModelScope.launch {
            val target = historyRepository.getScan(id)
            if (target != null) {
                lastDeletedState.value = listOf(target)
            }
            historyRepository.deleteById(id)
            selectedIdsState.update { it - id }
        }
    }

    fun deleteSelected() {
        val ids = selectedIdsState.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val all = historyRepository.allScans.first()
            val deleted = all.filter { it.id in ids }
            if (deleted.isNotEmpty()) {
                lastDeletedState.value = deleted
            }
            historyRepository.deleteByIds(ids)
            selectedIdsState.value = emptySet()
        }
    }

    fun clearNonFavorites() {
        viewModelScope.launch {
            val all = historyRepository.allScans.first()
            val targets = all.filter { !it.isFavorite }
            if (targets.isEmpty()) return@launch
            lastDeletedState.value = targets
            historyRepository.deleteByIds(targets.map { it.id })
            selectedIdsState.update { it - targets.map { r -> r.id }.toSet() }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            val all = historyRepository.allScans.first()
            if (all.isNotEmpty()) {
                lastDeletedState.value = all
            }
            historyRepository.clearAll()
            selectedIdsState.value = emptySet()
        }
    }

    fun restoreLastDeleted() {
        val toRestore = lastDeletedState.value
        if (toRestore.isEmpty()) return
        lastDeletedState.value = emptyList()
        viewModelScope.launch {
            historyRepository.insertBatch(toRestore.map { it.copy(id = 0L) })
        }
    }

    suspend fun getScanById(id: Long): ScanRecordEntity? = historyRepository.getScan(id)

    class Factory(
        private val historyRepository: HistoryRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HistoryViewModel(historyRepository, settingsRepository) as T
    }
}
