package com.qrlens.dip.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.qrlens.dip.generator.DesignPresetEntity
import com.qrlens.dip.generator.GeneratedCodeEntity
import com.qrlens.dip.history.BatchSessionEntity
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.search.SearchEngineEntity
import java.io.File

data class StorageStats(
    val databaseBytes: Long = 0L,
    val tempCacheBytes: Long = 0L,
    val totalRecordCount: Int = 0
)

class QRLensSqliteHelper(
    context: Context,
    databaseName: String? = DB_NAME
) : SQLiteOpenHelper(context.applicationContext, databaseName, null, DB_VERSION) {

    private val appContext = context.applicationContext
    private val dbFileName = databaseName

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        if (!db.isReadOnly) {
            db.enableWriteAheadLogging()
            db.setForeignKeyConstraintsEnabled(true)
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        createV1Tables(db)
        createV2Tables(db)
        upgradeToV3(db)
        upgradeToV4(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createV2Tables(db)
        }
        if (oldVersion < 3) {
            upgradeToV3(db)
        }
        if (oldVersion < 4) {
            upgradeToV4(db)
        }
    }

    private fun createV1Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SCAN_RECORDS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                raw_value TEXT NOT NULL,
                display_title TEXT NOT NULL,
                barcode_format TEXT NOT NULL,
                semantic_subtype TEXT NOT NULL DEFAULT 'NONE',
                content_type TEXT NOT NULL,
                timestamp_millis INTEGER NOT NULL,
                is_favorite INTEGER NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                is_inventory_item INTEGER NOT NULL DEFAULT 0,
                inventory_quantity INTEGER NOT NULL DEFAULT 1,
                inventory_sku TEXT NOT NULL DEFAULT '',
                inventory_category TEXT NOT NULL DEFAULT '',
                product_description TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_scan_records_timestamp ON $TABLE_SCAN_RECORDS(timestamp_millis DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_scan_records_favorite ON $TABLE_SCAN_RECORDS(is_favorite, timestamp_millis DESC)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_scan_records_type_format ON $TABLE_SCAN_RECORDS(content_type, barcode_format)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SEARCH_ENGINES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                url_template TEXT NOT NULL,
                is_default INTEGER NOT NULL DEFAULT 0,
                is_custom INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
    }

    private fun createV2Tables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_GENERATED_CODES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                payload TEXT NOT NULL,
                title TEXT NOT NULL,
                generator_type TEXT NOT NULL,
                barcode_format TEXT NOT NULL DEFAULT 'QR_CODE',
                fg_argb INTEGER NOT NULL,
                bg_argb INTEGER NOT NULL,
                gradient_end_argb INTEGER,
                error_correction TEXT NOT NULL DEFAULT 'MEDIUM',
                module_shape TEXT NOT NULL DEFAULT 'SQUARE',
                finder_shape TEXT NOT NULL DEFAULT 'SQUARE',
                transparent_bg INTEGER NOT NULL DEFAULT 0,
                frame_label TEXT NOT NULL DEFAULT '',
                timestamp_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_generated_codes_timestamp ON $TABLE_GENERATED_CODES(timestamp_millis DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_DESIGN_PRESETS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                fg_argb INTEGER NOT NULL,
                bg_argb INTEGER NOT NULL,
                gradient_end_argb INTEGER,
                error_correction TEXT NOT NULL DEFAULT 'MEDIUM',
                module_shape TEXT NOT NULL DEFAULT 'SQUARE',
                finder_shape TEXT NOT NULL DEFAULT 'SQUARE',
                transparent_bg INTEGER NOT NULL DEFAULT 0,
                frame_label TEXT NOT NULL DEFAULT '',
                created_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    private fun upgradeToV3(db: SQLiteDatabase) {
        val existingCols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($TABLE_SCAN_RECORDS)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
            }
        }
        if ("session_id" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_SCAN_RECORDS ADD COLUMN session_id INTEGER NOT NULL DEFAULT 0")
        }
        if ("session_name" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_SCAN_RECORDS ADD COLUMN session_name TEXT NOT NULL DEFAULT ''")
        }
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_scan_records_session ON $TABLE_SCAN_RECORDS(session_id, timestamp_millis DESC)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_BATCH_SESSIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                created_millis INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_batch_sessions_created ON $TABLE_BATCH_SESSIONS(created_millis DESC)")
    }

    private fun upgradeToV4(db: SQLiteDatabase) {
        val existingCols = mutableSetOf<String>()
        db.rawQuery("PRAGMA table_info($TABLE_SCAN_RECORDS)", null).use { cursor ->
            val nameIdx = cursor.getColumnIndex("name")
            while (cursor.moveToNext()) {
                if (nameIdx >= 0) existingCols.add(cursor.getString(nameIdx))
            }
        }
        if ("scan_angle_deg" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_SCAN_RECORDS ADD COLUMN scan_angle_deg INTEGER NOT NULL DEFAULT 0")
        }
        if ("confidence_score" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_SCAN_RECORDS ADD COLUMN confidence_score REAL NOT NULL DEFAULT 1.0")
        }
        if ("scan_latency_ms" !in existingCols) {
            db.execSQL("ALTER TABLE $TABLE_SCAN_RECORDS ADD COLUMN scan_latency_ms INTEGER NOT NULL DEFAULT 0")
        }
    }

    // ---- Scan Records ----

    fun queryAllScans(): List<ScanRecordEntity> = queryScansPage(limit = Int.MAX_VALUE, offset = 0)

    fun queryScansPage(limit: Int, offset: Int): List<ScanRecordEntity> {
        val db = readableDatabase
        val result = ArrayList<ScanRecordEntity>()
        val sql = "SELECT * FROM $TABLE_SCAN_RECORDS ORDER BY timestamp_millis DESC LIMIT ? OFFSET ?"
        db.rawQuery(sql, arrayOf(limit.toString(), offset.coerceAtLeast(0).toString())).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toScanRecord())
            }
        }
        return result
    }

    fun getScanById(id: Long): ScanRecordEntity? {
        val db = readableDatabase
        db.rawQuery("SELECT * FROM $TABLE_SCAN_RECORDS WHERE id = ? LIMIT 1", arrayOf(id.toString())).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toScanRecord() else null
        }
    }

    fun countScans(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_SCAN_RECORDS", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun insertOrReplaceScan(record: ScanRecordEntity): Long {
        val db = writableDatabase
        val values = record.toContentValues()
        return if (record.id > 0L) {
            values.put("id", record.id)
            db.insertWithOnConflict(TABLE_SCAN_RECORDS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
        } else {
            db.insertOrThrow(TABLE_SCAN_RECORDS, null, values)
        }
    }

    fun insertScansBatch(records: List<ScanRecordEntity>): List<Long> {
        if (records.isEmpty()) return emptyList()
        val db = writableDatabase
        val inserted = ArrayList<Long>(records.size)
        db.beginTransaction()
        try {
            for (record in records) {
                val values = record.toContentValues()
                if (record.id > 0L) values.put("id", record.id)
                inserted.add(db.insertWithOnConflict(TABLE_SCAN_RECORDS, null, values, SQLiteDatabase.CONFLICT_REPLACE))
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return inserted
    }

    fun setFavorite(id: Long, favorite: Boolean) {
        val cv = ContentValues(1).apply { put("is_favorite", if (favorite) 1 else 0) }
        writableDatabase.update(TABLE_SCAN_RECORDS, cv, "id = ?", arrayOf(id.toString()))
    }

    fun updateAnnotationAndInventory(
        id: Long,
        note: String,
        isInventoryItem: Boolean,
        quantity: Int,
        sku: String,
        category: String,
        productDescription: String
    ) {
        val cv = ContentValues(6).apply {
            put("note", note)
            put("is_inventory_item", if (isInventoryItem) 1 else 0)
            put("inventory_quantity", quantity)
            put("inventory_sku", sku)
            put("inventory_category", category)
            put("product_description", productDescription)
        }
        writableDatabase.update(TABLE_SCAN_RECORDS, cv, "id = ?", arrayOf(id.toString()))
    }

    fun updateScanContent(
        id: Long,
        rawValue: String,
        displayTitle: String,
        contentType: String,
        semanticSubtype: String
    ) {
        val cv = ContentValues(4).apply {
            put("raw_value", rawValue)
            put("display_title", displayTitle)
            put("content_type", contentType)
            put("semantic_subtype", semanticSubtype)
        }
        writableDatabase.update(TABLE_SCAN_RECORDS, cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteScanById(id: Long) {
        writableDatabase.delete(TABLE_SCAN_RECORDS, "id = ?", arrayOf(id.toString()))
    }

    fun deleteScansByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            ids.chunked(200).forEach { chunk ->
                val placeholders = chunk.joinToString(",") { "?" }
                val args = chunk.map { it.toString() }.toTypedArray()
                db.delete(TABLE_SCAN_RECORDS, "id IN ($placeholders)", args)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteAllScans() {
        writableDatabase.delete(TABLE_SCAN_RECORDS, null, null)
    }

    fun pruneExpiredScans(maxAgeDays: Int, nowMillis: Long = System.currentTimeMillis()): Int {
        if (maxAgeDays <= 0) return 0
        val cutoff = nowMillis - maxAgeDays.toLong() * 86_400_000L
        return writableDatabase.delete(
            TABLE_SCAN_RECORDS,
            "timestamp_millis < ? AND is_favorite = 0",
            arrayOf(cutoff.toString())
        )
    }

    fun enforceMaxScanCount(maxItems: Int): Int {
        if (maxItems <= 0) return 0
        val currentTotal = countScans()
        if (currentTotal <= maxItems) return 0
        var excess = currentTotal - maxItems
        var removed = 0
        val db = writableDatabase
        db.beginTransaction()
        try {
            // Remove oldest non-favorite records first
            val nonFavIds = mutableListOf<Long>()
            db.rawQuery(
                "SELECT id FROM $TABLE_SCAN_RECORDS WHERE is_favorite = 0 ORDER BY timestamp_millis ASC LIMIT ?",
                arrayOf(excess.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) nonFavIds.add(cursor.getLong(0))
            }
            if (nonFavIds.isNotEmpty()) {
                nonFavIds.chunked(200).forEach { chunk ->
                    val placeholders = chunk.joinToString(",") { "?" }
                    removed += db.delete(TABLE_SCAN_RECORDS, "id IN ($placeholders)", chunk.map { it.toString() }.toTypedArray())
                }
                excess -= removed
            }
            // If still over maxItems (too many favorites), remove oldest overall
            if (excess > 0) {
                val oldestIds = mutableListOf<Long>()
                db.rawQuery(
                    "SELECT id FROM $TABLE_SCAN_RECORDS ORDER BY timestamp_millis ASC LIMIT ?",
                    arrayOf(excess.toString())
                ).use { cursor ->
                    while (cursor.moveToNext()) oldestIds.add(cursor.getLong(0))
                }
                oldestIds.chunked(200).forEach { chunk ->
                    val placeholders = chunk.joinToString(",") { "?" }
                    removed += db.delete(TABLE_SCAN_RECORDS, "id IN ($placeholders)", chunk.map { it.toString() }.toTypedArray())
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return removed
    }

    // ---- Batch Sessions (v3) ----

    fun queryBatchSessions(): List<BatchSessionEntity> {
        val result = ArrayList<BatchSessionEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_BATCH_SESSIONS ORDER BY created_millis DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    BatchSessionEntity(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                        name = cursor.getString(cursor.getColumnIndexOrThrow("name")),
                        createdMillis = cursor.getLong(cursor.getColumnIndexOrThrow("created_millis")),
                        notes = cursor.getString(cursor.getColumnIndexOrThrow("notes"))
                    )
                )
            }
        }
        return result
    }

    fun insertBatchSession(session: BatchSessionEntity): Long {
        val cv = ContentValues(4).apply {
            if (session.id > 0L) put("id", session.id)
            put("name", session.name)
            put("created_millis", session.createdMillis)
            put("notes", session.notes)
        }
        return writableDatabase.insertWithOnConflict(TABLE_BATCH_SESSIONS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun updateBatchSession(id: Long, name: String, notes: String) {
        val cv = ContentValues(2).apply {
            put("name", name)
            put("notes", notes)
        }
        writableDatabase.update(TABLE_BATCH_SESSIONS, cv, "id = ?", arrayOf(id.toString()))
    }

    fun deleteAllBatchSessions() {
        writableDatabase.delete(TABLE_BATCH_SESSIONS, null, null)
    }

    // ---- Search Engines ----

    fun queryAllSearchEngines(): List<SearchEngineEntity> {
        val result = ArrayList<SearchEngineEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_SEARCH_ENGINES ORDER BY is_default DESC, id ASC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toSearchEngine())
            }
        }
        return result
    }

    fun countSearchEngines(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM $TABLE_SEARCH_ENGINES", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun insertSearchEnginesBatch(engines: List<SearchEngineEntity>) {
        if (engines.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (engine in engines) {
                db.insertWithOnConflict(
                    TABLE_SEARCH_ENGINES,
                    null,
                    engine.toContentValues(includeId = engine.id > 0L),
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun upsertSearchEngine(engine: SearchEngineEntity): Long {
        val db = writableDatabase
        return if (engine.id == 0L) {
            db.insertOrThrow(TABLE_SEARCH_ENGINES, null, engine.toContentValues(includeId = false))
        } else {
            db.update(TABLE_SEARCH_ENGINES, engine.toContentValues(includeId = false), "id = ?", arrayOf(engine.id.toString()))
            engine.id
        }
    }

    fun setDefaultSearchEngine(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val clearCv = ContentValues(1).apply { put("is_default", 0) }
            db.update(TABLE_SEARCH_ENGINES, clearCv, null, null)
            val setCv = ContentValues(1).apply { put("is_default", 1) }
            db.update(TABLE_SEARCH_ENGINES, setCv, "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteSearchEngineById(id: Long) {
        writableDatabase.delete(TABLE_SEARCH_ENGINES, "id = ?", arrayOf(id.toString()))
    }

    fun deleteCustomSearchEngines() {
        writableDatabase.delete(TABLE_SEARCH_ENGINES, "is_custom = 1", null)
    }

    // ---- Generated Codes History (v2) ----

    fun queryGeneratedCodes(limit: Int = 100): List<GeneratedCodeEntity> {
        val result = ArrayList<GeneratedCodeEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_GENERATED_CODES ORDER BY timestamp_millis DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toGeneratedCode())
            }
        }
        return result
    }

    fun insertGeneratedCode(code: GeneratedCodeEntity): Long {
        val db = writableDatabase
        val cv = ContentValues(14).apply {
            if (code.id > 0L) put("id", code.id)
            put("payload", code.payload)
            put("title", code.title)
            put("generator_type", code.generatorType)
            put("barcode_format", code.barcodeFormat)
            put("fg_argb", code.foregroundArgb)
            put("bg_argb", code.backgroundArgb)
            if (code.gradientEndArgb != null) put("gradient_end_argb", code.gradientEndArgb) else putNull("gradient_end_argb")
            put("error_correction", code.errorCorrection)
            put("module_shape", code.moduleShape)
            put("finder_shape", code.finderShape)
            put("transparent_bg", if (code.transparentBg) 1 else 0)
            put("frame_label", code.frameLabel)
            put("timestamp_millis", code.timestampMillis)
        }
        return db.insertWithOnConflict(TABLE_GENERATED_CODES, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteGeneratedCodeById(id: Long) {
        writableDatabase.delete(TABLE_GENERATED_CODES, "id = ?", arrayOf(id.toString()))
    }

    fun deleteAllGeneratedCodes() {
        writableDatabase.delete(TABLE_GENERATED_CODES, null, null)
    }

    // ---- Design Presets (v2) ----

    fun queryDesignPresets(): List<DesignPresetEntity> {
        val result = ArrayList<DesignPresetEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM $TABLE_DESIGN_PRESETS ORDER BY created_millis DESC",
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toDesignPreset())
            }
        }
        return result
    }

    fun insertDesignPreset(preset: DesignPresetEntity): Long {
        val db = writableDatabase
        val cv = ContentValues(11).apply {
            if (preset.id > 0L) put("id", preset.id)
            put("name", preset.name)
            put("fg_argb", preset.foregroundArgb)
            put("bg_argb", preset.backgroundArgb)
            if (preset.gradientEndArgb != null) put("gradient_end_argb", preset.gradientEndArgb) else putNull("gradient_end_argb")
            put("error_correction", preset.errorCorrection)
            put("module_shape", preset.moduleShape)
            put("finder_shape", preset.finderShape)
            put("transparent_bg", if (preset.transparentBg) 1 else 0)
            put("frame_label", preset.frameLabel)
            put("created_millis", preset.createdMillis)
        }
        return db.insertWithOnConflict(TABLE_DESIGN_PRESETS, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteDesignPresetById(id: Long) {
        writableDatabase.delete(TABLE_DESIGN_PRESETS, "id = ?", arrayOf(id.toString()))
    }

    fun deleteAllDesignPresets() {
        writableDatabase.delete(TABLE_DESIGN_PRESETS, null, null)
    }

    // ---- Storage Metrics & Cleanup ----

    fun measureStorageStats(): StorageStats {
        val dbBytes = if (dbFileName != null) {
            val dbFile = appContext.getDatabasePath(dbFileName)
            val walFile = File("${dbFile.path}-wal")
            val shmFile = File("${dbFile.path}-shm")
            dbFile.lengthOrZero() + walFile.lengthOrZero() + shmFile.lengthOrZero()
        } else {
            0L
        }
        val cacheBytes = dirSizeBytes(appContext.cacheDir)
        return StorageStats(
            databaseBytes = dbBytes,
            tempCacheBytes = cacheBytes,
            totalRecordCount = countScans()
        )
    }

    fun clearTempCacheFiles(): Long {
        val before = dirSizeBytes(appContext.cacheDir)
        listOf("exports", "qr_images", "qr_svg", "shared_qr", "batch_zips").forEach { dirName ->
            val dir = File(appContext.cacheDir, dirName)
            if (dir.exists()) {
                dir.deleteRecursively()
            }
        }
        appContext.cacheDir?.listFiles()?.forEach { child ->
            if (child.isFile && (child.name.endsWith(".png") || child.name.endsWith(".csv") || child.name.endsWith(".svg") || child.name.endsWith(".zip") || child.name.endsWith(".json") || child.name.endsWith(".tmp"))) {
                child.delete()
            }
        }
        val after = dirSizeBytes(appContext.cacheDir)
        return (before - after).coerceAtLeast(0L)
    }

    fun compactDatabase() {
        runCatching {
            writableDatabase.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).close()
            writableDatabase.execSQL("VACUUM")
        }
    }

    private fun File.lengthOrZero(): Long = if (exists()) length() else 0L

    private fun dirSizeBytes(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        val stack = ArrayDeque<File>()
        stack.add(dir)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            if (current.isDirectory) {
                current.listFiles()?.forEach { stack.add(it) }
            } else {
                total += current.length()
            }
        }
        return total
    }

    private fun Cursor.toScanRecord(): ScanRecordEntity {
        val sessionIdIdx = getColumnIndex("session_id")
        val sessionNameIdx = getColumnIndex("session_name")
        val angleIdx = getColumnIndex("scan_angle_deg")
        val confIdx = getColumnIndex("confidence_score")
        val latencyIdx = getColumnIndex("scan_latency_ms")
        return ScanRecordEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            rawValue = getString(getColumnIndexOrThrow("raw_value")),
            displayTitle = getString(getColumnIndexOrThrow("display_title")),
            barcodeFormat = getString(getColumnIndexOrThrow("barcode_format")),
            semanticSubtype = getString(getColumnIndexOrThrow("semantic_subtype")),
            contentType = getString(getColumnIndexOrThrow("content_type")),
            timestampMillis = getLong(getColumnIndexOrThrow("timestamp_millis")),
            isFavorite = getInt(getColumnIndexOrThrow("is_favorite")) == 1,
            note = getString(getColumnIndexOrThrow("note")),
            isInventoryItem = getInt(getColumnIndexOrThrow("is_inventory_item")) == 1,
            inventoryQuantity = getInt(getColumnIndexOrThrow("inventory_quantity")),
            inventorySku = getString(getColumnIndexOrThrow("inventory_sku")),
            inventoryCategory = getString(getColumnIndexOrThrow("inventory_category")),
            productDescription = getString(getColumnIndexOrThrow("product_description")),
            sessionId = if (sessionIdIdx >= 0) getLong(sessionIdIdx) else 0L,
            sessionName = if (sessionNameIdx >= 0) getString(sessionNameIdx).orEmpty() else "",
            scanAngleDeg = if (angleIdx >= 0) getInt(angleIdx) else 0,
            confidenceScore = if (confIdx >= 0) getFloat(confIdx) else 1.0f,
            scanLatencyMs = if (latencyIdx >= 0) getLong(latencyIdx) else 0L
        )
    }

    private fun ScanRecordEntity.toContentValues(): ContentValues = ContentValues(18).apply {
        put("raw_value", rawValue)
        put("display_title", displayTitle)
        put("barcode_format", barcodeFormat)
        put("semantic_subtype", semanticSubtype)
        put("content_type", contentType)
        put("timestamp_millis", timestampMillis)
        put("is_favorite", if (isFavorite) 1 else 0)
        put("note", note)
        put("is_inventory_item", if (isInventoryItem) 1 else 0)
        put("inventory_quantity", inventoryQuantity)
        put("inventory_sku", inventorySku)
        put("inventory_category", inventoryCategory)
        put("product_description", productDescription)
        put("session_id", sessionId)
        put("session_name", sessionName)
        put("scan_angle_deg", scanAngleDeg)
        put("confidence_score", confidenceScore)
        put("scan_latency_ms", scanLatencyMs)
    }

    private fun Cursor.toSearchEngine(): SearchEngineEntity = SearchEngineEntity(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        urlTemplate = getString(getColumnIndexOrThrow("url_template")),
        isDefault = getInt(getColumnIndexOrThrow("is_default")) == 1,
        isCustom = getInt(getColumnIndexOrThrow("is_custom")) == 1
    )

    private fun SearchEngineEntity.toContentValues(includeId: Boolean): ContentValues = ContentValues(5).apply {
        if (includeId) put("id", id)
        put("name", name)
        put("url_template", urlTemplate)
        put("is_default", if (isDefault) 1 else 0)
        put("is_custom", if (isCustom) 1 else 0)
    }

    private fun Cursor.toGeneratedCode(): GeneratedCodeEntity {
        val gradIdx = getColumnIndexOrThrow("gradient_end_argb")
        return GeneratedCodeEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            payload = getString(getColumnIndexOrThrow("payload")),
            title = getString(getColumnIndexOrThrow("title")),
            generatorType = getString(getColumnIndexOrThrow("generator_type")),
            barcodeFormat = getString(getColumnIndexOrThrow("barcode_format")),
            foregroundArgb = getInt(getColumnIndexOrThrow("fg_argb")),
            backgroundArgb = getInt(getColumnIndexOrThrow("bg_argb")),
            gradientEndArgb = if (isNull(gradIdx)) null else getInt(gradIdx),
            errorCorrection = getString(getColumnIndexOrThrow("error_correction")),
            moduleShape = getString(getColumnIndexOrThrow("module_shape")),
            finderShape = getString(getColumnIndexOrThrow("finder_shape")),
            transparentBg = getInt(getColumnIndexOrThrow("transparent_bg")) == 1,
            frameLabel = getString(getColumnIndexOrThrow("frame_label")),
            timestampMillis = getLong(getColumnIndexOrThrow("timestamp_millis"))
        )
    }

    private fun Cursor.toDesignPreset(): DesignPresetEntity {
        val gradIdx = getColumnIndexOrThrow("gradient_end_argb")
        return DesignPresetEntity(
            id = getLong(getColumnIndexOrThrow("id")),
            name = getString(getColumnIndexOrThrow("name")),
            foregroundArgb = getInt(getColumnIndexOrThrow("fg_argb")),
            backgroundArgb = getInt(getColumnIndexOrThrow("bg_argb")),
            gradientEndArgb = if (isNull(gradIdx)) null else getInt(gradIdx),
            errorCorrection = getString(getColumnIndexOrThrow("error_correction")),
            moduleShape = getString(getColumnIndexOrThrow("module_shape")),
            finderShape = getString(getColumnIndexOrThrow("finder_shape")),
            transparentBg = getInt(getColumnIndexOrThrow("transparent_bg")) == 1,
            frameLabel = getString(getColumnIndexOrThrow("frame_label")),
            createdMillis = getLong(getColumnIndexOrThrow("created_millis"))
        )
    }

    companion object {
        const val DB_NAME = "qrlens.db"
        const val DB_VERSION = 4
        const val TABLE_SCAN_RECORDS = "scan_records"
        const val TABLE_SEARCH_ENGINES = "search_engines"
        const val TABLE_GENERATED_CODES = "generated_codes"
        const val TABLE_DESIGN_PRESETS = "design_presets"
        const val TABLE_BATCH_SESSIONS = "batch_sessions"
    }
}
