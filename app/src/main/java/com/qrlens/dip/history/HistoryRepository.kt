package com.qrlens.dip.history

import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.data.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class HistoryRepository(
    private val sqliteHelper: QRLensSqliteHelper
) {
    private val _allScans = MutableStateFlow(sqliteHelper.queryAllScans())
    val allScans: Flow<List<ScanRecordEntity>> = _allScans.asStateFlow()

    private val _batchSessions = MutableStateFlow(sqliteHelper.queryBatchSessions())
    val batchSessions: Flow<List<BatchSessionEntity>> = _batchSessions.asStateFlow()

    fun observeScan(id: Long): Flow<ScanRecordEntity?> =
        _allScans.map { list -> list.firstOrNull { it.id == id } }

    suspend fun getScan(id: Long): ScanRecordEntity? = withContext(Dispatchers.IO) {
        sqliteHelper.getScanById(id)
    }

    suspend fun getScansPage(limit: Int, offset: Int): List<ScanRecordEntity> = withContext(Dispatchers.IO) {
        sqliteHelper.queryScansPage(limit = limit, offset = offset)
    }

    suspend fun recordScan(
        rawValue: String,
        format: BarcodeFormatType,
        timestampMillis: Long = System.currentTimeMillis(),
        sessionId: Long = 0L,
        sessionName: String = "",
        note: String = "",
        scanAngleDeg: Int = 0,
        confidenceScore: Float = 1.0f,
        scanLatencyMs: Long = 0L
    ): Long = withContext(Dispatchers.IO) {
        val parsed = BarcodeContentParser.parse(rawValue, format)
        val entity = ScanRecordEntity(
            rawValue = rawValue,
            displayTitle = parsed.payload.summaryTitle(),
            barcodeFormat = format.name,
            semanticSubtype = parsed.semanticSubtype.name,
            contentType = parsed.payload.contentType.name,
            timestampMillis = timestampMillis,
            note = note,
            sessionId = sessionId,
            sessionName = sessionName,
            scanAngleDeg = scanAngleDeg,
            confidenceScore = confidenceScore,
            scanLatencyMs = scanLatencyMs
        )
        val newId = sqliteHelper.insertOrReplaceScan(entity)
        refreshCacheLocked()
        newId
    }

    suspend fun insertRecord(record: ScanRecordEntity): Long = withContext(Dispatchers.IO) {
        val id = sqliteHelper.insertOrReplaceScan(record)
        refreshCacheLocked()
        id
    }

    suspend fun insertBatch(records: List<ScanRecordEntity>): List<Long> = withContext(Dispatchers.IO) {
        val ids = sqliteHelper.insertScansBatch(records)
        refreshCacheLocked()
        ids
    }

    suspend fun createBatchSession(name: String, notes: String = ""): Long = withContext(Dispatchers.IO) {
        val session = BatchSessionEntity(
            name = name.trim().ifBlank { "Batch Session" },
            createdMillis = System.currentTimeMillis(),
            notes = notes.trim()
        )
        val id = sqliteHelper.insertBatchSession(session)
        _batchSessions.value = sqliteHelper.queryBatchSessions()
        id
    }

    suspend fun updateBatchSession(id: Long, name: String, notes: String) = withContext(Dispatchers.IO) {
        sqliteHelper.updateBatchSession(id, name.trim().ifBlank { "Batch Session" }, notes.trim())
        _batchSessions.value = sqliteHelper.queryBatchSessions()
    }

    suspend fun enforceRetentionAndLimit(retentionDays: Int, maxItems: Int): Int = withContext(Dispatchers.IO) {
        val expired = sqliteHelper.pruneExpiredScans(retentionDays)
        val trimmed = sqliteHelper.enforceMaxScanCount(maxItems)
        if (expired > 0 || trimmed > 0) {
            refreshCacheLocked()
        }
        expired + trimmed
    }

    suspend fun setFavorite(id: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        sqliteHelper.setFavorite(id, isFavorite)
        refreshCacheLocked()
    }

    suspend fun updateAnnotationAndInventory(
        id: Long,
        note: String,
        isInventoryItem: Boolean,
        quantity: Int,
        sku: String,
        category: String,
        productDescription: String
    ) = withContext(Dispatchers.IO) {
        sqliteHelper.updateAnnotationAndInventory(
            id = id,
            note = note.trim(),
            isInventoryItem = isInventoryItem,
            quantity = quantity.coerceAtLeast(0),
            sku = sku.trim(),
            category = category.trim(),
            productDescription = productDescription.trim()
        )
        refreshCacheLocked()
    }

    suspend fun updateScanContent(
        id: Long,
        newRawValue: String,
        format: BarcodeFormatType
    ) = withContext(Dispatchers.IO) {
        val parsed = BarcodeContentParser.parse(newRawValue, format)
        sqliteHelper.updateScanContent(
            id = id,
            rawValue = newRawValue,
            displayTitle = parsed.payload.summaryTitle(),
            contentType = parsed.payload.contentType.name,
            semanticSubtype = parsed.semanticSubtype.name
        )
        refreshCacheLocked()
    }

    suspend fun deleteById(id: Long) = withContext(Dispatchers.IO) {
        sqliteHelper.deleteScanById(id)
        refreshCacheLocked()
    }

    suspend fun deleteByIds(ids: List<Long>) = withContext(Dispatchers.IO) {
        if (ids.isNotEmpty()) {
            sqliteHelper.deleteScansByIds(ids)
            refreshCacheLocked()
        }
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        sqliteHelper.deleteAllScans()
        refreshCacheLocked()
    }

    suspend fun clearBatchSessions() = withContext(Dispatchers.IO) {
        sqliteHelper.deleteAllBatchSessions()
        _batchSessions.value = emptyList()
    }

    suspend fun refreshFromDb() = withContext(Dispatchers.IO) {
        refreshCacheLocked()
        _batchSessions.value = sqliteHelper.queryBatchSessions()
    }

    suspend fun measureStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        sqliteHelper.measureStorageStats()
    }

    suspend fun clearTempCacheAndCompact(): Long = withContext(Dispatchers.IO) {
        val cleared = sqliteHelper.clearTempCacheFiles()
        sqliteHelper.compactDatabase()
        refreshCacheLocked()
        cleared
    }

    private fun refreshCacheLocked() {
        _allScans.value = sqliteHelper.queryAllScans()
    }
}
