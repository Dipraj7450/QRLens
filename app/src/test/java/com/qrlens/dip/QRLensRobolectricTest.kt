package com.qrlens.dip

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.generator.QrCodeEncoder
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.generator.QrFinderShape
import com.qrlens.dip.generator.QrModuleShape
import com.qrlens.dip.generator.QrRenderStyle
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.HistoryViewModel
import com.qrlens.dip.history.QrCompareScreen
import com.qrlens.dip.history.ScanComparisonAnalyzer
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.navigation.AppDestination
import com.qrlens.dip.navigation.MultiScanCodeArg
import com.qrlens.dip.scanner.BarcodeScannerEngine
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.settings.HapticIntensityOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.TextScaleOption
import com.qrlens.dip.settings.ThemeModeOption
import com.qrlens.dip.settings.UserPreferences
import com.qrlens.dip.ui.theme.QRLensTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import android.os.Looper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QRLensRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var appContext: Context
    private lateinit var sqliteHelper: QRLensSqliteHelper
    private lateinit var historyRepo: HistoryRepository
    private lateinit var searchRepo: SearchEngineRepository

    @Before
    fun setUp() {
        appContext = ApplicationProvider.getApplicationContext()
        sqliteHelper = QRLensSqliteHelper(appContext, databaseName = null)
        historyRepo = HistoryRepository(sqliteHelper)
        searchRepo = SearchEngineRepository(sqliteHelper)
    }

    @After
    fun tearDown() {
        sqliteHelper.close()
    }

    @Test
    fun `read string and application id from context`() {
        assertEquals("QRLens", appContext.getString(R.string.app_name))
        assertEquals("com.qrlens.dip", appContext.packageName)
    }

    @Test
    fun `sqlite helper persists scans favorites inventory pagination and batch inserts`() = runBlocking {
        val id = historyRepo.recordScan("9780134685991", BarcodeFormatType.EAN_13, 1700000000000L)
        assertTrue(id > 0L)

        historyRepo.setFavorite(id, true)
        historyRepo.updateAnnotationAndInventory(
            id = id,
            note = "Top shelf",
            isInventoryItem = true,
            quantity = 7,
            sku = "BK-978",
            category = "Books",
            productDescription = "Effective Java"
        )

        val loaded = historyRepo.getScan(id)
        assertNotNull(loaded)
        assertEquals(true, loaded?.isFavorite)
        assertEquals(true, loaded?.isInventoryItem)
        assertEquals(7, loaded?.inventoryQuantity)
        assertEquals("BK-978", loaded?.inventorySku)
        assertEquals("Top shelf", loaded?.note)

        val batch = (1..5).map { idx ->
            ScanRecordEntity(
                rawValue = "https://qrlens.local/item/$idx",
                displayTitle = "Item $idx",
                barcodeFormat = BarcodeFormatType.QR_CODE.name,
                contentType = ContentType.URL.name,
                timestampMillis = 1700000000000L + idx * 1000L
            )
        }
        val batchIds = historyRepo.insertBatch(batch)
        assertEquals(5, batchIds.size)

        val pageOne = historyRepo.getScansPage(limit = 3, offset = 0)
        val pageTwo = historyRepo.getScansPage(limit = 3, offset = 3)
        assertEquals(3, pageOne.size)
        assertEquals(3, pageTwo.size)
        assertTrue(pageOne.first().timestampMillis >= pageTwo.first().timestampMillis)

        val stats = historyRepo.measureStorageStats()
        assertEquals(6, stats.totalRecordCount)

        historyRepo.deleteById(id)
        assertEquals(5, historyRepo.allScans.first().size)
    }

    @Test
    fun `sqlite migrates v1 schema to v2 without losing existing scan records`() {
        val dbName = "migration_test.db"
        val dbFile: File = appContext.getDatabasePath(dbName)
        dbFile.delete()
        dbFile.parentFile?.mkdirs()

        // Create legacy v1 schema database
        val legacyDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        legacyDb.execSQL(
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
                product_description TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        legacyDb.execSQL(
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
        legacyDb.execSQL(
            "INSERT INTO scan_records (raw_value, display_title, barcode_format, content_type, timestamp_millis) VALUES ('https://legacy.local', 'Legacy Link', 'QR_CODE', 'URL', 1690000000000)"
        )
        legacyDb.version = 1
        legacyDb.close()

        val upgraded = QRLensSqliteHelper(appContext, dbName)
        val scans = upgraded.queryAllScans()
        assertEquals(1, scans.size)
        assertEquals("https://legacy.local", scans.first().rawValue)

        // Ensure v2 tables were created cleanly
        val generated = upgraded.queryGeneratedCodes()
        val presets = upgraded.queryDesignPresets()
        assertTrue(generated.isEmpty())
        assertTrue(presets.isEmpty())
        upgraded.close()
        dbFile.delete()
    }

    @Test
    fun `history viewmodel supports delete undo restore and clear non favorites`() = runBlocking {
        val settingsRepo = SettingsRepository(appContext)
        val vm = HistoryViewModel(historyRepo, settingsRepo)
        val collectorJob = launch { vm.uiState.collect {} }

        suspend fun awaitState(predicate: (com.qrlens.dip.history.HistoryUiState) -> Boolean) {
            repeat(50) {
                shadowOf(Looper.getMainLooper()).idle()
                if (predicate(vm.uiState.value)) return
                delay(20)
            }
            shadowOf(Looper.getMainLooper()).idle()
        }

        val favId = historyRepo.recordScan("https://keep.local", BarcodeFormatType.QR_CODE, 1700000001000L)
        historyRepo.setFavorite(favId, true)
        val normalId = historyRepo.recordScan("https://delete.local", BarcodeFormatType.QR_CODE, 1700000002000L)

        awaitState { it.allCount == 2 }
        assertEquals(2, vm.uiState.value.allCount)

        vm.deleteItem(normalId)
        awaitState { it.allCount == 1 && it.canUndoDelete }
        assertEquals(1, vm.uiState.value.allCount)
        assertTrue(vm.uiState.value.canUndoDelete)

        vm.restoreLastDeleted()
        awaitState { it.allCount == 2 && !it.canUndoDelete }
        assertEquals(2, vm.uiState.value.allCount)
        assertFalse(vm.uiState.value.canUndoDelete)

        vm.clearNonFavorites()
        awaitState { it.allCount == 1 }
        assertEquals(1, vm.uiState.value.allCount)
        assertEquals("https://keep.local", vm.uiState.value.items.first().rawValue)

        collectorJob.cancel()
    }

    @Test
    fun `scan comparison analyzer detects exact match and line diffs`() {
        val a = ScanRecordEntity(
            id = 1L,
            rawValue = "Line1\nLine2\nSame",
            displayTitle = "A",
            barcodeFormat = BarcodeFormatType.QR_CODE.name,
            contentType = ContentType.TEXT.name
        )
        val same = a.copy(id = 2L)
        val exact = ScanComparisonAnalyzer.analyze(a, same)
        assertTrue(exact.exactMatch)
        assertTrue(exact.sameFormat)
        assertTrue(exact.sameType)
        assertTrue(exact.differingLines.isEmpty())

        val b = a.copy(id = 3L, rawValue = "Line1\nLine2_Changed\nSame", barcodeFormat = BarcodeFormatType.CODE_128.name)
        val diff = ScanComparisonAnalyzer.analyze(a, b)
        assertFalse(diff.exactMatch)
        assertFalse(diff.sameFormat)
        assertEquals(1, diff.differingLines.size)
        assertEquals(2, diff.differingLines.first().first)
    }

    @Test
    fun `search engine repository seeds presets and switches default`() = runBlocking {
        searchRepo.ensureSeeded()
        val initial = searchRepo.searchEngines.first()
        assertTrue(initial.size >= 5)
        assertTrue(initial.any { it.isDefault && it.name == "Google" })

        val second = initial.first { !it.isDefault }
        searchRepo.setDefault(second.id)
        val updatedDefault = searchRepo.defaultSearchEngine.first()
        assertEquals(second.id, updatedDefault?.id)
    }

    @Test
    fun `settings repository reads synchronous snapshot and persists new preferences`() = runBlocking {
        val repo = SettingsRepository(appContext)
        repo.setWelcomeCompleted(true)
        repo.setThemeMode(ThemeModeOption.SYSTEM)
        repo.setTextScale(TextScaleOption.LARGE)
        repo.setHapticIntensity(HapticIntensityOption.STRONG)
        repo.setScannerAnimationEnabled(false)
        repo.setBeepOnScan(true)

        val snap = repo.currentSnapshot
        assertTrue(snap.hasCompletedWelcome)
        assertEquals(ThemeModeOption.SYSTEM, snap.themeMode)
        assertEquals(TextScaleOption.LARGE, snap.textScale)
        assertEquals(HapticIntensityOption.STRONG, snap.hapticIntensity)
        assertFalse(snap.scannerAnimationEnabled)
        assertTrue(snap.beepOnScan)

        val reloaded = SettingsRepository(appContext)
        assertEquals(ThemeModeOption.SYSTEM, reloaded.currentSnapshot.themeMode)
        assertEquals(TextScaleOption.LARGE, reloaded.currentSnapshot.textScale)
        assertEquals(HapticIntensityOption.STRONG, reloaded.currentSnapshot.hapticIntensity)
        assertFalse(reloaded.currentSnapshot.scannerAnimationEnabled)
    }

    @Test
    fun `app destination serializes and deserializes all routes including compare and preview format`() {
        val input = listOf(
            MultiScanCodeArg("https://qrlens.local/a", "QR_CODE"),
            MultiScanCodeArg("012345678905", "UPC_A")
        )
        val json = AppDestination.encodeMultiCodesJson(input)
        val decoded = AppDestination.decodeMultiCodesJson(json)
        assertEquals(input, decoded)

        val scanResult = AppDestination.ScanResult(
            recordId = 15L,
            rawValue = "https://qrlens.local",
            formatName = "QR_CODE",
            timestampMillis = 1700000123L,
            multiCodesJson = json,
            scanLatencyMs = 84L
        )
        assertEquals(scanResult, AppDestination.deserializeDestination(AppDestination.serializeDestination(scanResult)))

        val preview = AppDestination.QrPreview(
            content = "9780134685991",
            title = "ISBN",
            foregroundArgb = Color.BLACK,
            backgroundArgb = Color.WHITE,
            errorCorrectionName = "HIGH",
            barcodeFormatName = "EAN_13"
        )
        assertEquals(preview, AppDestination.deserializeDestination(AppDestination.serializeDestination(preview)))

        val compare = AppDestination.QrCompare(firstRecordId = 10L, secondRecordId = 20L)
        assertEquals(compare, AppDestination.deserializeDestination(AppDestination.serializeDestination(compare)))
    }

    @Test
    fun `zxing round trip encodes standard styled qr and 1d barcodes offline`() {
        val engine = BarcodeScannerEngine()
        try {
            val payload = "https://qrlens.local/offline-verified"
            val encoded = QrCodeEncoder.encodeQrBitmap(
                content = payload,
                sizePx = 512,
                foregroundColor = Color.BLACK,
                backgroundColor = Color.WHITE,
                errorCorrection = QrErrorCorrection.HIGH
            ).getOrThrow()
            assertEquals(512, encoded.width)
            val decodedQr = engine.decodeBitmap(encoded, setOf(BarcodeFormatType.QR_CODE))
            assertEquals(1, decodedQr.size)
            assertEquals(payload, decodedQr.first().rawValue)

            val styled = QrCodeEncoder.encodeStyledQrBitmap(
                content = payload,
                style = QrRenderStyle(
                    sizePx = 512,
                    foregroundColor = Color.BLACK,
                    backgroundColor = Color.WHITE,
                    moduleShape = QrModuleShape.ROUNDED,
                    finderShape = QrFinderShape.ROUNDED,
                    errorCorrection = QrErrorCorrection.HIGH,
                    frameLabel = "OFFLINE"
                )
            ).getOrThrow()
            assertTrue(styled.height > styled.width)
            val decodedStyled = engine.decodeBitmap(styled, setOf(BarcodeFormatType.QR_CODE))
            assertEquals(payload, decodedStyled.first().rawValue)

            val eanBitmap = QrCodeEncoder.encodeBarcodeBitmap(
                content = "9780134685991",
                format = BarcodeFormatType.EAN_13,
                widthPx = 640,
                heightPx = 280
            ).getOrThrow()
            val decodedEan = engine.decodeBitmap(eanBitmap, setOf(BarcodeFormatType.EAN_13))
            assertEquals("9780134685991", decodedEan.first().rawValue)

            val code128Bitmap = QrCodeEncoder.encodeBarcodeBitmap(
                content = "QRLENS-SKU-42",
                format = BarcodeFormatType.CODE_128,
                widthPx = 640,
                heightPx = 280
            ).getOrThrow()
            val decoded128 = engine.decodeBitmap(code128Bitmap, setOf(BarcodeFormatType.CODE_128))
            assertEquals("QRLENS-SKU-42", decoded128.first().rawValue)
        } finally {
            engine.close()
        }
    }

    @Test
    fun `welcome screen transitions to unclipped create screen history and settings`() {
        val container = AppContainer(appContext)
        composeRule.setContent {
            QRLensTheme {
                QRLensAppRoot(
                    container = container,
                    userPreferences = UserPreferences(hasCompletedWelcome = false, reducedMotion = true)
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("welcome_get_started_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dock_nav_scan").assertIsDisplayed()
        composeRule.onNodeWithTag("dock_nav_create").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val urlNode = composeRule.onNodeWithTag("gen_url_input").assertIsDisplayed()
        val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
        val urlBounds = urlNode.fetchSemanticsNode().boundsInRoot
        assertTrue("Expected gen_url_input width > 0", urlBounds.width > 0f)
        assertTrue("Expected gen_url_input left >= 0", urlBounds.left >= rootBounds.left)
        assertTrue("Expected gen_url_input not clipped horizontally", urlBounds.right <= rootBounds.right + 1f)

        composeRule.onNodeWithTag("dock_nav_history").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        composeRule.onNodeWithTag("history_settings_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_formats_row").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_cache_row")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `qr compare screen displays banner for loaded scan records`() {
        val ids = runBlocking {
            val idA = historyRepo.recordScan("https://qrlens.local/v1", BarcodeFormatType.QR_CODE, 1700000010000L)
            val idB = historyRepo.recordScan("https://qrlens.local/v2", BarcodeFormatType.QR_CODE, 1700000020000L)
            idA to idB
        }

        composeRule.setContent {
            QRLensTheme {
                QrCompareScreen(
                    firstRecordId = ids.first,
                    secondRecordId = ids.second,
                    historyRepository = historyRepo,
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("compare_status_banner").assertIsDisplayed()
    }
}
