package com.qrlens.dip.scanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.camera.CameraDiagnosticsSnapshot
import com.qrlens.dip.ui.theme.MonoCodeStyle
import java.util.Locale

@Composable
fun CameraDiagnosticsDialog(
    diagnostics: CameraDiagnosticsSnapshot,
    autoFlashActive: Boolean,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Live Camera Diagnostics",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiagnosticRow("Camera State", diagnostics.cameraStateLabel)
                    DiagnosticRow("Active Camera", diagnostics.cameraSide)
                    DiagnosticRow("Analysis Frame", diagnostics.resolutionLabel)
                    DiagnosticRow("Frame Rate", "${diagnostics.measuredFps} / ${diagnostics.targetFps} FPS target")
                    DiagnosticRow("Decoder Engine", diagnostics.engineUsed)
                    DiagnosticRow("Last Decode Latency", if (diagnostics.lastLatencyMs > 0L) "${diagnostics.lastLatencyMs} ms" else "Idle")
                    DiagnosticRow("Ambient Luma (0–255)", "${diagnostics.averageLuma}")
                    DiagnosticRow(
                        "Orientation (S / D / F)",
                        "${diagnostics.sensorOrientationDeg}° / ${diagnostics.deviceOrientationDeg}° / ${diagnostics.imageRotationDeg}°"
                    )
                    DiagnosticRow("Zoom Range", diagnostics.zoomRangeText)
                    DiagnosticRow(
                        "Optical Ceiling",
                        if (diagnostics.opticalZoomMax > 1.05f) {
                            String.format(Locale.US, "Up to %.1fx Optical", diagnostics.opticalZoomMax)
                        } else {
                            "1.0x Native • Digital above"
                        }
                    )
                    DiagnosticRow("Focus Lock", if (diagnostics.focusLocked) "Locked until tap" else "Auto-cancel (3s)")
                    DiagnosticRow("AE Exposure Lock", if (diagnostics.aeLocked) "Locked" else "Auto")
                    DiagnosticRow(
                        "Stabilization",
                        when {
                            !diagnostics.stabilizationEnabled -> "Off"
                            diagnostics.supportsOis -> "Video + OIS Ready"
                            else -> "Video Enabled"
                        }
                    )
                    DiagnosticRow("Auto Flashlight", if (autoFlashActive) "Active (Low light)" else "Standby")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MonoCodeStyle, fontWeight = FontWeight.SemiBold)
    }
}
