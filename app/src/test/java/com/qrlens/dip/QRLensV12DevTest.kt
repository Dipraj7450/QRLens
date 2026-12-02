package com.qrlens.dip

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.qrlens.dip.barcode.BarcodeContentParser
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.Gs1Parser
import com.qrlens.dip.barcode.ProductPayload
import com.qrlens.dip.camera.ProtractorZoomDial
import com.qrlens.dip.camera.ProtractorZoomMath
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.generator.QrCodeEncoder
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.history.HistoryDateRangeOption
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.HistoryViewModel
import com.qrlens.dip.result.ResultViewModel
import com.qrlens.dip.scanner.BarcodeScannerEngine
import com.qrlens.dip.scanner.ScannerAnalysisConfig
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.settings.ScannerScanMode
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.ui.theme.ElectricYellow
import com.qrlens.dip.ui.theme.GraphiteDark
import com.qrlens.dip.ui.theme.QRLensTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QRLensV12DevTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var appContext: Context
    private lateinit var sqliteHelper: QRLensSqliteHelper
    private lateinit var historyRepo: HistoryRepository
    private lateinit var searchRepo: SearchEngineRepository
    private lateinit var settingsRepo: SettingsRepository

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        appContext.getSharedPreferences("qrlens_user_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        sqliteHelper = QRLensSqliteHelper(appContext, databaseName = null)
        historyRepo = HistoryRepository(sqliteHelper)
        searchRepo = SearchEngineRepository(sqliteHelper)
        settingsRepo = SettingsRepository(appContext)
    }

    @After
    fun tearDown() {
        sqliteHelper.close()
    }

    @Test
    fun `sqlite migrates v3 schema to v4 preserving scans and adds v1_2 telemetry plus content edit`() { runBlocking {
        val dbName = "migration_v3_v4_test.db"
        val dbFile: File = appContext.getDatabasePath(dbName)
        dbFile.delete()
        dbFile.parentFile?.mkdirs()

        val v3Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        v3Db.execSQL(
            """
            CREATE TABLE scan_records (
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
                product_description TEXT NOT NULL DEFAULT '',
                session_id INTEGER NOT NULL DEFAULT 0,
                session_name TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            CREATE TABLE search_engines (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                url_template TEXT NOT NULL,
                is_default INTEGER NOT NULL DEFAULT 0,
                is_custom INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            CREATE TABLE generated_codes (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                content TEXT NOT NULL,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                foreground_argb INTEGER NOT NULL,
                background_argb INTEGER NOT NULL,
                error_correction TEXT NOT NULL DEFAULT 'MEDIUM',
                barcode_format TEXT NOT NULL DEFAULT 'QR_CODE',
                created_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            CREATE TABLE design_presets (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                foreground_argb INTEGER NOT NULL,
                background_argb INTEGER NOT NULL,
                gradient_end_argb INTEGER,
                module_shape TEXT NOT NULL DEFAULT 'SQUARE',
                finder_shape TEXT NOT NULL DEFAULT 'SQUARE',
                frame_label TEXT NOT NULL DEFAULT '',
                transparent_bg INTEGER NOT NULL DEFAULT 0,
                created_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            """
            CREATE TABLE batch_sessions (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                created_millis INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        v3Db.execSQL(
            "INSERT INTO scan_records (raw_value, display_title, barcode_format, content_type, timestamp_millis) VALUES ('https://v3.qrlens.dip', 'v3 Link', 'QR_CODE', 'URL', 1700000000000)"
        )
        v3Db.version = 3
        v3Db.close()

        val upgraded = QRLensSqliteHelper(appContext, dbName)
        val migratedRepo = HistoryRepository(upgraded)
        val existing = upgraded.queryAllScans()
        assertEquals(1, existing.size)
        assertEquals("https://v3.qrlens.dip", existing.first().rawValue)
        assertEquals(0, existing.first().scanAngleDeg)
        assertEquals(1.0f, existing.first().confidenceScore, 0.001f)
        assertEquals(0L, existing.first().scanLatencyMs)

        val newId = migratedRepo.recordScan(
            rawValue = "https://v4.qrlens.dip/item",
            format = BarcodeFormatType.QR_CODE,
            timestampMillis = 1700000009000L,
            scanAngleDeg = 90,
            confidenceScore = 0.96f,
            scanLatencyMs = 19L
        )
        val loaded = migratedRepo.getScan(newId)
        assertNotNull(loaded)
        assertEquals(90, loaded?.scanAngleDeg)
        assertEquals(0.96f, loaded?.confidenceScore ?: 0f, 0.001f)
        assertEquals(19L, loaded?.scanLatencyMs)

        migratedRepo.updateScanContent(newId, "https://v4.qrlens.dip/edited", BarcodeFormatType.QR_CODE)
        val edited = migratedRepo.getScan(newId)
        assertEquals("https://v4.qrlens.dip/edited", edited?.rawValue)

        upgraded.close()
        dbFile.delete()
    } }

    @Test
    fun `gs1 parser decodes parenthesized and raw fnc1 application identifiers offline`() {
        val parenthesized = Gs1Parser.parse("(01)09501101530003(17)261231(10)LOT42A(21)SER999", BarcodeFormatType.CODE_128)
        assertNotNull(parenthesized)
        val pFields = parenthesized!!.fields
        assertTrue(pFields.any { it.ai == "01" && it.value == "09501101530003" })
        assertTrue(pFields.any { it.ai == "17" && it.formattedValue == "2026-12-31" })
        assertTrue(pFields.any { it.ai == "10" && it.value == "LOT42A" })
        assertTrue(pFields.any { it.ai == "21" && it.value == "SER999" })

        val fnc1Raw = "]C1010950110153000310BATCH88\u001D172705153102001250"
        val parsedResult = Gs1Parser.parse(fnc1Raw, BarcodeFormatType.CODE_128)
        assertNotNull(parsedResult)
        val parsedFields = parsedResult!!.fields
        assertTrue(parsedFields.any { it.ai == "01" && it.value == "09501101530003" })
        assertTrue(parsedFields.any { it.ai == "10" && it.value == "BATCH88" })
        assertTrue(parsedFields.any { it.ai == "17" && it.formattedValue == "2027-05-15" })
        assertTrue(parsedFields.any { it.ai == "3102" && it.formattedValue == "12.50 kg" })

        val contentResult = BarcodeContentParser.parse(fnc1Raw, BarcodeFormatType.CODE_128)
        assertTrue(contentResult.payload is ProductPayload)
        val product = contentResult.payload as ProductPayload
        assertTrue(product.gs1Fields.size >= 4)
    }

    @Test
    fun `scanner engine 2_0 decodes 360 rotated qr multi codes and honors scan modes`() {
        val engine = BarcodeScannerEngine()
        try {
            val qrBitmap = QrCodeEncoder.encodeQrBitmap(
                content = "QRLENS-V12-360-TEST",
                sizePx = 360,
                foregroundColor = Color.BLACK,
                backgroundColor = Color.WHITE,
                errorCorrection = QrErrorCorrection.HIGH
            ).getOrThrow()

            // Verify decoding across 0°, 90°, 180°, 270°
            for (angle in listOf(0f, 90f, 180f, 270f)) {
                val matrix = Matrix().apply { postRotate(angle) }
                val rotated = Bitmap.createBitmap(qrBitmap, 0, 0, qrBitmap.width, qrBitmap.height, matrix, false)
                val hits = engine.decodeBitmap(
                    bitmap = rotated,
                    enabledFormats = BarcodeFormatType.selectableFormats.toSet(),
                    scanMode = ScannerScanMode.ALL_FORMATS,
                    enhanced360Mode = true
                )
                assertTrue("Expected QR hit at $angle deg", hits.any { it.rawValue == "QRLENS-V12-360-TEST" })
                assertNotNull(hits.first().boundingBox)
            }

            // ScanMode BARCODE_ONLY should ignore QR codes
            val qrIgnoredInBarcodeMode = engine.decodeBitmap(
                bitmap = qrBitmap,
                enabledFormats = BarcodeFormatType.selectableFormats.toSet(),
                scanMode = ScannerScanMode.BARCODE_ONLY
            )
            assertTrue(qrIgnoredInBarcodeMode.isEmpty())

            // ScanMode QR_ONLY should ignore 1D Code 128
            val code128 = QrCodeEncoder.encodeBarcodeBitmap(
                content = "INV-12345",
                format = BarcodeFormatType.CODE_128,
                widthPx = 560,
                heightPx = 220
            ).getOrThrow()
            val c128InQrOnly = engine.decodeBitmap(
                bitmap = code128,
                enabledFormats = BarcodeFormatType.selectableFormats.toSet(),
                scanMode = ScannerScanMode.QR_ONLY
            )
            assertTrue(c128InQrOnly.isEmpty())

            val c128InBarcodeMode = engine.decodeBitmap(
                bitmap = code128,
                enabledFormats = BarcodeFormatType.selectableFormats.toSet(),
                scanMode = ScannerScanMode.BARCODE_ONLY
            )
            assertEquals("INV-12345", c128InBarcodeMode.first().rawValue)

            // Simultaneous multi-code composite bitmap
            val qrA = QrCodeEncoder.encodeQrBitmap("MULTI-A", 280, Color.BLACK, Color.WHITE).getOrThrow()
            val qrB = QrCodeEncoder.encodeQrBitmap("MULTI-B", 280, Color.BLACK, Color.WHITE).getOrThrow()
            val composite = Bitmap.createBitmap(640, 340, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(composite)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(qrA, 20f, 30f, null)
            canvas.drawBitmap(qrB, 340f, 30f, null)
            val multiHits = engine.decodeBitmap(composite, setOf(BarcodeFormatType.QR_CODE))
            val values = multiHits.map { it.rawValue }.toSet()
            assertTrue("Expected MULTI-A and MULTI-B in $values", values.contains("MULTI-A") && values.contains("MULTI-B"))

            // Live Y-plane analyzer with 90° rotation
            val yPlane = bitmapToYPlane(qrBitmap)
            val liveResult = engine.analyzeRawLuminanceForTest(
                yPlaneData = yPlane,
                width = qrBitmap.width,
                height = qrBitmap.height,
                config = ScannerAnalysisConfig(
                    enabledFormats = setOf(BarcodeFormatType.QR_CODE),
                    scanMode = ScannerScanMode.QR_ONLY,
                    frameRotationDegrees = 90,
                    enhanced360Mode = true
                )
            )
            assertTrue(liveResult.codes.any { it.rawValue == "QRLENS-V12-360-TEST" })
            assertEquals(90, liveResult.imageRotationDeg)
        } finally {
            engine.close()
        }
    }

    @Test
    fun `protractor zoom math and compose dial handle rotary drag precision and presets`() {
        val fMid = ProtractorZoomMath.zoomToFraction(2.0f, 1.0f, 4.0f)
        assertEquals(0.5f, fMid, 0.02f)
        assertEquals(2.0f, ProtractorZoomMath.fractionToZoom(fMid, 1.0f, 4.0f), 0.02f)

        val normalNext = ProtractorZoomMath.applyRotaryDelta(0.5f, 39f, precisionMode = false, arcSweepDeg = 156f)
        val preciseNext = ProtractorZoomMath.applyRotaryDelta(0.5f, 39f, precisionMode = true, arcSweepDeg = 156f)
        assertTrue((normalNext - 0.5f) > (preciseNext - 0.5f) * 2.5f)

        val presets = ProtractorZoomMath.presetsForRange(0.6f, 8.0f)
        assertTrue(presets.any { abs(it - 1.0f) < 0.05f })
        assertTrue(presets.any { abs(it - 5.0f) < 0.05f })

        val currentZoomState = androidx.compose.runtime.mutableStateOf(1.0f)
        val expandedState = androidx.compose.runtime.mutableStateOf(false)
        val precisionState = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            QRLensTheme {
                ProtractorZoomDial(
                    zoomRatio = currentZoomState.value,
                    minZoom = 1.0f,
                    maxZoom = 5.0f,
                    opticalZoomMax = 1.0f,
                    expanded = expandedState.value,
                    precisionMode = precisionState.value,
                    accentColor = ElectricYellow,
                    onAccentColor = GraphiteDark,
                    reducedMotion = true,
                    onExpandedChange = { expandedState.value = it },
                    onPrecisionModeToggle = { precisionState.value = !precisionState.value },
                    onZoomChange = { currentZoomState.value = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("zoom_dial_pill").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue(expandedState.value) }

        composeRule.onNodeWithTag("protractor_zoom_dial").assertIsDisplayed()
        composeRule.onNodeWithTag("zoom_preset_2.0x").assertIsDisplayed().performClick()
        composeRule.runOnIdle { assertEquals(2.0f, currentZoomState.value, 0.05f) }
        composeRule.onNodeWithTag("zoom_dial_precision_toggle").performClick()
        composeRule.runOnIdle { assertTrue(precisionState.value) }
    }

    @Test
    fun `history date filters stats calculation result editing and v4 settings persist`() { runBlocking {
        val now = System.currentTimeMillis()
        val idRecent = historyRepo.recordScan("https://today.qrlens.dip", BarcodeFormatType.QR_CODE, now - 10_000L)
        historyRepo.setFavorite(idRecent, true)
        historyRepo.recordScan("9780134685991", BarcodeFormatType.EAN_13, now - 10L * 86_400_000L)

        val vm = HistoryViewModel(historyRepo, settingsRepo)
        val job = launch { vm.uiState.collect {} }

        suspend fun awaitHistory(predicate: (com.qrlens.dip.history.HistoryUiState) -> Boolean) {
            repeat(50) {
                shadowOf(Looper.getMainLooper()).idle()
                if (predicate(vm.uiState.value)) return
                delay(20)
            }
            shadowOf(Looper.getMainLooper()).idle()
        }

        awaitHistory { it.allCount == 2 }
        assertEquals(2, vm.uiState.value.stats.totalScans)
        assertEquals(1, vm.uiState.value.stats.favoriteCount)
        assertEquals(1, vm.uiState.value.stats.qrAnd2DCount)
        assertEquals(1, vm.uiState.value.stats.barcode1DCount)

        vm.setDateRangeFilter(HistoryDateRangeOption.TODAY)
        awaitHistory { it.items.size == 1 }
        assertEquals("https://today.qrlens.dip", vm.uiState.value.items.first().rawValue)

        vm.setDateRangeFilter(HistoryDateRangeOption.LAST_7_DAYS)
        awaitHistory { it.items.size == 1 }

        vm.setDateRangeFilter(HistoryDateRangeOption.ALL_DATES)
        awaitHistory { it.items.size == 2 }
        job.cancel()

        // Result editing updates persisted DB row
        val resultVm = ResultViewModel(
            initialRecordId = idRecent,
            initialRawValue = "https://today.qrlens.dip",
            initialFormatName = BarcodeFormatType.QR_CODE.name,
            initialTimestampMillis = now - 10_000L,
            historyRepository = historyRepo,
            searchEngineRepository = searchRepo,
            settingsRepository = settingsRepo
        )
        resultVm.editScannedContent("https://edited.qrlens.dip/path")
        delay(80)
        assertEquals("https://edited.qrlens.dip/path", historyRepo.getScan(idRecent)?.rawValue)

        // Settings v1.2-dev JSON export/import round-trip
        settingsRepo.setScanMode(ScannerScanMode.BARCODE_ONLY)
        settingsRepo.setContinuousScanMode(true)
        settingsRepo.setEnhanced360Mode(true)
        settingsRepo.setLowLightTorchSuggestion(false)
        settingsRepo.setPrecisionZoomDefault(true)
        settingsRepo.setZoomDialExpandedDefault(true)

        val exported = settingsRepo.exportToJson()
        settingsRepo.resetAllToDefaults(preserveWelcome = true)
        assertEquals(ScannerScanMode.ALL_FORMATS, settingsRepo.currentSnapshot.scanMode)
        assertFalse(settingsRepo.currentSnapshot.continuousScanMode)

        settingsRepo.importFromJson(exported)
        val restored = settingsRepo.currentSnapshot
        assertEquals(ScannerScanMode.BARCODE_ONLY, restored.scanMode)
        assertTrue(restored.continuousScanMode)
        assertTrue(restored.enhanced360Mode)
        assertFalse(restored.lowLightTorchSuggestion)
        assertTrue(restored.precisionZoomDefault)
        assertTrue(restored.zoomDialExpandedDefault)
    } }

    private fun bitmapToYPlane(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        return ByteArray(w * h) { idx ->
            val p = pixels[idx]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            ((77 * r + 150 * g + 29 * b) shr 8).toByte()
        }
    }
}
