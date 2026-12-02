package com.qrlens.dip

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qrlens.dip.annotations.AnnotationEditorScreen
import com.qrlens.dip.annotations.AnnotationViewModel
import com.qrlens.dip.export.CsvExportScreen
import com.qrlens.dip.generator.GeneratorViewModel
import com.qrlens.dip.generator.QrGeneratorScreen
import com.qrlens.dip.generator.QrPreviewScreen
import com.qrlens.dip.history.HistoryScreen
import com.qrlens.dip.history.HistoryViewModel
import com.qrlens.dip.history.QrCompareScreen
import com.qrlens.dip.navigation.AppDestination
import com.qrlens.dip.navigation.PrimaryDockTab
import com.qrlens.dip.result.ResultViewModel
import com.qrlens.dip.result.ScanResultScreen
import com.qrlens.dip.scanner.ScanImageScreen
import com.qrlens.dip.scanner.ScannerEvent
import com.qrlens.dip.scanner.ScannerScreen
import com.qrlens.dip.scanner.ScannerViewModel
import com.qrlens.dip.search.CustomSearchEnginesScreen
import com.qrlens.dip.settings.AboutScreen
import com.qrlens.dip.settings.AnimationIntensityOption
import com.qrlens.dip.settings.HelpScreen
import com.qrlens.dip.settings.NavigationLayoutModeOption
import com.qrlens.dip.settings.SettingsScreen
import com.qrlens.dip.settings.SettingsViewModel
import com.qrlens.dip.settings.UserPreferences
import com.qrlens.dip.ui.components.HollowMorphNavBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.motion.rememberIsReducedMotion
import com.qrlens.dip.ui.theme.QRLensTheme
import com.qrlens.dip.ui.theme.isEffectiveDarkTheme
import com.qrlens.dip.welcome.WelcomeScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class MainActivity : ComponentActivity() {

    private val incomingSharedUris = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        val container = (application as QRLensApplication).container
        setContent {
            val loadedPrefs by container.settingsRepository.preferences
                .collectAsStateWithLifecycle(initialValue = container.settingsRepository.currentSnapshot)
            val sharedUris by incomingSharedUris.collectAsStateWithLifecycle()
            val isDark = isEffectiveDarkTheme(loadedPrefs.themeMode)

            SideEffect {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = style,
                    navigationBarStyle = style
                )
            }

            QRLensTheme(
                themeMode = loadedPrefs.themeMode,
                textScale = loadedPrefs.textScale,
                accentColor = loadedPrefs.accentColor,
                fontStyle = loadedPrefs.fontStyle,
                highContrastMode = loadedPrefs.highContrastMode
            ) {
                QRLensAppRoot(
                    container = container,
                    userPreferences = loadedPrefs,
                    sharedImageUris = sharedUris,
                    onConsumeSharedImageUris = { incomingSharedUris.value = emptyList() }
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        val container = (application as? QRLensApplication)?.container ?: return
        if (container.settingsRepository.currentSnapshot.autoClearTempCacheOnExit) {
            lifecycleScope.launch(Dispatchers.IO) {
                runCatching { container.sqliteHelper.clearTempCacheFiles() }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val uris = when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                listOfNotNull(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?.filterNotNull()
                    .orEmpty()
            }
            else -> emptyList()
        }
        if (uris.isNotEmpty()) {
            incomingSharedUris.value = uris
        }
    }
}

private fun destinationBackStackSaver(fallbackStart: AppDestination) =
    listSaver<SnapshotStateList<AppDestination>, String>(
        save = { stack -> stack.map(AppDestination::serializeDestination) },
        restore = { serialized ->
            val restored = serialized.mapNotNull(AppDestination::deserializeDestination)
            mutableStateListOf<AppDestination>().apply {
                addAll(restored.ifEmpty { listOf(fallbackStart) })
            }
        }
    )

@Composable
fun QRLensAppRoot(
    container: AppContainer,
    userPreferences: UserPreferences = container.settingsRepository.currentSnapshot,
    sharedImageUris: List<Uri> = emptyList(),
    onConsumeSharedImageUris: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val systemReducedMotion = rememberIsReducedMotion(userPreferences.reducedMotion)
    val reducedMotion = systemReducedMotion || userPreferences.animationIntensity != AnimationIntensityOption.FULL

    val scannerViewModel: ScannerViewModel = viewModel(
        factory = ScannerViewModel.Factory(
            scannerEngine = container.scannerEngine,
            historyRepository = container.historyRepository,
            settingsRepository = container.settingsRepository,
            feedbackManager = container.feedbackManager,
            appContext = context
        )
    )
    val generatorViewModel: GeneratorViewModel = viewModel(
        factory = GeneratorViewModel.Factory(
            prefillText = "",
            prefillType = "TEXT",
            settingsRepository = container.settingsRepository,
            generatedCodeRepository = container.generatedCodeRepository
        )
    )
    val historyViewModel: HistoryViewModel = viewModel(
        factory = HistoryViewModel.Factory(
            historyRepository = container.historyRepository,
            settingsRepository = container.settingsRepository
        )
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            settingsRepository = container.settingsRepository,
            searchEngineRepository = container.searchEngineRepository,
            historyRepository = container.historyRepository,
            generatedCodeRepository = container.generatedCodeRepository,
            sqliteHelper = container.sqliteHelper,
            historyBackupManager = container.historyBackupManager,
            appContext = context
        )
    )

    val startDest = remember(userPreferences.hasCompletedWelcome) {
        if (userPreferences.hasCompletedWelcome) AppDestination.MainPager() else AppDestination.Welcome
    }
    val backStack = rememberSaveable(saver = destinationBackStackSaver(startDest)) {
        mutableStateListOf<AppDestination>(startDest)
    }

    val orderedTabs = remember(userPreferences.dockTabOrder) {
        userPreferences.dockTabOrder.tabs
    }
    var currentDockTabName by rememberSaveable { mutableStateOf(userPreferences.defaultStartupTab.name) }
    val currentDockTab = remember(currentDockTabName, userPreferences.defaultStartupTab) {
        PrimaryDockTab.entries.firstOrNull { it.name == currentDockTabName } ?: userPreferences.defaultStartupTab
    }
    var requestedPagerTab by remember { mutableStateOf<PrimaryDockTab?>(null) }

    var isVaultUnlocked by rememberSaveable { mutableStateOf(!userPreferences.appLockEnabled) }
    var lastAppLockEnabled by remember { mutableStateOf(userPreferences.appLockEnabled) }
    LaunchedEffect(userPreferences.appLockEnabled) {
        if (userPreferences.appLockEnabled != lastAppLockEnabled) {
            lastAppLockEnabled = userPreferences.appLockEnabled
            isVaultUnlocked = !userPreferences.appLockEnabled
        }
    }

    fun navigateTo(dest: AppDestination) {
        if (backStack.lastOrNull() != dest) {
            backStack.add(dest)
        }
    }

    fun popBack() {
        if (backStack.size > 1) {
            val removed = backStack.removeAt(backStack.lastIndex)
            if (removed is AppDestination.ScanResult && backStack.lastOrNull() is AppDestination.MainPager) {
                if (currentDockTab == PrimaryDockTab.SCAN) {
                    scannerViewModel.onReturnToScanner()
                }
            }
        }
    }

    fun popToMainPager(tab: PrimaryDockTab) {
        currentDockTabName = tab.name
        requestedPagerTab = tab
        val mainIdx = backStack.indexOfLast { it is AppDestination.MainPager }
        if (mainIdx >= 0) {
            while (backStack.size - 1 > mainIdx) {
                backStack.removeAt(backStack.lastIndex)
            }
        } else {
            backStack.clear()
            backStack.add(AppDestination.MainPager(tab.name))
        }
    }

    LaunchedEffect(sharedImageUris) {
        if (sharedImageUris.isNotEmpty()) {
            scannerViewModel.pauseScanning()
            scannerViewModel.enqueueSharedImageUris(context, sharedImageUris)
            onConsumeSharedImageUris()
            if (backStack.none { it is AppDestination.MainPager }) {
                backStack.clear()
                backStack.add(AppDestination.MainPager(PrimaryDockTab.SCAN.name))
            }
            navigateTo(AppDestination.ScanImage)
        }
    }

    LaunchedEffect(scannerViewModel) {
        scannerViewModel.events.collect { event ->
            when (event) {
                is ScannerEvent.OpenScanResult -> {
                    navigateTo(
                        AppDestination.ScanResult(
                            recordId = event.recordId,
                            rawValue = event.rawValue,
                            formatName = event.formatName,
                            timestampMillis = event.timestampMillis,
                            multiCodesJson = event.multiCodesJson,
                            scanLatencyMs = event.scanLatencyMs
                        )
                    )
                }
            }
        }
    }

    val currentDest = backStack.lastOrNull() ?: startDest

    BackHandler(enabled = backStack.size > 1) {
        popBack()
    }

    val rootBg = MaterialTheme.colorScheme.background

    AnimatedContent(
        targetState = currentDest,
        transitionSpec = {
            when {
                userPreferences.animationIntensity == AnimationIntensityOption.MINIMAL ->
                    fadeIn(tween(1)) togetherWith fadeOut(tween(1))
                reducedMotion ->
                    fadeIn(tween(110)) togetherWith fadeOut(tween(110))
                else -> {
                    val isPop = targetState is AppDestination.MainPager && initialState !is AppDestination.Welcome
                    if (isPop) {
                        fadeIn(tween(200)) togetherWith
                            (fadeOut(tween(180)) + slideOutVertically(tween(180)) { it / 14 })
                    } else {
                        (fadeIn(tween(210)) + scaleIn(initialScale = 0.96f, animationSpec = tween(210))) togetherWith
                            fadeOut(tween(160))
                    }
                }
            }
        },
        label = "qrlens_route_transition",
        modifier = Modifier
            .fillMaxSize()
            .background(rootBg)
    ) { destination ->
        when (destination) {
            AppDestination.Welcome -> {
                WelcomeScreen(
                    reducedMotion = reducedMotion,
                    onGetStarted = {
                        settingsViewModel.setWelcomeCompleted(true)
                        val startup = userPreferences.defaultStartupTab
                        currentDockTabName = startup.name
                        backStack.clear()
                        backStack.add(AppDestination.MainPager(startup.name))
                    }
                )
            }

            is AppDestination.MainPager -> {
                val initialPageIndex = remember(orderedTabs) {
                    orderedTabs.indexOf(currentDockTab).coerceIn(0, orderedTabs.lastIndex)
                }
                val pagerState = rememberPagerState(
                    initialPage = initialPageIndex,
                    pageCount = { orderedTabs.size }
                )
                val scannerUiState by scannerViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(orderedTabs) {
                    val targetIdx = orderedTabs.indexOf(currentDockTab).coerceIn(0, orderedTabs.lastIndex)
                    if (pagerState.currentPage != targetIdx) {
                        pagerState.scrollToPage(targetIdx)
                    }
                }

                LaunchedEffect(requestedPagerTab, orderedTabs) {
                    val target = requestedPagerTab ?: return@LaunchedEffect
                    requestedPagerTab = null
                    val targetIdx = orderedTabs.indexOf(target).coerceIn(0, orderedTabs.lastIndex)
                    if (reducedMotion) {
                        pagerState.scrollToPage(targetIdx)
                    } else {
                        pagerState.animateScrollToPage(targetIdx)
                    }
                }

                LaunchedEffect(pagerState.settledPage, orderedTabs) {
                    val settledTab = orderedTabs[pagerState.settledPage.coerceIn(0, orderedTabs.lastIndex)]
                    currentDockTabName = settledTab.name
                    if (settledTab == PrimaryDockTab.SCAN) {
                        scannerViewModel.onReturnToScanner()
                    } else {
                        scannerViewModel.pauseScanning()
                    }
                }

                val startupIdx = orderedTabs.indexOf(userPreferences.defaultStartupTab).coerceIn(0, orderedTabs.lastIndex)
                val scanIdx = orderedTabs.indexOf(PrimaryDockTab.SCAN).coerceIn(0, orderedTabs.lastIndex)

                BackHandler(enabled = pagerState.currentPage != startupIdx) {
                    coroutineScope.launch {
                        if (reducedMotion) {
                            pagerState.scrollToPage(startupIdx)
                        } else {
                            pagerState.animateScrollToPage(startupIdx)
                        }
                    }
                }

                val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val continuousPosition = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (orderedTabs.size - 1).toFloat())
                val activeTab = orderedTabs[pagerState.currentPage.coerceIn(0, orderedTabs.lastIndex)]
                val isCameraActive = (activeTab == PrimaryDockTab.SCAN ||
                    (pagerState.isScrollInProgress && abs(continuousPosition - scanIdx) < 0.85f)) &&
                    currentDest is AppDestination.MainPager

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(rootBg)
                ) {
                    val useSideRail = userPreferences.navigationLayoutMode == NavigationLayoutModeOption.COMPACT_RAIL ||
                        (userPreferences.navigationLayoutMode == NavigationLayoutModeOption.AUTO_ADAPTIVE && maxWidth >= 720.dp)
                    val bottomDockInset = if (useSideRail) navBarBottomPadding else 76.dp + navBarBottomPadding

                    @Composable
                    fun MainPagerContent(pagerModifier: Modifier) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = pagerModifier
                        ) { pageIndex ->
                            val tabForPage = orderedTabs[pageIndex.coerceIn(0, orderedTabs.lastIndex)]
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                            ) {
                                when (tabForPage) {
                                    PrimaryDockTab.CREATE -> QrGeneratorScreen(
                                        viewModel = generatorViewModel,
                                        bottomDockInset = bottomDockInset,
                                        onOpenSettings = {
                                            scannerViewModel.pauseScanning()
                                            navigateTo(AppDestination.Settings)
                                        },
                                        onOpenPreview = { content, title, fgArgb, bgArgb, ecName, formatName ->
                                            navigateTo(
                                                AppDestination.QrPreview(
                                                    content = content,
                                                    title = title,
                                                    foregroundArgb = fgArgb,
                                                    backgroundArgb = bgArgb,
                                                    errorCorrectionName = ecName,
                                                    barcodeFormatName = formatName
                                                )
                                            )
                                        }
                                    )

                                    PrimaryDockTab.SCAN -> ScannerScreen(
                                        viewModel = scannerViewModel,
                                        isCameraActive = isCameraActive,
                                        bottomDockInset = bottomDockInset,
                                        reducedMotion = reducedMotion,
                                        onOpenScanImage = {
                                            scannerViewModel.pauseScanning()
                                            scannerViewModel.clearImageScanState()
                                            navigateTo(AppDestination.ScanImage)
                                        },
                                        onOpenSettings = {
                                            scannerViewModel.pauseScanning()
                                            navigateTo(AppDestination.Settings)
                                        },
                                        onOpenHelp = {
                                            scannerViewModel.pauseScanning()
                                            navigateTo(AppDestination.Help)
                                        }
                                    )

                                    PrimaryDockTab.HISTORY -> HistoryScreen(
                                        viewModel = historyViewModel,
                                        bottomDockInset = bottomDockInset,
                                        isVaultUnlocked = isVaultUnlocked,
                                        onUnlockVault = { isVaultUnlocked = true },
                                        onOpenSettings = {
                                            scannerViewModel.pauseScanning()
                                            navigateTo(AppDestination.Settings)
                                        },
                                        onOpenRecord = { record ->
                                            navigateTo(
                                                AppDestination.ScanResult(
                                                    recordId = record.id,
                                                    rawValue = record.rawValue,
                                                    formatName = record.barcodeFormat,
                                                    timestampMillis = record.timestampMillis
                                                )
                                            )
                                        },
                                        onOpenAnnotationEditor = { recordId ->
                                            navigateTo(AppDestination.AnnotationEditor(recordId))
                                        },
                                        onOpenCsvExport = { ids, scope ->
                                            navigateTo(
                                                AppDestination.CsvExport(
                                                    selectedIdsCsv = ids.joinToString(","),
                                                    initialScope = scope
                                                )
                                            )
                                        },
                                        onCompareScans = { firstId, secondId ->
                                            navigateTo(AppDestination.QrCompare(firstId, secondId))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (useSideRail) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.fillMaxHeight().statusBarsPadding()
                            ) {
                                Spacer(modifier = Modifier.weight(1f))
                                orderedTabs.forEachIndexed { idx, tab ->
                                    val selected = pagerState.currentPage == idx
                                    val icon = when (tab) {
                                        PrimaryDockTab.CREATE -> QRLensIcons.QrCode2
                                        PrimaryDockTab.SCAN -> if (selected && !scannerUiState.isScanningActive) {
                                            QRLensIcons.Pause
                                        } else {
                                            QRLensIcons.QrCodeScanner
                                        }
                                        PrimaryDockTab.HISTORY -> QRLensIcons.History
                                    }
                                    val tag = when (tab) {
                                        PrimaryDockTab.CREATE -> "dock_nav_create"
                                        PrimaryDockTab.SCAN -> "dock_nav_scan"
                                        PrimaryDockTab.HISTORY -> "dock_nav_history"
                                    }
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            if (tab == PrimaryDockTab.SCAN && activeTab == PrimaryDockTab.SCAN) {
                                                scannerViewModel.toggleScanningPauseResume()
                                            } else {
                                                coroutineScope.launch {
                                                    if (reducedMotion) pagerState.scrollToPage(idx)
                                                    else pagerState.animateScrollToPage(idx)
                                                }
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                            indicatorColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(tag)
                                    )
                                }
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            MainPagerContent(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            MainPagerContent(Modifier.fillMaxSize())

                            HollowMorphNavBar(
                                selectedTab = activeTab,
                                pagerPosition = continuousPosition,
                                isScannerActive = scannerUiState.isScanningActive,
                                reducedMotion = reducedMotion,
                                tabOrder = orderedTabs,
                                onSelectTab = { tab ->
                                    val targetIdx = orderedTabs.indexOf(tab).coerceIn(0, orderedTabs.lastIndex)
                                    coroutineScope.launch {
                                        if (reducedMotion) {
                                            pagerState.scrollToPage(targetIdx)
                                        } else {
                                            pagerState.animateScrollToPage(targetIdx)
                                        }
                                    }
                                },
                                onCenterScanTap = {
                                    scannerViewModel.toggleScanningPauseResume()
                                },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }

            AppDestination.ScanImage -> {
                ScanImageScreen(
                    viewModel = scannerViewModel,
                    onNavigateBack = { popBack() }
                )
            }

            is AppDestination.ScanResult -> {
                val resultVm: ResultViewModel = viewModel(
                    key = "result_${destination.recordId}_${destination.timestampMillis}",
                    factory = ResultViewModel.Factory(
                        recordId = destination.recordId,
                        rawValue = destination.rawValue,
                        formatName = destination.formatName,
                        timestampMillis = destination.timestampMillis,
                        scanLatencyMs = destination.scanLatencyMs,
                        historyRepository = container.historyRepository,
                        searchEngineRepository = container.searchEngineRepository,
                        settingsRepository = container.settingsRepository
                    )
                )
                ScanResultScreen(
                    viewModel = resultVm,
                    multiCodesJson = destination.multiCodesJson,
                    reducedMotion = reducedMotion,
                    onNavigateBack = { popBack() },
                    onOpenAnnotationEditor = { recordId ->
                        navigateTo(AppDestination.AnnotationEditor(recordId))
                    },
                    onOpenGeneratorWithPayload = { payload, type ->
                        generatorViewModel.applyPrefill(payload, type)
                        popToMainPager(PrimaryDockTab.CREATE)
                    },
                    onOpenSearchEngines = {
                        navigateTo(AppDestination.CustomSearchEngines)
                    }
                )
            }

            is AppDestination.QrPreview -> {
                QrPreviewScreen(
                    content = destination.content,
                    title = destination.title,
                    initialForegroundArgb = destination.foregroundArgb,
                    initialBackgroundArgb = destination.backgroundArgb,
                    initialErrorCorrectionName = destination.errorCorrectionName,
                    barcodeFormatName = destination.barcodeFormatName,
                    generatedCodeRepository = container.generatedCodeRepository,
                    settingsRepository = container.settingsRepository,
                    onNavigateBack = { popBack() }
                )
            }

            is AppDestination.AnnotationEditor -> {
                val annVm: AnnotationViewModel = viewModel(
                    key = "ann_${destination.recordId}",
                    factory = AnnotationViewModel.Factory(
                        recordId = destination.recordId,
                        historyRepository = container.historyRepository
                    )
                )
                AnnotationEditorScreen(
                    viewModel = annVm,
                    onNavigateBack = { popBack() }
                )
            }

            is AppDestination.CsvExport -> {
                val ids = destination.selectedIdsCsv
                    .split(',')
                    .mapNotNull { it.toLongOrNull() }
                CsvExportScreen(
                    historyViewModel = historyViewModel,
                    historyRepository = container.historyRepository,
                    settingsRepository = container.settingsRepository,
                    selectedIdsArg = ids,
                    initialScopeName = destination.initialScope,
                    onNavigateBack = { popBack() }
                )
            }

            is AppDestination.QrCompare -> {
                QrCompareScreen(
                    firstRecordId = destination.firstRecordId,
                    secondRecordId = destination.secondRecordId,
                    historyRepository = container.historyRepository,
                    onNavigateBack = { popBack() }
                )
            }

            AppDestination.Settings -> {
                LaunchedEffect(Unit) {
                    settingsViewModel.refreshStorageStats()
                }
                SettingsScreen(
                    viewModel = settingsViewModel,
                    onNavigateBack = { popBack() },
                    onOpenSearchEngines = { navigateTo(AppDestination.CustomSearchEngines) },
                    onOpenHelp = { navigateTo(AppDestination.Help) },
                    onOpenAbout = { navigateTo(AppDestination.About) }
                )
            }

            AppDestination.CustomSearchEngines -> {
                CustomSearchEnginesScreen(
                    viewModel = settingsViewModel,
                    onNavigateBack = { popBack() }
                )
            }

            AppDestination.Help -> {
                HelpScreen(onNavigateBack = { popBack() })
            }

            AppDestination.About -> {
                AboutScreen(
                    onNavigateBack = { popBack() },
                    onReplayWelcome = { navigateTo(AppDestination.Welcome) }
                )
            }
        }
    }
}
