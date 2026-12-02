package com.qrlens.dip.history

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.result.ResultIntentDispatcher
import com.qrlens.dip.ui.components.ContentTypeBadge
import com.qrlens.dip.ui.components.FormatChip
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.ElectricYellow
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.SuccessGreen
import com.qrlens.dip.ui.theme.WarningYellow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

data class ScanComparisonSummary(
    val exactMatch: Boolean,
    val sameFormat: Boolean,
    val sameType: Boolean,
    val commonPrefixLength: Int,
    val differingLines: List<Pair<Int, Pair<String, String>>>
)

object ScanComparisonAnalyzer {
    fun analyze(a: ScanRecordEntity, b: ScanRecordEntity): ScanComparisonSummary {
        val rawA = a.rawValue
        val rawB = b.rawValue
        val exactMatch = rawA == rawB
        val minLen = minOf(rawA.length, rawB.length)
        var prefix = 0
        while (prefix < minLen && rawA[prefix] == rawB[prefix]) {
            prefix++
        }
        val linesA = rawA.lines()
        val linesB = rawB.lines()
        val maxLines = maxOf(linesA.size, linesB.size)
        val diffs = buildList {
            for (idx in 0 until maxLines) {
                val la = linesA.getOrElse(idx) { "" }
                val lb = linesB.getOrElse(idx) { "" }
                if (la != lb) {
                    add((idx + 1) to (la to lb))
                }
            }
        }
        return ScanComparisonSummary(
            exactMatch = exactMatch,
            sameFormat = a.barcodeFormat == b.barcodeFormat,
            sameType = a.contentType == b.contentType,
            commonPrefixLength = prefix,
            differingLines = diffs
        )
    }
}

@Composable
fun QrCompareScreen(
    firstRecordId: Long,
    secondRecordId: Long,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var recordA by remember { mutableStateOf<ScanRecordEntity?>(null) }
    var recordB by remember { mutableStateOf<ScanRecordEntity?>(null) }
    var swapped by remember { mutableStateOf(false) }

    LaunchedEffect(firstRecordId, secondRecordId) {
        recordA = historyRepository.getScan(firstRecordId)
        recordB = historyRepository.getScan(secondRecordId)
    }

    val left = if (swapped) recordB else recordA
    val right = if (swapped) recordA else recordB

    BackHandler { onNavigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MinimalHeaderBar(
                title = "Compare Scans",
                onBack = onNavigateBack,
                backTestTag = "compare_back_button",
                trailingContent = {
                    IconButton(
                        onClick = { swapped = !swapped },
                        modifier = Modifier.testTag("compare_swap_button")
                    ) {
                        Icon(
                            imageVector = QRLensIcons.CompareArrows,
                            contentDescription = "Swap scans",
                            tint = ElectricYellow
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            val isWide = maxWidth >= 660.dp

            if (left == null || right == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Unable to load selected scan records.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val summary = remember(left, right) { ScanComparisonAnalyzer.analyze(left, right) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 820.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = if (summary.exactMatch) {
                            SuccessGreen.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(
                            1.dp,
                            if (summary.exactMatch) SuccessGreen.copy(alpha = 0.6f) else ElectricYellow.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compare_status_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (summary.exactMatch) QRLensIcons.CheckCircle else QRLensIcons.CompareArrows,
                                contentDescription = null,
                                tint = if (summary.exactMatch) SuccessGreen else WarningYellow,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = if (summary.exactMatch) "Exact Payload Match" else "Payloads Differ",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append(if (summary.sameFormat) "Same format" else "Different formats")
                                        append(" • ")
                                        append(if (summary.sameType) "Same type" else "Different types")
                                        if (!summary.exactMatch) {
                                            append(" • Common prefix: ${summary.commonPrefixLength} chars")
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CompareRecordCard(
                                label = "SCAN A",
                                record = left,
                                onCopy = {
                                    ResultIntentDispatcher.copyToClipboard(context, "Scan A", left.rawValue)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Copied Scan A") }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            CompareRecordCard(
                                label = "SCAN B",
                                record = right,
                                onCopy = {
                                    ResultIntentDispatcher.copyToClipboard(context, "Scan B", right.rawValue)
                                    coroutineScope.launch { snackbarHostState.showSnackbar("Copied Scan B") }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        CompareRecordCard(
                            label = "SCAN A",
                            record = left,
                            onCopy = {
                                ResultIntentDispatcher.copyToClipboard(context, "Scan A", left.rawValue)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Copied Scan A") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        CompareRecordCard(
                            label = "SCAN B",
                            record = right,
                            onCopy = {
                                ResultIntentDispatcher.copyToClipboard(context, "Scan B", right.rawValue)
                                coroutineScope.launch { snackbarHostState.showSnackbar("Copied Scan B") }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (!summary.exactMatch && summary.differingLines.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "LINE DIFFERENCES (${summary.differingLines.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricYellow,
                                    fontWeight = FontWeight.Bold
                                )
                                summary.differingLines.take(25).forEach { (lineNum, pair) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Line $lineNum",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "- ${pair.first.ifEmpty { "(empty)" }}",
                                            style = MonoCodeStyle,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = "+ ${pair.second.ifEmpty { "(empty)" }}",
                                            style = MonoCodeStyle,
                                            color = SuccessGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }
}

@Composable
private fun CompareRecordCard(
    label: String,
    record: ScanRecordEntity,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateLabel = remember(record.timestampMillis) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(record.timestampMillis))
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = ElectricYellow,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${record.rawValue.length} chars",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ContentTypeBadge(contentType = record.contentTypeEnum())
                FormatChip(format = record.formatEnum(), subtype = record.subtypeEnum())
            }
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SelectionContainer {
                Text(text = record.rawValue, style = MonoCodeStyle)
            }
            OutlinedButton(
                onClick = onCopy,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(QRLensIcons.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy $label", color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
