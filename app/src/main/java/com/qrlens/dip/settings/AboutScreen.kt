package com.qrlens.dip.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.BuildConfig
import com.qrlens.dip.R
import com.qrlens.dip.billing.FeatureTierManager
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.ElectricYellow

@Composable
fun AboutScreen(
    onNavigateBack: () -> Unit,
    onReplayWelcome: () -> Unit = {}
) {
    BackHandler { onNavigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            MinimalHeaderBar(
                title = "About QRLens",
                onBack = onNavigateBack,
                backTestTag = "about_back_button"
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_qrlens_emblem),
                    contentDescription = "QRLens icon",
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("QRLens", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(QRLensIcons.Security, contentDescription = null, tint = ElectricYellow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Privacy & Security Architecture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = stringResource(R.string.about_privacy_summary),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Platform Compatibility: Requires Android 7.0 (API 24) or higher for Jetpack Compose, CameraX, and hybrid offline ML Kit + ZXing decoding. Wi-Fi system network confirmation uses native Android 11+ dialogs on modern devices and Wi-Fi suggestion/settings fallback on Android 7–10.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(QRLensIcons.Speed, contentDescription = null, tint = ElectricYellow)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("What's New in v1.2-dev", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = "• Scanner Engine 2.0: 360° orientation normalization, multi-code detection, 0.5x dense-code fallback, Enhanced 360° mirrored/inverted passes, and live yellow bounding-box overlays.\n" +
                                "• Protractor Zoom Dial: Rotary semicircular dial with logarithmic scaling, long-press Precision Mode (0.3x), double-tap 1.0x reset, optical vs digital badges, and haptic detents.\n" +
                                "• Pro Scanner HUD: Quick Scan Mode switcher (All, QR Only, 1D Barcodes, Smart Auto), Continuous Scan Mode, AF Lock chip, Low-Light Torch suggestion, and Camera2 sensor diagnostics.\n" +
                                "• Smart Analytics & Editing: Offline GS1 Application Identifier parser, inline scanned-value editing, History Date Range filters, and History Statistics breakdown.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Included Capabilities (100% Free & Ad-Free)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        FeatureTierManager.unlockedCapabilities.forEach { cap ->
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = QRLensIcons.CheckCircle,
                                    contentDescription = null,
                                    tint = ElectricYellow,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(cap.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = cap.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onReplayWelcome,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("about_replay_welcome_button")
                ) {
                    Text("View Welcome Screen", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
