package com.qrlens.dip.ui.motion

import android.provider.Settings
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext

object MotionSpecs {
    val NavbarMorphSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.78f,
        stiffness = 340f
    )

    val TabFloatSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.76f,
        stiffness = 380f
    )

    val ScreenExpandSpring: AnimationSpec<Float> = spring(
        dampingRatio = 0.84f,
        stiffness = 320f
    )

    val PressScaleSpring: AnimationSpec<Float> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )

    val ReducedFadeSpec: AnimationSpec<Float> = tween(durationMillis = 120)
}

@Composable
fun rememberIsReducedMotion(userReducedMotion: Boolean): Boolean {
    val context = LocalContext.current
    val systemScale = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
        }.getOrDefault(1.0f)
    }
    return userReducedMotion || systemScale == 0f
}

fun Modifier.pressBounceScale(
    interactionSource: MutableInteractionSource,
    reducedMotion: Boolean = false,
    pressedScale: Float = 0.93f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = if (reducedMotion) MotionSpecs.ReducedFadeSpec else MotionSpecs.PressScaleSpring,
        label = "press_bounce_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
