package com.qrlens.dip

import android.content.Context
import com.qrlens.dip.camera.ScannerFeedbackManager
import com.qrlens.dip.data.QRLensSqliteHelper
import com.qrlens.dip.generator.GeneratedCodeRepository
import com.qrlens.dip.history.HistoryBackupManager
import com.qrlens.dip.history.HistoryRepository
import com.qrlens.dip.scanner.BarcodeScannerEngine
import com.qrlens.dip.search.SearchEngineRepository
import com.qrlens.dip.security.BatchCheckpointStore
import com.qrlens.dip.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sqliteHelper: QRLensSqliteHelper = QRLensSqliteHelper(appContext)
    val historyRepository: HistoryRepository = HistoryRepository(sqliteHelper)
    val generatedCodeRepository: GeneratedCodeRepository = GeneratedCodeRepository(sqliteHelper)
    val searchEngineRepository: SearchEngineRepository = SearchEngineRepository(sqliteHelper)
    val settingsRepository: SettingsRepository = SettingsRepository(appContext)
    val scannerEngine: BarcodeScannerEngine = BarcodeScannerEngine()
    val feedbackManager: ScannerFeedbackManager = ScannerFeedbackManager(appContext)
    val batchCheckpointStore: BatchCheckpointStore = BatchCheckpointStore(appContext)
    val historyBackupManager: HistoryBackupManager = HistoryBackupManager(
        sqliteHelper = sqliteHelper,
        historyRepository = historyRepository,
        generatedCodeRepository = generatedCodeRepository,
        searchEngineRepository = searchEngineRepository,
        settingsRepository = settingsRepository
    )

    init {
        appScope.launch {
            searchEngineRepository.ensureSeeded()
            val snap = settingsRepository.currentSnapshot
            historyRepository.enforceRetentionAndLimit(
                retentionDays = snap.historyRetentionDays,
                maxItems = snap.historyMaxItems
            )
            if (snap.autoClearTempCacheOnExit) {
                sqliteHelper.clearTempCacheFiles()
            }
        }
    }
}
