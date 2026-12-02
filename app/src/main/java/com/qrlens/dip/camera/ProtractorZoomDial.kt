package com.qrlens.dip.camera

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.theme.CharcoalBlack
import com.qrlens.dip.ui.theme.GraphiteDark
import com.qrlens.dip.ui.theme.MonoCodeStyle
import com.qrlens.dip.ui.theme.PureWhite
import com.qrlens.dip.ui.theme.SoftGray
import com.qrlens.dip.ui.theme.SurfaceGrayDark
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

object ProtractorZoomMath {

    const val ARC_SWEEP_DEG = 156f
    const val ARC_START_DEG = -168f

    fun zoomToFraction(zoom: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMin = minZoom.coerceAtLeast(0.2f)
        val safeMax = maxZoom.coerceAtLeast(safeMin + 0.05f)
        val clamped = zoom.coerceIn(safeMin, safeMax)
        val ratio = safeMax / safeMin
        if (ratio <= 1.01f) return 0f
        return (ln(clamped / safeMin) / ln(ratio)).coerceIn(0f, 1f)
    }

    fun fractionToZoom(fraction: Float, minZoom: Float, maxZoom: Float): Float {
        val safeMin = minZoom.coerceAtLeast(0.2f)
        val safeMax = maxZoom.coerceAtLeast(safeMin + 0.05f)
        val f = fraction.coerceIn(0f, 1f)
        return (safeMin * (safeMax / safeMin).pow(f)).coerceIn(safeMin, safeMax)
    }

    fun applyRotaryDelta(
        currentFraction: Float,
        angleDeltaDeg: Float,
        precisionMode: Boolean,
        arcSweepDeg: Float = ARC_SWEEP_DEG
    ): Float {
        val normalizedDelta = when {
            angleDeltaDeg > 180f -> angleDeltaDeg - 360f
            angleDeltaDeg < -180f -> angleDeltaDeg + 360f
            else -> angleDeltaDeg
        }
        val sensitivity = if (precisionMode) 0.32f else 1.0f
        val deltaFraction = (normalizedDelta / arcSweepDeg.coerceAtLeast(30f)) * sensitivity
        return (currentFraction + deltaFraction).coerceIn(0f, 1f)
    }

    fun presetsForRange(minZoom: Float, maxZoom: Float): List<Float> {
        val safeMin = minZoom.coerceAtLeast(0.2f)
        val safeMax = maxZoom.coerceAtLeast(safeMin + 0.05f)
        val candidates = if (safeMax <= 2.6f) {
            listOf(0.5f, 0.6f, 1.0f, 1.5f, 2.0f, 2.5f)
        } else {
            listOf(0.5f, 0.6f, 1.0f, 2.0f, 3.0f, 5.0f, 8.0f, 10.0f)
        }
        val result = mutableListOf<Float>()
        if (safeMin < 0.95f) {
            result += safeMin
        }
        candidates.forEach { preset ->
            if (preset in (safeMin - 0.02f)..(safeMax + 0.02f)) {
                val clamped = preset.coerceIn(safeMin, safeMax)
                if (result.none { abs(it - clamped) < 0.08f }) {
                    result += clamped
                }
            }
        }
        val oneX = 1.0f.coerceIn(safeMin, safeMax)
        if (result.none { abs(it - oneX) < 0.08f }) {
            result += oneX
        }
        return result.sorted().take(6)
    }

    fun isOpticalZoom(zoom: Float, opticalZoomMax: Float): Boolean =
        zoom <= (opticalZoomMax.coerceAtLeast(1.0f) + 0.06f)
}

