package com.qrlens.dip.generator

import com.qrlens.dip.data.QRLensSqliteHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class GeneratedCodeRepository(
    private val sqliteHelper: QRLensSqliteHelper
) {
    private val _generatedCodes = MutableStateFlow(sqliteHelper.queryGeneratedCodes())
    val generatedCodes: Flow<List<GeneratedCodeEntity>> = _generatedCodes.asStateFlow()

    private val _designPresets = MutableStateFlow(sqliteHelper.queryDesignPresets())
    val designPresets: Flow<List<DesignPresetEntity>> = _designPresets.asStateFlow()

    suspend fun saveGeneratedCode(code: GeneratedCodeEntity): Long = withContext(Dispatchers.IO) {
        val id = sqliteHelper.insertGeneratedCode(code)
        _generatedCodes.value = sqliteHelper.queryGeneratedCodes()
        id
    }

    suspend fun deleteGeneratedCode(id: Long) = withContext(Dispatchers.IO) {
        sqliteHelper.deleteGeneratedCodeById(id)
        _generatedCodes.value = sqliteHelper.queryGeneratedCodes()
    }

    suspend fun saveDesignPreset(preset: DesignPresetEntity): Long = withContext(Dispatchers.IO) {
        val id = sqliteHelper.insertDesignPreset(preset)
        _designPresets.value = sqliteHelper.queryDesignPresets()
        id
    }

    suspend fun deleteDesignPreset(id: Long) = withContext(Dispatchers.IO) {
        sqliteHelper.deleteDesignPresetById(id)
        _designPresets.value = sqliteHelper.queryDesignPresets()
    }

    suspend fun clearAllGeneratedCodes() = withContext(Dispatchers.IO) {
        sqliteHelper.deleteAllGeneratedCodes()
        _generatedCodes.value = emptyList()
    }

    suspend fun clearAllDesignPresets() = withContext(Dispatchers.IO) {
        sqliteHelper.deleteAllDesignPresets()
        _designPresets.value = emptyList()
    }

    suspend fun refreshFromDb() = withContext(Dispatchers.IO) {
        _generatedCodes.value = sqliteHelper.queryGeneratedCodes()
        _designPresets.value = sqliteHelper.queryDesignPresets()
    }
}
