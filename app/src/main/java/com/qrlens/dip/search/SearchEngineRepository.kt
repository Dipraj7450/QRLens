package com.qrlens.dip.search

import com.qrlens.dip.data.QRLensSqliteHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SearchEngineRepository(
    private val sqliteHelper: QRLensSqliteHelper
) {
    private val _searchEngines = MutableStateFlow(sqliteHelper.queryAllSearchEngines())
    val searchEngines: Flow<List<SearchEngineEntity>> = _searchEngines.asStateFlow()
    val defaultSearchEngine: Flow<SearchEngineEntity?> =
        _searchEngines.map { list -> list.firstOrNull { it.isDefault } ?: list.firstOrNull() }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (sqliteHelper.countSearchEngines() == 0) {
            sqliteHelper.insertSearchEnginesBatch(defaultPresetEngines())
            _searchEngines.value = sqliteHelper.queryAllSearchEngines()
        }
    }

    suspend fun addOrUpdate(engine: SearchEngineEntity) = withContext(Dispatchers.IO) {
        val targetId = sqliteHelper.upsertSearchEngine(engine)
        if (engine.isDefault) {
            sqliteHelper.setDefaultSearchEngine(targetId)
        }
        _searchEngines.value = sqliteHelper.queryAllSearchEngines()
    }

    suspend fun setDefault(id: Long) = withContext(Dispatchers.IO) {
        sqliteHelper.setDefaultSearchEngine(id)
        _searchEngines.value = sqliteHelper.queryAllSearchEngines()
    }

    suspend fun delete(engine: SearchEngineEntity) = withContext(Dispatchers.IO) {
        sqliteHelper.deleteSearchEngineById(engine.id)
        if (sqliteHelper.countSearchEngines() == 0) {
            sqliteHelper.insertSearchEnginesBatch(defaultPresetEngines())
        } else if (engine.isDefault) {
            val remaining = sqliteHelper.queryAllSearchEngines()
            remaining.firstOrNull()?.let { sqliteHelper.setDefaultSearchEngine(it.id) }
        }
        _searchEngines.value = sqliteHelper.queryAllSearchEngines()
    }

    suspend fun refreshFromDb() = withContext(Dispatchers.IO) {
        if (sqliteHelper.countSearchEngines() == 0) {
            sqliteHelper.insertSearchEnginesBatch(defaultPresetEngines())
        }
        _searchEngines.value = sqliteHelper.queryAllSearchEngines()
    }

    companion object {
        fun defaultPresetEngines(): List<SearchEngineEntity> = listOf(
            SearchEngineEntity(
                name = "Google",
                urlTemplate = "https://www.google.com/search?q={barcode}",
                isDefault = true,
                isCustom = false
            ),
            SearchEngineEntity(
                name = "Open Food Facts",
                urlTemplate = "https://world.openfoodfacts.org/product/{barcode}",
                isDefault = false,
                isCustom = false
            ),
            SearchEngineEntity(
                name = "DuckDuckGo",
                urlTemplate = "https://duckduckgo.com/?q={barcode}",
                isDefault = false,
                isCustom = false
            ),
            SearchEngineEntity(
                name = "Amazon",
                urlTemplate = "https://www.amazon.com/s?k={barcode}",
                isDefault = false,
                isCustom = false
            ),
            SearchEngineEntity(
                name = "BookFinder (ISBN)",
                urlTemplate = "https://www.bookfinder.com/search/?isbn={barcode}&mode=isbn&st=sr&ac=qr",
                isDefault = false,
                isCustom = false
            )
        )
    }
}