@Composable
fun ProtractorZoomDial(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    opticalZoomMax: Float,
    expanded: Boolean,
    precisionMode: Boolean,
    accentColor: Color,
    onAccentColor: Color,
    reducedMotion: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPrecisionModeToggle: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onUserInteraction: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val currentZoom by rememberUpdatedState(zoomRatio)
    val currentMin by rememberUpdatedState(minZoom)
    val currentMax by rememberUpdatedState(maxZoom)
    val currentPrecision by rememberUpdatedState(precisionMode)

    val safeMin = minZoom.coerceAtLeast(0.2f)
    val safeMax = maxZoom.coerceAtLeast(safeMin + 0.05f)
    val fraction = ProtractorZoomMath.zoomToFraction(zoomRatio, safeMin, safeMax)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = if (reducedMotion) 1 else 90),
        label = "protractor_dial_fraction"
    )
    val isOptical = ProtractorZoomMath.isOpticalZoom(zoomRatio, opticalZoomMax)
    val presets = remember(safeMin, safeMax) { ProtractorZoomMath.presetsForRange(safeMin, safeMax) }

    AnimatedContent(
        targetState = expanded,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
        label = "protractor_dial_expand",
        modifier = modifier
    ) { isExpanded ->
        if (!isExpanded) {
            Surface(
                onClick = {
                    onUserInteraction()
                    onExpandedChange(true)
                },
                color = GraphiteDark.copy(alpha = 0.88f),
                contentColor = PureWhite,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, SurfaceGrayDark),
                modifier = Modifier.testTag("zoom_dial_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = QRLensIcons.ZoomIn,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomRatio),
                        style = MonoCodeStyle,
                        fontWeight = FontWeight.Bold,
                        color = accentColor
                    )
                    Surface(
                        color = if (isOptical) accentColor.copy(alpha = 0.16f) else SurfaceGrayDark,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isOptical) "OPT" else "DIG",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isOptical) accentColor else SoftGray,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                    Text(
                        text = if (precisionMode) "Precision Dial" else "Zoom Dial",
                        style = MaterialTheme.typography.labelMedium,
                        color = SoftGray
                    )
                }
            }
        } else {
            var lastDetentBucket by remember { mutableIntStateOf((fraction * 20f).toInt()) }

            Surface(
                color = GraphiteDark.copy(alpha = 0.96f),
                contentColor = PureWhite,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 360.dp)
                    .testTag("protractor_zoom_dial")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Header row (supports swipe-down to collapse)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var totalDy = 0f
                                    do {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        totalDy += change.position.y - change.previousPosition.y
                                        if (totalDy > 38f) {
                                            onExpandedChange(false)
                                            change.consume()
                                            break
                                        }
                                    } while (event.changes.any { it.pressed })
                                }
                            },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (precisionMode) accentColor else SurfaceGrayDark,
                                contentColor = if (precisionMode) onAccentColor else SoftGray,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .clickable {
                                        onUserInteraction()
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPrecisionModeToggle()
                                    }
                                    .testTag("zoom_dial_precision_toggle")
                            ) {
                                Text(
                                    text = if (precisionMode) "PRECISION 0.3x" else "NORMAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                color = SurfaceGrayDark,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = if (isOptical) "OPTICAL" else "DIGITAL",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isOptical) accentColor else PureWhite,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    onUserInteraction()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onZoomChange(1.0f.coerceIn(safeMin, safeMax))
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.testTag("zoom_dial_reset_1x")
                            ) {
                                Text("1.0x", color = accentColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = {
                                    onUserInteraction()
                                    onExpandedChange(false)
                                },
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("zoom_dial_close")
                            ) {
                                Icon(
                                    imageVector = QRLensIcons.ExpandMore,
                                    contentDescription = "Collapse zoom dial",
                                    tint = SoftGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Interactive Semicircular Protractor Scale + Rotary Gesture Surface
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(124.dp)
                            .pointerInput(safeMin, safeMax) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        onUserInteraction()
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onZoomChange(1.0f.coerceIn(safeMin, safeMax))
                                    },
                                    onLongPress = {
                                        onUserInteraction()
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onPrecisionModeToggle()
                                    }
                                )
                            }
                            .pointerInput(safeMin, safeMax) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    onUserInteraction()
                                    val pivotX = size.width * 0.5f
                                    val pivotY = size.height * 0.94f
                                    var prevAngleDeg = Math.toDegrees(
                                        atan2((down.position.y - pivotY).toDouble(), (down.position.x - pivotX).toDouble())
                                    ).toFloat()
                                    var activeFrac = ProtractorZoomMath.zoomToFraction(currentZoom, currentMin, currentMax)
                                    var moved = false

                                    do {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
                                        if (!change.pressed) break
                                        val dx = change.position.x - pivotX
                                        val dy = change.position.y - pivotY
                                        if ((dx * dx + dy * dy) > 100f) {
                                            val currAngleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                            val deltaDeg = currAngleDeg - prevAngleDeg
                                            if (abs(deltaDeg) > 0.25f) {
                                                moved = true
                                                activeFrac = ProtractorZoomMath.applyRotaryDelta(
                                                    currentFraction = activeFrac,
                                                    angleDeltaDeg = deltaDeg,
                                                    precisionMode = currentPrecision
                                                )
                                                val nextZoom = ProtractorZoomMath.fractionToZoom(activeFrac, currentMin, currentMax)
                                                onZoomChange(nextZoom)
                                                val bucket = (activeFrac * 20f).toInt()
                                                if (bucket != lastDetentBucket) {
                                                    lastDetentBucket = bucket
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                prevAngleDeg = currAngleDeg
                                                change.consume()
                                            }
                                        }
                                    } while (event.changes.any { it.pressed })

                                    if (moved) {
                                        onUserInteraction()
                                    }
                                }
                            },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(modifier = Modifier.fillMaxWidth().height(124.dp)) {
                            val center = Offset(size.width * 0.5f, size.height * 0.93f)
                            val radius = minOf(size.width * 0.43f, size.height * 0.80f)
                            val topLeft = Offset(center.x - radius, center.y - radius)
                            val arcSize = Size(radius * 2f, radius * 2f)

                            // Base semicircular track
                            drawArc(
                                color = SurfaceGrayDark,
                                startAngle = ProtractorZoomMath.ARC_START_DEG,
                                sweepAngle = ProtractorZoomMath.ARC_SWEEP_DEG,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Active electric-yellow progress arc
                            drawArc(
                                color = accentColor,
                                startAngle = ProtractorZoomMath.ARC_START_DEG,
                                sweepAngle = ProtractorZoomMath.ARC_SWEEP_DEG * animatedFraction.coerceIn(0f, 1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                            )

                            // Protractor tick marks (24 subdivisions; major ticks every 4)
                            val totalTicks = 24
                            for (i in 0..totalTicks) {
                                val t = i / totalTicks.toFloat()
                                val deg = ProtractorZoomMath.ARC_START_DEG + ProtractorZoomMath.ARC_SWEEP_DEG * t
                                val rad = deg * (PI.toFloat() / 180f)
                                val isMajor = i % 4 == 0
                                val innerR = radius - if (isMajor) 14.dp.toPx() else 8.dp.toPx()
                                val outerR = radius - 3.dp.toPx()
                                val start = Offset(center.x + cos(rad) * innerR, center.y + sin(rad) * innerR)
                                val end = Offset(center.x + cos(rad) * outerR, center.y + sin(rad) * outerR)
                                val isLit = t <= animatedFraction + 0.01f
                                drawLine(
                                    color = when {
                                        isLit -> accentColor
                                        isMajor -> PureWhite.copy(alpha = 0.72f)
                                        else -> SoftGray.copy(alpha = 0.48f)
                                    },
                                    start = start,
                                    end = end,
                                    strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
                                    cap = StrokeCap.Round
                                )
                            }

                            // Active pointer needle & glowing thumb on arc
                            val pointerDeg = ProtractorZoomMath.ARC_START_DEG + ProtractorZoomMath.ARC_SWEEP_DEG * animatedFraction
                            val pointerRad = pointerDeg * (PI.toFloat() / 180f)
                            val thumbPos = Offset(
                                center.x + cos(pointerRad) * radius,
                                center.y + sin(pointerRad) * radius
                            )
                            val needleStart = Offset(
                                center.x + cos(pointerRad) * (radius * 0.56f),
                                center.y + sin(pointerRad) * (radius * 0.56f)
                            )
                            drawLine(
                                color = accentColor.copy(alpha = 0.75f),
                                start = needleStart,
                                end = thumbPos,
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = CharcoalBlack,
                                radius = 9.dp.toPx(),
                                center = thumbPos
                            )
                            drawCircle(
                                color = accentColor,
                                radius = 6.5.dp.toPx(),
                                center = thumbPos
                            )
                        }

                        // Central live magnification telemetry inside protractor arc
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.2fx", zoomRatio),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = MonoCodeStyle.fontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accentColor,
                                modifier = Modifier.testTag("zoom_dial_readout")
                            )
                            Text(
                                text = "Drag arc • Hold: Precision • 2×Tap: 1x",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftGray
                            )
                        }
                    }

                    // Dynamic preset chips based on real device zoom bounds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        presets.forEach { preset ->
                            val selected = abs(zoomRatio - preset) < 0.08f
                            val label = if (abs(preset - preset.toInt()) < 0.05f) {
                                "${preset.toInt()}.0x"
                            } else {
                                String.format(Locale.US, "%.1fx", preset)
                            }
                            Surface(
                                onClick = {
                                    onUserInteraction()
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onZoomChange(preset)
                                },
                                color = if (selected) accentColor else SurfaceGrayDark,
                                contentColor = if (selected) onAccentColor else PureWhite,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("zoom_preset_${label}")
                            ) {
                                Text(
                                    text = label,
                                    style = MonoCodeStyle,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                }
            }
        }
    }
}
