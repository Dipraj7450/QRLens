package com.qrlens.dip.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.ui.components.MinimalHeaderBar
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.ElectricYellow

private data class HelpGuideTopic(
    val title: String,
    val body: String,
    val icon: ImageVector
)

@Composable
fun HelpScreen(
    onNavigateBack: () -> Unit
) {
    val topics = listOf(
        HelpGuideTopic(
            title = "Scanner Engine 2.0 (360° Offline)",
            body = "Hold your device steadily 10–25 cm away from any QR, Data Matrix, Aztec, PDF417, MaxiCode, GS1, or 1D retail/industrial barcode. Use the top Scan Mode chips (All, QR Only, 1D Barcodes, Continuous, 360° Boost) or tap directly on-screen to lock focus & metering.",
            icon = QRLensIcons.QrCodeScanner
        ),
        HelpGuideTopic(
            title = "Protractor Zoom Dial & Gestures",
            body = "Tap the Zoom Dial pill above the navigation bar to open the rotary semicircular dial. Drag along the arc to zoom smoothly between optical and digital range, long-press the dial to toggle 0.3x Precision Mode, double-tap the dial to reset to 1.0x, or swipe down to collapse.",
            icon = QRLensIcons.ZoomIn
        ),
        HelpGuideTopic(
            title = "How to Scan Product & GS1 Barcodes",
            body = "Center 1D barcodes (EAN-8, EAN-13, UPC-A, UPC-E, Code 39, Code 93, Code 128, ITF, Codabar, GS1 DataBar) inside the yellow brackets. Product barcodes display GS1 Mod-10 checksum verification and offline GS1 Application Identifier breakdowns (GTIN, expiry date, batch/lot, serial, weight).",
            icon = QRLensIcons.ViewWeek
        ),
        HelpGuideTopic(
            title = "Scanner & Recognition Troubleshooting",
            body = "If a glossy label or dark tag fails to lock: tap the code directly on-screen to focus, tap the Low-Light Torch suggestion pill, pull down exposure in the swipe-up tray, enable 360° Boost for upside-down/mirrored codes, or open Scan Image for Rotate 90° + Crop Presets.",
            icon = QRLensIcons.Tune
        ),
        HelpGuideTopic(
            title = "How to Scan Images & Clipboard",
            body = "Tap the Photo button on the scanner screen (or share an image directly to QRLens from any app) to decode screenshots and photos offline. You can paste clipboard image URIs, rotate 90°, crop to center/top/bottom, and swipe multi-code results.",
            icon = QRLensIcons.PhotoLibrary
        ),
        HelpGuideTopic(
            title = "Studio Generator & Exports",
            body = "Create QR codes across 15+ categories (URL, Wi-Fi, vCard, MeCard, Email, SMS, Calendar, Geo, Social, App Links, Payment) or 1D barcodes with auto check-digit calculation. Customize colors, gradients, shapes, center logos, SVG/PNG/Gallery export, Print, and Batch ZIP.",
            icon = QRLensIcons.QrCode2
        ),
        HelpGuideTopic(
            title = "Connecting to Wi-Fi via QR Code",
            body = "Scan a Wi-Fi QR code to view its SSID and encryption type. Tap the eye icon to inspect the password safely, or tap Connect Wi-Fi to add the network via Android's confirmation dialog.",
            icon = QRLensIcons.Wifi
        ),
        HelpGuideTopic(
            title = "History Compare, Undo & CSV Export",
            body = "Long-press two items in History and tap the Compare icon in the yellow bar to diff payloads side-by-side. Deleted scans offer an instant Undo bar, and History exports cleanly to UTF-8 CSV with SKU and stock columns.",
            icon = QRLensIcons.CompareArrows
        )
    )

    BackHandler { onNavigateBack() }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        topBar = {
            MinimalHeaderBar(
                title = "Help & Guide",
                onBack = onNavigateBack,
                backTestTag = "help_back_button"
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(topics) { topic ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = topic.icon,
                                contentDescription = null,
                                tint = ElectricYellow
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(topic.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = topic.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
