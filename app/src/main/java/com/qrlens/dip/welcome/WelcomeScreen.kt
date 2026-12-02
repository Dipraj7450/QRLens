package com.qrlens.dip.welcome

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qrlens.dip.ui.icons.QRLensIcons
import com.qrlens.dip.ui.motion.MotionSpecs
import com.qrlens.dip.ui.motion.pressBounceScale
import com.qrlens.dip.ui.theme.CharcoalBlack
import com.qrlens.dip.ui.theme.PureWhite
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    reducedMotion: Boolean,
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val entranceProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            launch {
                entranceProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = MotionSpecs.ScreenExpandSpring
                )
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "welcome_scan")
    val scanLinePos by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.78f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "welcome_laser"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CharcoalBlack)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxSize(0.58f)
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(210.dp)
                    .graphicsLayer {
                        val p = entranceProgress.value
                        scaleX = 0.85f + 0.15f * p
                        scaleY = 0.85f + 0.15f * p
                        alpha = p
                    }
            ) {
                val s = size.minDimension
                val pad = s * 0.12f
                val inner = s - pad * 2
                val bracketLen = inner * 0.24f
                val stroke = 6.dp.toPx()

                drawLine(accent, Offset(pad, pad), Offset(pad + bracketLen, pad), stroke, StrokeCap.Round)
                drawLine(accent, Offset(pad, pad), Offset(pad, pad + bracketLen), stroke, StrokeCap.Round)
                drawLine(accent, Offset(s - pad, pad), Offset(s - pad - bracketLen, pad), stroke, StrokeCap.Round)
                drawLine(accent, Offset(s - pad, pad), Offset(s - pad, pad + bracketLen), stroke, StrokeCap.Round)
                drawLine(accent, Offset(pad, s - pad), Offset(pad + bracketLen, s - pad), stroke, StrokeCap.Round)
                drawLine(accent, Offset(pad, s - pad), Offset(pad, s - pad - bracketLen), stroke, StrokeCap.Round)
                drawLine(accent, Offset(s - pad, s - pad), Offset(s - pad - bracketLen, s - pad), stroke, StrokeCap.Round)
                drawLine(accent, Offset(s - pad, s - pad), Offset(s - pad, s - pad - bracketLen), stroke, StrokeCap.Round)

                val qPad = pad + inner * 0.18f
                val qSize = inner * 0.64f
                val mod = qSize * 0.34f
                val cell = qSize * 0.10f

                fun drawFinder(x: Float, y: Float) {
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset(x, y),
                        size = Size(mod, mod),
                        cornerRadius = CornerRadius(6.dp.toPx())
                    )
                    drawRoundRect(
                        color = CharcoalBlack,
                        topLeft = Offset(x + cell * 0.7f, y + cell * 0.7f),
                        size = Size(mod - cell * 1.4f, mod - cell * 1.4f),
                        cornerRadius = CornerRadius(3.dp.toPx())
                    )
                    drawRoundRect(
                        color = PureWhite,
                        topLeft = Offset(x + cell * 1.25f, y + cell * 1.25f),
                        size = Size(mod - cell * 2.5f, mod - cell * 2.5f),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }

                drawFinder(qPad, qPad)
                drawFinder(qPad + qSize - mod, qPad)
                drawFinder(qPad, qPad + qSize - mod)

                val brX = qPad + qSize - mod
                val brY = qPad + qSize - mod
                drawRoundRect(PureWhite, Offset(brX, brY), Size(cell * 1.3f, cell * 1.3f), CornerRadius(2.dp.toPx()))
                drawRoundRect(PureWhite, Offset(brX + mod - cell * 1.3f, brY + mod - cell * 1.3f), Size(cell * 1.3f, cell * 1.3f), CornerRadius(2.dp.toPx()))
                drawRoundRect(PureWhite, Offset(brX + mod * 0.45f, brY), Size(cell * 1.1f, cell * 1.1f), CornerRadius(2.dp.toPx()))

                val lineY = if (reducedMotion) s * 0.5f else s * scanLinePos
                drawLine(
                    color = accent,
                    start = Offset(pad + 10.dp.toPx(), lineY),
                    end = Offset(s - pad - 10.dp.toPx(), lineY),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxSize(0.48f)
                .align(Alignment.BottomCenter)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val curveDrop = 54.dp.toPx()
                val path = Path().apply {
                    moveTo(0f, curveDrop)
                    cubicTo(
                        w * 0.28f, 0f,
                        w * 0.72f, curveDrop * 1.35f,
                        w, curveDrop * 0.45f
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(path = path, color = PureWhite)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .widthIn(max = 520.dp)
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 32.dp, vertical = 28.dp)
                    .graphicsLayer {
                        val p = entranceProgress.value
                        translationY = (1f - p) * 28.dp.toPx()
                        alpha = p
                    },
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "QRLENS",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalBlack.copy(alpha = 0.55f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Get Started",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = CharcoalBlack
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Instant offline QR & barcode scanning, smart actions, and private inventory tracking.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFF555555)
                )
                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val interactionSource = remember { MutableInteractionSource() }
                    Surface(
                        color = accent,
                        contentColor = onAccent,
                        shape = CircleShape,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .pressBounceScale(interactionSource, reducedMotion)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = onGetStarted
                            )
                            .minimumInteractiveComponentSize()
                            .testTag("welcome_get_started_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = QRLensIcons.ArrowForward,
                                contentDescription = "Get Started",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
