package com.qrlens.dip.history

import android.content.Context
import android.net.Uri
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.generator.DesignPresetEntity
import com.qrlens.dip.generator.GeneratedCodeEntity
import com.qrlens.dip.generator.GeneratedCodeRepository
import com.qrlens.dip.search.SearchEngineEntity
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.settings.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupRestoreSummary(
    val scansImported: Int,
    val sessionsImported: Int,
    val generatedCodesImported: Int,
    val presetsImported: Int,
    val mergedDuplicatesSkipped: Int = 0
)

class HistoryBackupManager(
    private val sqliteHelper: QRLensSqliteHelper,
    private val historyRepository: HistoryRepository,
    private val generatedCodeRepository: GeneratedCodeRepository,
    private val searchEngineRepository: SearchEngineRepository,
    private val settingsRepository: SettingsRepository
) {

    fun buildHistoryRecordsJson(records: List<ScanRecordEntity>): String {
        val array = JSONArray()
        for (r in records) {
            array.put(scanToJson(r))
        }
        return JSONObject().apply {
            put("format", "QRLensHistoryExport")
            put("schemaVersion", 3)
            put("exportedAtMillis", System.currentTimeMillis())
            put("count", records.size)
            put("records", array)
        }.toString(2)
    }

    fun buildFullBackupJson(): String {
        val scans = sqliteHelper.queryAllScans()
        val sessions = sqliteHelper.queryBatchSessions()
        val generated = sqliteHelper.queryGeneratedCodes(limit = 500)
        val presets = sqliteHelper.queryDesignPresets()
        val engines = sqliteHelper.queryAllSearchEngines()

        return JSONObject().apply {
            put("format", BACKUP_FORMAT_TAG)
            put("schemaVersion", 3)
            put("exportedAtMillis", System.currentTimeMillis())
            put("scanRecords", JSONArray().apply { scans.forEach { put(scanToJson(it)) } })
            put("batchSessions", JSONArray().apply { sessions.forEach { put(sessionToJson(it)) } })
            put("generatedCodes", JSONArray().apply { generated.forEach { put(generatedToJson(it)) } })
            put("designPresets", JSONArray().apply { presets.forEach { put(presetToJson(it)) } })
            put("searchEngines", JSONArray().apply { engines.forEach { put(engineToJson(it)) } })
            put("preferences", settingsRepository.exportToJson())
        }.toString(2)
    }

    suspend fun writeBackupToUri(context: Context, uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildFullBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file.")
            sqliteHelper.countScans()
        }
    }

    suspend fun readJsonFromUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read backup file.")
        }
    }

    suspend fun restoreFullBackup(rawJson: String): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val root = validateBackupRoot(rawJson)
            val scans = parseScans(root.optJSONArray("scanRecords") ?: root.optJSONArray("records"))
            val sessions = parseSessions(root.optJSONArray("batchSessions"))
            val generated = parseGenerated(root.optJSONArray("generatedCodes"))
            val presets = parsePresets(root.optJSONArray("designPresets"))
            val engines = parseEngines(root.optJSONArray("searchEngines"))

            sqliteHelper.deleteAllScans()
            sqliteHelper.deleteAllBatchSessions()
            sqliteHelper.deleteAllGeneratedCodes()
            sqliteHelper.deleteAllDesignPresets()

            sessions.forEach { sqliteHelper.insertBatchSession(it.copy(id = 0L)) }
            sqliteHelper.insertScansBatch(scans.map { it.copy(id = 0L) })
            generated.forEach { sqliteHelper.insertGeneratedCode(it.copy(id = 0L)) }
            presets.forEach { sqliteHelper.insertDesignPreset(it.copy(id = 0L)) }
            if (engines.isNotEmpty()) {
                sqliteHelper.deleteCustomSearchEngines()
                val existingNames = sqliteHelper.queryAllSearchEngines().map { it.name }.toSet()
                val newEngines = engines.filter { it.name !in existingNames }.map { it.copy(id = 0L) }
                if (newEngines.isNotEmpty()) {
                    sqliteHelper.insertSearchEnginesBatch(newEngines)
                }
            }
            root.optJSONObject("preferences")?.let { prefsObj ->
                settingsRepository.importFromJson(prefsObj)
            }

            historyRepository.refreshFromDb()
            generatedCodeRepository.refreshFromDb()
            searchEngineRepository.refreshFromDb()

            BackupRestoreSummary(
                scansImported = scans.size,
                sessionsImported = sessions.size,
                generatedCodesImported = generated.size,
                presetsImported = presets.size
            )
        }
    }

    suspend fun mergeImportBackup(rawJson: String): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val root = validateBackupRoot(rawJson)
            val scans = parseScans(root.optJSONArray("scanRecords") ?: root.optJSONArray("records"))
            val sessions = parseSessions(root.optJSONArray("batchSessions"))
            val generated = parseGenerated(root.optJSONArray("generatedCodes"))
            val presets = parsePresets(root.optJSONArray("designPresets"))

            val existingKeys = sqliteHelper.queryAllScans()
                .map { Triple(it.rawValue, it.barcodeFormat, it.timestampMillis) }
                .toHashSet()
            val existingSessionNames = sqliteHelper.queryBatchSessions()
                .map { it.name to it.createdMillis }
                .toHashSet()
            val existingPresetNames = sqliteHelper.queryDesignPresets()
                .map { it.name }
                .toHashSet()
            val existingGenKeys = sqliteHelper.queryGeneratedCodes(limit = 500)
                .map { Triple(it.payload, it.barcodeFormat, it.timestampMillis) }
                .toHashSet()

            val scansToInsert = mutableListOf<ScanRecordEntity>()
            var skipped = 0
            for (s in scans) {
                val key = Triple(s.rawValue, s.barcodeFormat, s.timestampMillis)
                if (key in existingKeys) {
                    skipped++
                } else {
                    existingKeys.add(key)
                    scansToInsert.add(s.copy(id = 0L))
                }
            }
            if (scansToInsert.isNotEmpty()) {
                sqliteHelper.insertScansBatch(scansToInsert)
            }

            var sessionsAdded = 0
            sessions.forEach { session ->
                if ((session.name to session.createdMillis) !in existingSessionNames) {
                    sqliteHelper.insertBatchSession(session.copy(id = 0L))
                    sessionsAdded++
                }
            }

            var genAdded = 0
            generated.forEach { code ->
                if (Triple(code.payload, code.barcodeFormat, code.timestampMillis) !in existingGenKeys) {
                    sqliteHelper.insertGeneratedCode(code.copy(id = 0L))
                    genAdded++
                }
            }

            var presetsAdded = 0
            presets.forEach { preset ->
                if (preset.name !in existingPresetNames) {
                    sqliteHelper.insertDesignPreset(preset.copy(id = 0L))
                    presetsAdded++
                }
            }

            historyRepository.refreshFromDb()
            generatedCodeRepository.refreshFromDb()

            BackupRestoreSummary(
                scansImported = scansToInsert.size,
                sessionsImported = sessionsAdded,
                generatedCodesImported = genAdded,
                presetsImported = presetsAdded,
                mergedDuplicatesSkipped = skipped
            )
        }
    }

    private fun validateBackupRoot(rawJson: String): JSONObject {
        val root = JSONObject(rawJson)
        val format = root.optString("format", "")
        require(format == BACKUP_FORMAT_TAG || format == "QRLensHistoryExport" || root.has("scanRecords")) {
            "Unrecognized backup file format."
        }
        val schemaVersion = root.optInt("schemaVersion", 3)
        require(schemaVersion in 1..3) { "Unsupported backup schema version: $schemaVersion" }
        return root
    }

    private fun scanToJson(r: ScanRecordEntity): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("rawValue", r.rawValue)
        put("displayTitle", r.displayTitle)
        put("barcodeFormat", r.barcodeFormat)
        put("semanticSubtype", r.semanticSubtype)
        put("contentType", r.contentType)
        put("timestampMillis", r.timestampMillis)
        put("isFavorite", r.isFavorite)
        put("note", r.note)
        put("isInventoryItem", r.isInventoryItem)
        put("inventoryQuantity", r.inventoryQuantity)
        put("inventorySku", r.inventorySku)
        put("inventoryCategory", r.inventoryCategory)
        put("productDescription", r.productDescription)
        put("sessionId", r.sessionId)
        put("sessionName", r.sessionName)
    }

    private fun parseScans(arr: JSONArray?): List<ScanRecordEntity> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val raw = obj.optString("rawValue", "")
                if (raw.isEmpty()) continue
                add(
                    ScanRecordEntity(
                        id = obj.optLong("id", 0L),
                        rawValue = raw,
                        displayTitle = obj.optString("displayTitle", raw.take(40)),
                        barcodeFormat = obj.optString("barcodeFormat", "QR_CODE"),
                        semanticSubtype = obj.optString("semanticSubtype", "NONE"),
                        contentType = obj.optString("contentType", "TEXT"),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                        isFavorite = obj.optBoolean("isFavorite", false),
                        note = obj.optString("note", ""),
                        isInventoryItem = obj.optBoolean("isInventoryItem", false),
                        inventoryQuantity = obj.optInt("inventoryQuantity", 1),
                        inventorySku = obj.optString("inventorySku", ""),
                        inventoryCategory = obj.optString("inventoryCategory", ""),
                        productDescription = obj.optString("productDescription", ""),
                        sessionId = obj.optLong("sessionId", 0L),
                        sessionName = obj.optString("sessionName", "")
                    )
                )
            }
        }
    }

    private fun sessionToJson(s: BatchSessionEntity): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("name", s.name)
        put("createdMillis", s.createdMillis)
        put("notes", s.notes)
    }

    private fun parseSessions(arr: JSONArray?): List<BatchSessionEntity> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    BatchSessionEntity(
                        id = obj.optLong("id", 0L),
                        name = obj.optString("name", "Batch Session"),
                        createdMillis = obj.optLong("createdMillis", System.currentTimeMillis()),
                        notes = obj.optString("notes", "")
                    )
                )
            }
        }
    }

    private fun generatedToJson(g: GeneratedCodeEntity): JSONObject = JSONObject().apply {
        put("payload", g.payload)
        put("title", g.title)
        put("generatorType", g.generatorType)
        put("barcodeFormat", g.barcodeFormat)
        put("foregroundArgb", g.foregroundArgb)
        put("backgroundArgb", g.backgroundArgb)
        if (g.gradientEndArgb != null) put("gradientEndArgb", g.gradientEndArgb)
        put("errorCorrection", g.errorCorrection)
        put("moduleShape", g.moduleShape)
        put("finderShape", g.finderShape)
        put("transparentBg", g.transparentBg)
        put("frameLabel", g.frameLabel)
        put("timestampMillis", g.timestampMillis)
    }

    private fun parseGenerated(arr: JSONArray?): List<GeneratedCodeEntity> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val payload = obj.optString("payload", "")
                if (payload.isEmpty()) continue
                add(
                    GeneratedCodeEntity(
                        payload = payload,
                        title = obj.optString("title", "QR Code"),
                        generatorType = obj.optString("generatorType", "TEXT"),
                        barcodeFormat = obj.optString("barcodeFormat", "QR_CODE"),
                        foregroundArgb = obj.optInt("foregroundArgb", android.graphics.Color.BLACK),
                        backgroundArgb = obj.optInt("backgroundArgb", android.graphics.Color.WHITE),
                        gradientEndArgb = if (obj.has("gradientEndArgb")) obj.optInt("gradientEndArgb") else null,
                        errorCorrection = obj.optString("errorCorrection", "MEDIUM"),
                        moduleShape = obj.optString("moduleShape", "SQUARE"),
                        finderShape = obj.optString("finderShape", "SQUARE"),
                        transparentBg = obj.optBoolean("transparentBg", false),
                        frameLabel = obj.optString("frameLabel", ""),
                        timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun presetToJson(p: DesignPresetEntity): JSONObject = JSONObject().apply {
        put("name", p.name)
        put("foregroundArgb", p.foregroundArgb)
        put("backgroundArgb", p.backgroundArgb)
        if (p.gradientEndArgb != null) put("gradientEndArgb", p.gradientEndArgb)
        put("errorCorrection", p.errorCorrection)
        put("moduleShape", p.moduleShape)
        put("finderShape", p.finderShape)
        put("transparentBg", p.transparentBg)
        put("frameLabel", p.frameLabel)
        put("createdMillis", p.createdMillis)
    }

    private fun parsePresets(arr: JSONArray?): List<DesignPresetEntity> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "")
                if (name.isEmpty()) continue
                add(
                    DesignPresetEntity(
                        name = name,
                        foregroundArgb = obj.optInt("foregroundArgb", android.graphics.Color.BLACK),
                        backgroundArgb = obj.optInt("backgroundArgb", android.graphics.Color.WHITE),
                        gradientEndArgb = if (obj.has("gradientEndArgb")) obj.optInt("gradientEndArgb") else null,
                        errorCorrection = obj.optString("errorCorrection", "MEDIUM"),
                        moduleShape = obj.optString("moduleShape", "SQUARE"),
                        finderShape = obj.optString("finderShape", "SQUARE"),
                        transparentBg = obj.optBoolean("transparentBg", false),
                        frameLabel = obj.optString("frameLabel", ""),
                        createdMillis = obj.optLong("createdMillis", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun engineToJson(e: SearchEngineEntity): JSONObject = JSONObject().apply {
        put("name", e.name)
        put("urlTemplate", e.urlTemplate)
        put("isDefault", e.isDefault)
        put("isCustom", e.isCustom)
    }

    private fun parseEngines(arr: JSONArray?): List<SearchEngineEntity> {
        if (arr == null) return emptyList()
        return buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "")
                val tpl = obj.optString("urlTemplate", "")
                if (name.isEmpty() || tpl.isEmpty()) continue
                add(
                    SearchEngineEntity(
                        name = name,
                        urlTemplate = tpl,
                        isDefault = obj.optBoolean("isDefault", false),
                        isCustom = obj.optBoolean("isCustom", true)
                    )
                )
            }
        }
    }

    companion object {
        const val BACKUP_FORMAT_TAG = "QRLensBackup"
    }
}
