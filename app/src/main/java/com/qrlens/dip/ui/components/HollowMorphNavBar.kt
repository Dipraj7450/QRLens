package com.qrlens.dip.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.qrlens.dip.navigation.PrimaryDockTab
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.motion.MotionSpecs
import com.qrlens.dip.ui.motion.pressBounceScale
import kotlin.math.abs

/**
 * Custom Canvas hollow-morphing navigation dock.
 * Features a dynamic concave cutout that smoothly follows and cradles the active destination
 * while the active icon physically emerges upward out of the dock surface.
 */
@Composable
fun HollowMorphNavBar(
    selectedTab: PrimaryDockTab,
    pagerPosition: Float,
    isScannerActive: Boolean,
    reducedMotion: Boolean,
    tabOrder: List<PrimaryDockTab> = PrimaryDockTab.entries,
    onSelectTab: (PrimaryDockTab) -> Unit,
    onCenterScanTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val orderedTabs = if (tabOrder.size == 3) tabOrder else PrimaryDockTab.entries
    val selectedSlot = orderedTabs.indexOf(selectedTab).coerceIn(0, 2)

    val animatedPosition = remember { Animatable(selectedSlot.toFloat()) }

    LaunchedEffect(pagerPosition, reducedMotion) {
        if (reducedMotion) {
            animatedPosition.snapTo(pagerPosition)
        } else {
            val delta = abs(animatedPosition.value - pagerPosition)
            if (delta < 0.08f) {
                animatedPosition.snapTo(pagerPosition)
            } else {
                animatedPosition.animateTo(
                    targetValue = pagerPosition,
                    animationSpec = MotionSpecs.NavbarMorphSpring
                )
            }
        }
    }

    val dockColor = MaterialTheme.colorScheme.surfaceContainer
    val dockBorderColor = MaterialTheme.colorScheme.outline
    val inactiveIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeHaloColor = MaterialTheme.colorScheme.primary
    val activeIconInk = MaterialTheme.colorScheme.onPrimary

    val barHeight = 72.dp
    val topHeadroom = 28.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight + topHeadroom + navBarBottomPadding),
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight + topHeadroom + navBarBottomPadding)
        ) {
            val w = size.width
            val h = size.height
            val topY = topHeadroom.toPx()
            val cornerRadius = 26.dp.toPx()

            val pos = animatedPosition.value.coerceIn(0f, 2f)
            val slotCenters = floatArrayOf(w * 0.1667f, w * 0.50f, w * 0.8333f)
            val notchCenterX = when {
                pos <= 1f -> lerp(slotCenters[0], slotCenters[1], pos)
                else -> lerp(slotCenters[1], slotCenters[2], pos - 1f)
            }

            val centerProximity = (1f - abs(pos - 1f)).coerceIn(0f, 1f)
            val notchRadius = lerp(34.dp.toPx(), 42.dp.toPx(), centerProximity)
            val notchDepth = lerp(26.dp.toPx(), 36.dp.toPx(), centerProximity)

            val path = Path().apply {
                moveTo(0f, topY + cornerRadius)
                quadraticTo(0f, topY, cornerRadius, topY)

                val leftEdge = (notchCenterX - notchRadius * 1.38f).coerceAtLeast(cornerRadius)
                val rightEdge = (notchCenterX + notchRadius * 1.38f).coerceAtMost(w - cornerRadius)

                lineTo(leftEdge, topY)

                cubicTo(
                    notchCenterX - notchRadius * 0.72f, topY,
                    notchCenterX - notchRadius * 0.68f, topY + notchDepth,
                    notchCenterX, topY + notchDepth
                )
                cubicTo(
                    notchCenterX + notchRadius * 0.68f, topY + notchDepth,
                    notchCenterX + notchRadius * 0.72f, topY,
                    rightEdge, topY
                )

                lineTo(w - cornerRadius, topY)
                quadraticTo(w, topY, w, topY + cornerRadius)
                lineTo(w, h)
                lineTo(0f, h)
                close()
            }

            drawPath(path = path, color = dockColor, style = Fill)

            val rimPath = Path().apply {
                moveTo(0f, topY + cornerRadius)
                quadraticTo(0f, topY, cornerRadius, topY)
                val leftEdge = (notchCenterX - notchRadius * 1.38f).coerceAtLeast(cornerRadius)
                val rightEdge = (notchCenterX + notchRadius * 1.38f).coerceAtMost(w - cornerRadius)
                lineTo(leftEdge, topY)
                cubicTo(
                    notchCenterX - notchRadius * 0.72f, topY,
                    notchCenterX - notchRadius * 0.68f, topY + notchDepth,
                    notchCenterX, topY + notchDepth
                )
                cubicTo(
                    notchCenterX + notchRadius * 0.68f, topY + notchDepth,
                    notchCenterX + notchRadius * 0.72f, topY,
                    rightEdge, topY
                )
                lineTo(w - cornerRadius, topY)
                quadraticTo(w, topY, w, topY + cornerRadius)
            }
            drawPath(path = rimPath, color = dockBorderColor, style = Stroke(width = 1.dp.toPx()))
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = navBarBottomPadding)
                .height(barHeight + topHeadroom),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            orderedTabs.forEachIndexed { slotIndex, tab ->
                val activeProgress = (1f - abs(animatedPosition.value - slotIndex.toFloat())).coerceIn(0f, 1f)
                val isCenter = slotIndex == 1
                val icon = when (tab) {
                    PrimaryDockTab.CREATE -> QRLensIcons.QrCode2
                    PrimaryDockTab.SCAN -> if (selectedTab == PrimaryDockTab.SCAN && !isScannerActive) {
                        QRLensIcons.Pause
                    } else {
                        QRLensIcons.QrCodeScanner
                    }
                    PrimaryDockTab.HISTORY -> QRLensIcons.History
                }
                val testTag = when (tab) {
                    PrimaryDockTab.CREATE -> "dock_nav_create"
                    PrimaryDockTab.SCAN -> "dock_nav_scan"
                    PrimaryDockTab.HISTORY -> "dock_nav_history"
                }

                DockTabButton(
                    label = tab.label,
                    activeProgress = activeProgress,
                    isCenter = isCenter,
                    reducedMotion = reducedMotion,
                    activeContainerColor = activeHaloColor,
                    activeContentColor = activeIconInk,
                    inactiveContentColor = if (isCenter) MaterialTheme.colorScheme.onSurface else inactiveIconColor,
                    icon = icon,
                    testTag = testTag,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (tab == PrimaryDockTab.SCAN && selectedTab == PrimaryDockTab.SCAN) {
                            onCenterScanTap()
                        } else {
                            onSelectTab(tab)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun DockTabButton(
    label: String,
    activeProgress: Float,
    isCenter: Boolean,
    reducedMotion: Boolean,
    activeContainerColor: Color,
    activeContentColor: Color,
    inactiveContentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }

    val baseLiftDp = if (isCenter) -14f else 8f
    val activeLiftDp = if (isCenter) -20f else -14f
    val translationYDp = lerp(baseLiftDp, activeLiftDp, activeProgress)

    val baseScale = if (isCenter) 0.94f else 0.96f
    val activeScale = if (isCenter) 1.08f else 1.04f
    val scale = lerp(baseScale, activeScale, activeProgress)

    val buttonSize = if (isCenter) 60.dp else 48.dp

    Box(
        modifier = modifier
            .height(94.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .semantics { contentDescription = label }
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .offset { IntOffset(0, translationYDp.dp.roundToPx()) }
                .pressBounceScale(interactionSource, reducedMotion)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val circleColor = if (isCenter) {
                if (activeProgress > 0.35f) activeContainerColor else activeContainerColor.copy(alpha = 0.85f)
            } else {
                if (activeProgress > 0.35f) activeContainerColor.copy(alpha = activeProgress) else Color.Transparent
            }
            val elevation = if (activeProgress > 0.35f || isCenter) (8f * activeProgress + if (isCenter) 4f else 0f).dp else 0.dp

            Box(
                modifier = Modifier
                    .size(buttonSize)
                    .shadow(elevation = elevation, shape = CircleShape, clip = false)
                    .clip(CircleShape)
                    .background(circleColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isCenter || activeProgress > 0.45f) activeContentColor else inactiveContentColor,
                    modifier = Modifier.size(if (isCenter) 28.dp else 23.dp)
                )
            }

            if (!isCenter) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (activeProgress > 0.5f) FontWeight.Bold else FontWeight.Medium,
                    color = if (activeProgress > 0.5f) activeContainerColor else inactiveContentColor
                )
            }
        }
    }
}
