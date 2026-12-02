package com.qrlens.dip.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.ui.icons.QRLensIcons
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun settingsChipColors(): SelectableChipColors {
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        labelColor = MaterialTheme.colorScheme.onSurface,
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
    )
}

internal fun matchesSearch(query: String, vararg terms: String): Boolean {
    val q = query.trim().lowercase(Locale.US)
    if (q.isEmpty()) return true
    return terms.any { it.lowercase(Locale.US).contains(q) }
}

internal fun hasAnyMatchingSetting(query: String): Boolean {
    if (query.isBlank()) return true
    return matchesSearch(
        query,
        "scanner", "formats", "barcode", "qr", "auto scan", "haptic", "vibrate",
        "sound", "beep", "flashlight", "torch", "cooldown", "duplicate", "zoom",
        "scan mode", "continuous", "360", "protractor", "precision", "dial",
        "sensitivity", "minimum barcode", "scan area", "region", "resize", "center only",
        "distance guidance", "auto zoom", "stabilization", "confirmation delay", "roi",
        "frame style", "frame color", "opacity", "scan line", "speed", "dimming",
        "instructions", "control placement", "preview ratio", "screen timeout", "keep awake",
        "camera", "exposure", "focus lock", "ae lock", "resolution", "480p", "720p", "1080p",
        "fps", "frame rate", "front camera", "controls open", "low light", "auto flash",
        "generator", "error correction", "export size", "export format", "png", "jpeg", "webp", "svg",
        "qr color", "default logo", "logo size", "quiet zone", "contrast warning", "length warning", "print",
        "batch", "deduplicate", "prefix", "zip", "checkpoint", "csv",
        "history", "retention", "auto delete", "limit", "max items", "group", "density",
        "compact", "export", "json", "backup", "restore", "merge", "exclude",
        "deletion protection", "sort", "inventory", "bom",
        "result", "normalize url", "tracking", "utm", "url preview", "result actions",
        "default action", "copy format", "auto label", "compact text", "contact fields",
        "wifi confirmation", "product lookup",
        "security", "privacy", "link opening", "suspicious", "clipboard", "auto clear",
        "private scanning", "app lock", "biometric", "pin", "mask sensitive", "export warning",
        "permission dashboard", "clear data", "wipe",
        "appearance", "theme", "dark", "light", "text scale", "accent", "color", "app icon",
        "tab order", "startup tab", "navigation", "rail", "font", "button size",
        "haptic pattern", "animation", "reduced motion", "high contrast", "accessibility",
        "performance", "battery saver", "decoder", "ml kit", "zxing", "fallback",
        "offline", "wifi only", "cache", "storage", "sqlite", "diagnostics",
        "reset settings", "capability", "hardware", "search engine", "language", "help", "about", "feedback"
    )
}

@Composable
internal fun SettingsSectionBlock(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(Locale.US),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column { content() }
        }
    }
}

@Composable
internal fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
internal fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .let { if (testTag != null) it.testTag(testTag) else it }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = QRLensIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> SettingsChipRow(
    title: String,
    subtitle: String? = null,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    testTagPrefix: String? = null
) {
    val chips = settingsChipColors()
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    label = { Text(labelOf(option)) },
                    colors = chips,
                    modifier = if (testTagPrefix != null) {
                        Modifier.testTag("${testTagPrefix}_${option.toString().lowercase(Locale.US)}")
                    } else {
                        Modifier
                    }
                )
            }
        }
    }
}

@Composable
internal fun SettingsSliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onValueChange: (Float) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
    }
}

internal fun Int.roundStep(step: Int): Int = ((this + step / 2) / step) * step

internal fun Float.roundToOneDecimal(): Float = (this * 10f).roundToInt() / 10f

internal fun formatByteCount(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}
