package com.qrlens.dip

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import kotlinx.coroutines.launch
import androidx.test.core.app.ApplicationProvider
import com.qrlens.dip.barcode.BarcodeFormatType
import com.qrlens.dip.barcode.ContentType
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.generator.QrCodeEncoder
import com.qrlens.dip.generator.QrErrorCorrection
import com.qrlens.dip.generator.QrQualityAdvisor
import com.qrlens.dip.history.BatchSessionEntity
import com.qrlens.dip.history.HistoryBackupManager
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.history.ScanRecordEntity
import com.qrlens.dip.navigation.PrimaryDockTab
import com.qrlens.dip.result.ResultViewModel
import com.qrlens.dip.result.UrlNormalizer
import com.qrlens.dip.scanner.BarcodeScannerEngine
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.settings.AccentColorOption
import com.qrlens.dip.settings.AppFontStyleOption
import com.qrlens.dip.settings.CameraResolutionOption
import com.qrlens.dip.settings.ClipboardPrivacyModeOption
import com.qrlens.dip.settings.CopyFormatOption
import com.qrlens.dip.settings.DecoderModeOption
import com.qrlens.dip.settings.DockTabOrderOption
import com.qrlens.dip.settings.LinkOpeningModeOption
import com.qrlens.dip.settings.NavigationLayoutModeOption
import com.qrlens.dip.settings.NetworkLookupPolicyOption
import com.qrlens.dip.settings.PerformanceProfileOption
import com.qrlens.dip.settings.QrExportFormatOption
import com.qrlens.dip.settings.ScanAreaModeOption
import com.qrlens.dip.settings.ScanSensitivityOption
import com.qrlens.dip.settings.ScannerFrameStyleOption
import com.qrlens.dip.settings.SettingsRepository
import com.qrlens.dip.settings.SettingsScreen
import com.qrlens.dip.settings.SettingsViewModel
import com.qrlens.dip.settings.UserPreferences
import com.qrlens.dip.ui.theme.QRLensTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class QRLensFeaturesTest {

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
    fun `settings repository persists clamps exports imports and resets preferences`() = runBlocking {
        settingsRepo.setScanSensitivity(ScanSensitivityOption.HIGH)
        settingsRepo.setMinBarcodeSizePercent(85) // clamps to 40
        settingsRepo.setScanAreaMode(ScanAreaModeOption.SCAN_REGION)
        settingsRepo.setScanRegionGeometry(0.10f, 0.90f, -0.90f) // clamps 0.40, 0.22, -0.22
        settingsRepo.setScannerFrameStyle(ScannerFrameStyleOption.ROUNDED)
        settingsRepo.setCameraResolution(CameraResolutionOption.HIGH_1080P)
        settingsRepo.setFrameProcessingFps(99) // clamps to 20
        settingsRepo.setDefaultExportFormat(QrExportFormatOption.SVG)
        settingsRepo.setHistoryRetentionDays(30)
        settingsRepo.setHistoryMaxItems(500)
        settingsRepo.setLinkOpeningMode(LinkOpeningModeOption.IN_APP_PREVIEW_SHEET)
        settingsRepo.setClipboardPrivacyMode(ClipboardPrivacyModeOption.AUTO_COPY_SAFE)
        settingsRepo.setAccentColor(AccentColorOption.MINT_EMERALD)
        settingsRepo.setDockTabOrder(DockTabOrderOption.HISTORY_SCAN_CREATE)
        settingsRepo.setDefaultStartupTab(PrimaryDockTab.HISTORY)
        settingsRepo.setNavigationLayoutMode(NavigationLayoutModeOption.COMPACT_RAIL)
        settingsRepo.setFontStyle(AppFontStyleOption.MONOSPACE)
        settingsRepo.setOfflineOnlyMode(true)
        settingsRepo.setNetworkLookupPolicy(NetworkLookupPolicyOption.WIFI_ONLY)

        val reloaded = SettingsRepository(appContext).currentSnapshot
        assertEquals(ScanSensitivityOption.HIGH, reloaded.scanSensitivity)
        assertEquals(40, reloaded.minBarcodeSizePercent)
        assertEquals(ScanAreaModeOption.SCAN_REGION, reloaded.scanAreaMode)
        assertEquals(0.40f, reloaded.scanRegionScale, 0.001f)
        assertEquals(0.22f, reloaded.scanRegionOffsetX, 0.001f)
        assertEquals(-0.22f, reloaded.scanRegionOffsetY, 0.001f)
        assertEquals(ScannerFrameStyleOption.ROUNDED, reloaded.scannerFrameStyle)
        assertEquals(CameraResolutionOption.HIGH_1080P, reloaded.cameraResolution)
        assertEquals(20, reloaded.frameProcessingFps)
        assertEquals(QrExportFormatOption.SVG, reloaded.defaultExportFormat)
        assertEquals(30, reloaded.historyRetentionDays)
        assertEquals(500, reloaded.historyMaxItems)
        assertEquals(LinkOpeningModeOption.IN_APP_PREVIEW_SHEET, reloaded.linkOpeningMode)
        assertEquals(ClipboardPrivacyModeOption.AUTO_COPY_SAFE, reloaded.clipboardPrivacyMode)
        assertEquals(AccentColorOption.MINT_EMERALD, reloaded.accentColor)
        assertEquals(DockTabOrderOption.HISTORY_SCAN_CREATE, reloaded.dockTabOrder)
        assertEquals(PrimaryDockTab.HISTORY, reloaded.defaultStartupTab)
        assertEquals(NavigationLayoutModeOption.COMPACT_RAIL, reloaded.navigationLayoutMode)
        assertEquals(AppFontStyleOption.MONOSPACE, reloaded.fontStyle)
        assertTrue(reloaded.offlineOnlyMode)
        assertEquals(NetworkLookupPolicyOption.WIFI_ONLY, reloaded.networkLookupPolicy)

        // JSON export + reset + import round-trip
        val exported = settingsRepo.exportToJson()
        settingsRepo.setWelcomeCompleted(true)
        settingsRepo.resetAllToDefaults(preserveWelcome = true)
        assertTrue(settingsRepo.currentSnapshot.hasCompletedWelcome)
        assertEquals(AccentColorOption.ELECTRIC_YELLOW, settingsRepo.currentSnapshot.accentColor)
        assertFalse(settingsRepo.currentSnapshot.offlineOnlyMode)

        settingsRepo.importFromJson(exported)
        assertEquals(AccentColorOption.MINT_EMERALD, settingsRepo.currentSnapshot.accentColor)
        assertEquals(NavigationLayoutModeOption.COMPACT_RAIL, settingsRepo.currentSnapshot.navigationLayoutMode)
        assertTrue(settingsRepo.currentSnapshot.offlineOnlyMode)
    }

    @Test
    fun `performance profiles configure camera decoder and motion presets`() = runBlocking {
        settingsRepo.applyPerformanceProfile(PerformanceProfileOption.BATTERY_SAVER)
        val battery = settingsRepo.currentSnapshot
        assertEquals(CameraResolutionOption.BATTERY_480P, battery.cameraResolution)
        assertEquals(5, battery.frameProcessingFps)
        assertEquals(0, battery.autoZoomThresholdPercent)
        assertTrue(battery.reducedMotion)

        settingsRepo.applyPerformanceProfile(PerformanceProfileOption.HIGH_PERFORMANCE)
        val fast = settingsRepo.currentSnapshot
        assertEquals(CameraResolutionOption.HIGH_1080P, fast.cameraResolution)
        assertEquals(20, fast.frameProcessingFps)
        assertEquals(ScanSensitivityOption.HIGH, fast.scanSensitivity)
        assertEquals(DecoderModeOption.HYBRID, fast.decoderMode)

        settingsRepo.applyPerformanceProfile(PerformanceProfileOption.COMPATIBILITY)
        val compat = settingsRepo.currentSnapshot
        assertEquals(DecoderModeOption.ZXING_ONLY, compat.decoderMode)
        assertFalse(compat.cameraStabilizationEnabled)
    }

    @Test
    fun `sqlite retention limit and batch session operations preserve favorites`() {
        val sessionId = sqliteHelper.insertBatchSession(
            BatchSessionEntity(name = "Warehouse Run 1", createdMillis = 1700000000000L, notes = "Aisle A")
        )
        assertTrue(sessionId > 0L)
        assertEquals(1, sqliteHelper.queryBatchSessions().size)
        sqliteHelper.updateBatchSession(sessionId, "Warehouse Run 1B", "Updated")
        assertEquals("Warehouse Run 1B", sqliteHelper.queryBatchSessions().first().name)

        val now = 1700000000000L
        val oldTime = now - 40L * 86_400_000L
        sqliteHelper.insertOrReplaceScan(
            ScanRecordEntity(
                rawValue = "https://old-nonfav.local",
                displayTitle = "Old NonFav",
                barcodeFormat = "QR_CODE",
                contentType = "URL",
                timestampMillis = oldTime,
                isFavorite = false
            )
        )
        sqliteHelper.insertOrReplaceScan(
            ScanRecordEntity(
                rawValue = "https://old-fav.local",
                displayTitle = "Old Fav",
                barcodeFormat = "QR_CODE",
                contentType = "URL",
                timestampMillis = oldTime,
                isFavorite = true
            )
        )
        val pruned = sqliteHelper.pruneExpiredScans(maxAgeDays = 30, nowMillis = now)
        assertEquals(1, pruned)
        val remainingAfterPrune = sqliteHelper.queryAllScans()
        assertEquals(1, remainingAfterPrune.size)
        assertEquals("https://old-fav.local", remainingAfterPrune.first().rawValue)

        repeat(4) { idx ->
            sqliteHelper.insertOrReplaceScan(
                ScanRecordEntity(
                    rawValue = "https://limit-$idx.local",
                    displayTitle = "Limit $idx",
                    barcodeFormat = "QR_CODE",
                    contentType = "URL",
                    timestampMillis = now + idx * 1000L,
                    isFavorite = false
                )
            )
        }
        sqliteHelper.enforceMaxScanCount(3)
        val capped = sqliteHelper.queryAllScans()
        assertEquals(3, capped.size)
        assertTrue(capped.any { it.rawValue == "https://old-fav.local" })
    }

    @Test
    fun `full json backup supports export merge deduplication and clean restore`() = runBlocking {
        searchRepo.ensureSeeded()
        val genRepo = com.qrlens.dip.generator.GeneratedCodeRepository(sqliteHelper)
        val backupMgr = HistoryBackupManager(sqliteHelper, historyRepo, genRepo, searchRepo, settingsRepo)

        val t0 = 1700000005000L
        historyRepo.recordScan("https://qrlens.dip/item-1", BarcodeFormatType.QR_CODE, t0)
        historyRepo.recordScan("WIFI:T:WPA;S:LabNet;P:pass1234;;", BarcodeFormatType.QR_CODE, t0 + 1000L)
        settingsRepo.setAccentColor(AccentColorOption.SKY_CYAN)

        val backupJson = backupMgr.buildFullBackupJson()

        // Merge into existing DB: duplicates are skipped
        val mergeSame = backupMgr.mergeImportBackup(backupJson).getOrThrow()
        assertEquals(0, mergeSame.scansImported)
        assertEquals(2, mergeSame.mergedDuplicatesSkipped)

        // Wipe DB & prefs, then merge/restore
        sqliteHelper.deleteAllScans()
        settingsRepo.resetAllToDefaults(preserveWelcome = true)
        val restored = backupMgr.restoreFullBackup(backupJson).getOrThrow()
        assertEquals(2, restored.scansImported)
        assertEquals(AccentColorOption.SKY_CYAN, settingsRepo.currentSnapshot.accentColor)
        assertEquals(2, sqliteHelper.countScans())
    }

    @Test
    fun `url normalizer strips tracking tokens while preserving functional params`() {
        val raw = "https://shop.example.com/item?id=42&utm_source=newsletter&utm_medium=email&fbclid=abc&sort=price&gclid=xyz"
        val res = UrlNormalizer.normalize(raw)
        assertTrue(res.isHttps)
        assertEquals("shop.example.com", res.host)
        assertEquals("/item", res.path)
        assertEquals(4, res.strippedParamCount)
        assertEquals("https://shop.example.com/item?id=42&sort=price", res.cleanUrl)

        val cleanRaw = "https://docs.example.org/guide?page=3"
        val cleanRes = UrlNormalizer.normalize(cleanRaw)
        assertEquals(0, cleanRes.strippedParamCount)
        assertEquals(cleanRaw, cleanRes.cleanUrl)
    }

    @Test
    fun `qr quality advisor warns on low contrast and dense payloads`() {
        val lowContrast = QrQualityAdvisor.analyze(
            content = "https://qrlens.dip",
            foregroundArgb = Color.GRAY,
            backgroundArgb = Color.LTGRAY,
            transparentBg = false,
            errorCorrection = QrErrorCorrection.MEDIUM,
            checkLength = true,
            checkContrast = true
        )
        assertTrue(lowContrast.hasLowContrast)
        assertNotNull(lowContrast.contrastWarning)
        assertFalse(lowContrast.isHighDensity)

        val densePayload = "A".repeat(320)
        val denseReport = QrQualityAdvisor.analyze(
            content = densePayload,
            foregroundArgb = Color.BLACK,
            backgroundArgb = Color.WHITE,
            transparentBg = false,
            errorCorrection = QrErrorCorrection.HIGH,
            checkLength = true,
            checkContrast = false
        )
        assertFalse(denseReport.hasLowContrast)
        assertNull(denseReport.contrastWarning)
        assertTrue(denseReport.isHighDensity)
        assertNotNull(denseReport.densityWarning)
    }

    @Test
    fun `result view model formats copy modes and detects sensitive payloads`() = runBlocking {
        settingsRepo.setCopyFormat(CopyFormatOption.LABELED)
        val vm = ResultViewModel(
            initialRecordId = -1L,
            initialRawValue = "WIFI:T:WPA;S:GuestNet;P:Secret99;;",
            initialFormatName = BarcodeFormatType.QR_CODE.name,
            initialTimestampMillis = 1700000000000L,
            historyRepository = historyRepo,
            searchEngineRepository = searchRepo,
            settingsRepository = settingsRepo
        )
        val collectorJob = launch { vm.uiState.collect {} }
        try {
            val deadline = System.currentTimeMillis() + 2000L
            while (!vm.uiState.value.isSensitiveContent && System.currentTimeMillis() < deadline) {
                kotlinx.coroutines.delay(25)
            }
            assertTrue(vm.uiState.value.isSensitiveContent)
            assertTrue(vm.uiState.value.autoLabel.contains("GuestNet"))
            val labeledCopy = vm.formatValueForCopy()
            assertTrue(labeledCopy.contains("Wi-Fi • GuestNet"))
            assertTrue(labeledCopy.contains("SSID: GuestNet"))
            assertTrue(labeledCopy.contains("Password: Secret99"))
        } finally {
            collectorJob.cancel()
        }
    }

    @Test
    fun `barcode scanner engine zxing mode decodes generated qr offline`() {
        val engine = BarcodeScannerEngine()
        try {
            val bmp = QrCodeEncoder.encodeQrBitmap(
                content = "QRLENS-DIP-OFFLINE-CHECK",
                sizePx = 400,
                foregroundColor = Color.BLACK,
                backgroundColor = Color.WHITE
            ).getOrThrow()
            val codes = engine.decodeBitmap(bmp, setOf(BarcodeFormatType.QR_CODE))
            assertEquals(1, codes.size)
            assertEquals("QRLENS-DIP-OFFLINE-CHECK", codes.first().rawValue)
        } finally {
            engine.close()
        }
    }

    @Test
    fun `settings screen search filters preferences and shows empty state for unknown query`() {
        val vm = SettingsViewModel(
            settingsRepository = settingsRepo,
            searchEngineRepository = searchRepo,
            historyRepository = historyRepo,
            sqliteHelper = sqliteHelper,
            appContext = appContext
        )
        composeRule.setContent {
            QRLensTheme {
                SettingsScreen(
                    viewModel = vm,
                    onNavigateBack = {},
                    onOpenSearchEngines = {},
                    onOpenHelp = {},
                    onOpenAbout = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_search_input").assertIsDisplayed().performTextInput("reset")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_reset_all_row").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_search_input").performTextInput("_nonexistent_xyz")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No matching settings").assertIsDisplayed()
    }

    @Test
    fun `compact rail layout mode and custom tab order render functional navigation rail`() {
        val container = AppContainer(appContext)
        composeRule.setContent {
            QRLensTheme(accentColor = AccentColorOption.VIOLET_SPARK) {
                QRLensAppRoot(
                    container = container,
                    userPreferences = UserPreferences(
                        hasCompletedWelcome = true,
                        reducedMotion = true,
                        dockTabOrder = DockTabOrderOption.HISTORY_SCAN_CREATE,
                        defaultStartupTab = PrimaryDockTab.SCAN,
                        navigationLayoutMode = NavigationLayoutModeOption.COMPACT_RAIL
                    )
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dock_nav_history").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").assertIsDisplayed()
    }
}
