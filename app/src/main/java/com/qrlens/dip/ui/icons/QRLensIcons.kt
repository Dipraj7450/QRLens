package com.qrlens.dip.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight custom 24dp Material-style vector icon set.
 * Replaces `material-icons-extended` (~12 MB) with only the exact icons QRLens uses.
 */
object QRLensIcons {

    private fun icon(
        name: String,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathBuilder = block
        )
    }.build()

    private fun strokedIcon(
        name: String,
        strokeWidth: Float = 2f,
        autoMirror: Boolean = false,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    val ArrowBack: ImageVector by lazy {
        icon("ArrowBack", autoMirror = true) {
            moveTo(20f, 11f); horizontalLineTo(7.83f); lineToRelative(5.59f, -5.59f)
            lineTo(12f, 4f); lineToRelative(-8f, 8f); lineToRelative(8f, 8f)
            lineToRelative(1.41f, -1.41f); lineTo(7.83f, 13f); horizontalLineTo(20f); verticalLineToRelative(-2f); close()
        }
    }

    val ArrowForward: ImageVector by lazy {
        icon("ArrowForward", autoMirror = true) {
            moveTo(12f, 4f); lineToRelative(-1.41f, 1.41f); lineTo(16.17f, 11f)
            horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(12.17f)
            lineToRelative(-5.58f, 5.59f); lineTo(12f, 20f); lineToRelative(8f, -8f); close()
        }
    }

    val KeyboardArrowRight: ImageVector by lazy {
        icon("KeyboardArrowRight", autoMirror = true) {
            moveTo(8.59f, 16.59f); lineTo(13.17f, 12f); lineTo(8.59f, 7.41f)
            lineTo(10f, 6f); lineToRelative(6f, 6f); lineToRelative(-6f, 6f); close()
        }
    }

    val KeyboardArrowUp: ImageVector by lazy {
        icon("KeyboardArrowUp") {
            moveTo(7.41f, 15.41f); lineTo(12f, 10.83f); lineToRelative(4.59f, 4.58f)
            lineTo(18f, 14f); lineToRelative(-6f, -6f); lineToRelative(-6f, 6f); close()
        }
    }

    val ExpandMore: ImageVector by lazy {
        icon("ExpandMore") {
            moveTo(16.59f, 8.59f); lineTo(12f, 13.17f); lineTo(7.41f, 8.59f)
            lineTo(6f, 10f); lineToRelative(6f, 6f); lineToRelative(6f, -6f); close()
        }
    }

    val ExpandLess: ImageVector by lazy { KeyboardArrowUp }

    val Add: ImageVector by lazy {
        icon("Add") {
            moveTo(19f, 13f); horizontalLineToRelative(-6f); verticalLineToRelative(6f)
            horizontalLineToRelative(-2f); verticalLineToRelative(-6f); horizontalLineTo(5f)
            verticalLineToRelative(-2f); horizontalLineToRelative(6f); verticalLineTo(5f)
            horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(6f); close()
        }
    }

    val Remove: ImageVector by lazy {
        icon("Remove") {
            moveTo(19f, 13f); horizontalLineTo(5f); verticalLineToRelative(-2f); horizontalLineToRelative(14f); close()
        }
    }

    val Clear: ImageVector by lazy {
        icon("Clear") {
            moveTo(19f, 6.41f); lineTo(17.59f, 5f); lineTo(12f, 10.59f); lineTo(6.41f, 5f)
            lineTo(5f, 6.41f); lineTo(10.59f, 12f); lineTo(5f, 17.59f); lineTo(6.41f, 19f)
            lineTo(12f, 13.41f); lineTo(17.59f, 19f); lineTo(19f, 17.59f); lineTo(13.41f, 12f); close()
        }
    }

    val Check: ImageVector by lazy {
        icon("Check") {
            moveTo(9f, 16.17f); lineTo(4.83f, 12f); lineToRelative(-1.42f, 1.41f)
            lineTo(9f, 19f); lineTo(21f, 7f); lineToRelative(-1.41f, -1.41f); close()
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("CheckCircle") {
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveToRelative(4.48f, 10f, 10f, 10f); reflectiveCurveToRelative(10f, -4.48f, 10f, -10f)
            reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.41f, 0f, -8f, -3.59f, -8f, -8f)
            reflectiveCurveToRelative(3.59f, -8f, 8f, -8f); reflectiveCurveToRelative(8f, 3.59f, 8f, 8f)
            reflectiveCurveToRelative(-3.59f, 8f, -8f, 8f); close()
            moveTo(16.59f, 7.58f); lineTo(10f, 14.17f); lineToRelative(-2.59f, -2.58f)
            lineTo(6f, 13f); lineToRelative(4f, 4f); lineToRelative(8f, -8f); close()
        }
    }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            moveTo(6f, 19f); horizontalLineToRelative(4f); verticalLineTo(5f); horizontalLineTo(6f); close()
            moveTo(14f, 5f); verticalLineToRelative(14f); horizontalLineToRelative(4f); verticalLineTo(5f); close()
        }
    }

    val QrCodeScanner: ImageVector by lazy {
        icon("QrCodeScanner") {
            moveTo(9.5f, 6.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
            moveTo(11f, 5f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(5f); close()
            moveTo(9.5f, 14.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
            moveTo(11f, 13f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineToRelative(-6f); close()
            moveTo(17.5f, 6.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
            moveTo(19f, 5f); horizontalLineToRelative(-6f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(5f); close()
            moveTo(13f, 13f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(13f); close()
            moveTo(14.5f, 14.5f); horizontalLineTo(16f); verticalLineTo(16f); horizontalLineToRelative(-1.5f); close()
            moveTo(16f, 13f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(16f); close()
            moveTo(13f, 16f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(13f); close()
            moveTo(14.5f, 17.5f); horizontalLineTo(16f); verticalLineTo(19f); horizontalLineToRelative(-1.5f); close()
            moveTo(16f, 16f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(16f); close()
            moveTo(17.5f, 14.5f); horizontalLineTo(19f); verticalLineTo(16f); horizontalLineToRelative(-1.5f); close()
            moveTo(17.5f, 17.5f); horizontalLineTo(19f); verticalLineTo(19f); horizontalLineToRelative(-1.5f); close()
            moveTo(22f, 7f); horizontalLineToRelative(-2f); verticalLineTo(4f); horizontalLineToRelative(-3f); verticalLineTo(2f)
            horizontalLineToRelative(5f); verticalLineTo(7f); close()
            moveTo(22f, 22f); verticalLineToRelative(-5f); horizontalLineToRelative(-2f); verticalLineToRelative(3f)
            horizontalLineToRelative(-3f); verticalLineToRelative(2f); horizontalLineTo(22f); close()
            moveTo(2f, 22f); horizontalLineToRelative(5f); verticalLineToRelative(-2f); horizontalLineTo(4f)
            verticalLineToRelative(-3f); horizontalLineTo(2f); verticalLineTo(22f); close()
            moveTo(2f, 2f); verticalLineToRelative(5f); horizontalLineToRelative(2f); verticalLineTo(4f)
            horizontalLineToRelative(3f); verticalLineTo(2f); horizontalLineTo(2f); close()
        }
    }

    val QrCode2: ImageVector by lazy {
        icon("QrCode2") {
            moveTo(15f, 21f); horizontalLineToRelative(-2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); verticalLineTo(21f); close()
            moveTo(13f, 14f); horizontalLineToRelative(-2f); verticalLineToRelative(5f); horizontalLineToRelative(2f); verticalLineTo(14f); close()
            moveTo(21f, 12f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineTo(12f); close()
            moveTo(19f, 10f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(10f); close()
            moveTo(7f, 12f); horizontalLineTo(5f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(12f); close()
            moveTo(5f, 10f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(10f); close()
            moveTo(12f, 5f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineTo(5f); close()
            moveTo(4.5f, 4.5f); verticalLineToRelative(3f); horizontalLineToRelative(3f); verticalLineToRelative(-3f); horizontalLineTo(4.5f); close()
            moveTo(9f, 9f); horizontalLineTo(3f); verticalLineTo(3f); horizontalLineToRelative(6f); verticalLineTo(9f); close()
            moveTo(4.5f, 16.5f); verticalLineToRelative(3f); horizontalLineToRelative(3f); verticalLineToRelative(-3f); horizontalLineTo(4.5f); close()
            moveTo(9f, 21f); horizontalLineTo(3f); verticalLineToRelative(-6f); horizontalLineToRelative(6f); verticalLineTo(21f); close()
            moveTo(16.5f, 4.5f); verticalLineToRelative(3f); horizontalLineToRelative(3f); verticalLineToRelative(-3f); horizontalLineTo(16.5f); close()
            moveTo(21f, 9f); horizontalLineToRelative(-6f); verticalLineTo(3f); horizontalLineToRelative(6f); verticalLineTo(9f); close()
            moveTo(19f, 19f); verticalLineToRelative(-3f); horizontalLineToRelative(-4f); verticalLineToRelative(2f)
            horizontalLineToRelative(2f); verticalLineToRelative(3f); horizontalLineToRelative(4f); verticalLineToRelative(-2f); horizontalLineTo(19f); close()
            moveTo(17f, 12f); horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineToRelative(4f); verticalLineTo(12f); close()
            moveTo(13f, 10f); horizontalLineTo(7f); verticalLineToRelative(2f); horizontalLineToRelative(2f)
            verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); verticalLineTo(10f); close()
            moveTo(14f, 9f); verticalLineTo(7f); horizontalLineToRelative(-2f); verticalLineTo(5f); horizontalLineToRelative(-2f)
            verticalLineToRelative(4f); horizontalLineTo(14f); close()
        }
    }

    val History: ImageVector by lazy {
        icon("History") {
            moveTo(13f, 3f); curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f); horizontalLineTo(1f)
            lineToRelative(3.89f, 3.89f); lineToRelative(0.07f, 0.14f); lineTo(9f, 12f); horizontalLineTo(6f)
            curveToRelative(0f, -3.87f, 3.13f, -7f, 7f, -7f); reflectiveCurveToRelative(7f, 3.13f, 7f, 7f)
            reflectiveCurveToRelative(-3.13f, 7f, -7f, 7f); curveToRelative(-1.93f, 0f, -3.68f, -0.79f, -4.94f, -2.06f)
            lineToRelative(-1.42f, 1.42f); curveTo(8.27f, 19.99f, 10.51f, 21f, 13f, 21f)
            curveToRelative(4.97f, 0f, 9f, -4.03f, 9f, -9f); reflectiveCurveToRelative(-4.03f, -9f, -9f, -9f); close()
            moveTo(12f, 8f); verticalLineToRelative(5f); lineToRelative(4.28f, 2.54f); lineToRelative(0.72f, -1.21f)
            lineToRelative(-3.5f, -2.08f); verticalLineTo(8f); close()
        }
    }

    val Settings: ImageVector by lazy {
        strokedIcon("Settings", strokeWidth = 1.8f) {
            moveTo(12f, 9f); curveToRelative(1.66f, 0f, 3f, 1.34f, 3f, 3f)
            reflectiveCurveToRelative(-1.34f, 3f, -3f, 3f); reflectiveCurveToRelative(-3f, -1.34f, -3f, -3f)
            reflectiveCurveToRelative(1.34f, -3f, 3f, -3f)
            moveTo(12f, 3f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21f)
            moveTo(3f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21f, 12f)
            moveTo(5.64f, 5.64f); lineTo(7.05f, 7.05f)
            moveTo(16.95f, 16.95f); lineTo(18.36f, 18.36f)
            moveTo(18.36f, 5.64f); lineTo(16.95f, 7.05f)
            moveTo(7.05f, 16.95f); lineTo(5.64f, 18.36f)
            moveTo(12f, 5.5f); curveToRelative(3.59f, 0f, 6.5f, 2.91f, 6.5f, 6.5f)
            reflectiveCurveToRelative(-2.91f, 6.5f, -6.5f, 6.5f); reflectiveCurveToRelative(-6.5f, -2.91f, -6.5f, -6.5f)
            reflectiveCurveToRelative(2.91f, -6.5f, 6.5f, -6.5f)
        }
    }

    val HelpOutline: ImageVector by lazy {
        icon("HelpOutline", autoMirror = true) {
            moveTo(11f, 18f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); close()
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.41f, 0f, -8f, -3.59f, -8f, -8f); reflectiveCurveToRelative(3.59f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.59f, 8f, 8f); reflectiveCurveToRelative(-3.59f, 8f, -8f, 8f); close()
            moveTo(12f, 6f); curveToRelative(-2.21f, 0f, -4f, 1.79f, -4f, 4f); horizontalLineToRelative(2f)
            curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f); reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
            curveToRelative(0f, 2f, -3f, 1.75f, -3f, 5f); horizontalLineToRelative(2f)
            curveToRelative(0f, -2.25f, 3f, -2.5f, 3f, -5f); curveToRelative(0f, -2.21f, -1.79f, -4f, -4f, -4f); close()
        }
    }

    val FlashlightOn: ImageVector by lazy {
        icon("FlashlightOn") {
            moveTo(6f, 2f); horizontalLineToRelative(12f); verticalLineToRelative(3f); horizontalLineTo(6f); close()
            moveTo(6f, 7f); verticalLineToRelative(1f); lineToRelative(2f, 3f); verticalLineToRelative(11f)
            horizontalLineToRelative(8f); verticalLineTo(11f); lineToRelative(2f, -3f); verticalLineTo(7f); horizontalLineTo(6f); close()
            moveTo(12f, 15.5f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f); reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f); close()
        }
    }

    val FlashlightOff: ImageVector by lazy {
        icon("FlashlightOff") {
            moveTo(18f, 5f); verticalLineTo(2f); horizontalLineTo(6f); verticalLineToRelative(1.17f); lineTo(7.83f, 5f); close()
            moveTo(16f, 11f); lineToRelative(2f, -3f); verticalLineTo(7f); horizontalLineTo(9.83f); lineTo(16f, 13.17f); close()
            moveTo(2.81f, 2.81f); lineTo(1.39f, 4.22f); lineTo(8f, 10.83f); verticalLineTo(22f)
            horizontalLineToRelative(8f); verticalLineToRelative(-3.17f); lineToRelative(3.78f, 3.78f); lineToRelative(1.41f, -1.41f); close()
        }
    }

    val Cameraswitch: ImageVector by lazy {
        icon("Cameraswitch") {
            moveTo(16f, 7f); horizontalLineToRelative(-1f); lineToRelative(-1f, -1f); horizontalLineToRelative(-4f)
            lineTo(9f, 7f); horizontalLineTo(8f); curveTo(6.9f, 7f, 6f, 7.9f, 6f, 9f); verticalLineToRelative(6f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(8f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(9f); curveTo(18f, 7.9f, 17.1f, 7f, 16f, 7f); close()
            moveTo(12f, 14f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f); reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f); reflectiveCurveTo(13.1f, 14f, 12f, 14f); close()
            moveTo(8.57f, 0.51f); lineToRelative(4.48f, 4.48f); verticalLineTo(2.04f)
            curveToRelative(4.72f, 0.47f, 8.48f, 4.23f, 8.95f, 8.95f); horizontalLineTo(24f)
            curveTo(23.34f, 3.03f, 15.49f, -1.58f, 8.57f, 0.51f); close()
            moveTo(10.95f, 21.96f); curveToRelative(-4.72f, -0.47f, -8.48f, -4.23f, -8.95f, -8.95f)
            horizontalLineTo(0f); curveToRelative(0.66f, 7.97f, 8.51f, 12.58f, 15.43f, 10.48f)
            lineToRelative(-4.48f, -4.48f); verticalLineTo(21.96f); close()
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        icon("PhotoLibrary") {
            moveTo(20f, 4f); verticalLineToRelative(12f); horizontalLineTo(8f); verticalLineTo(4f); horizontalLineTo(20f)
            moveTo(20f, 2f); horizontalLineTo(8f); curveTo(6.9f, 2f, 6f, 2.9f, 6f, 4f); verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f); curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f); close()
            moveTo(11.5f, 11.67f); lineToRelative(1.69f, 2.26f); lineToRelative(2.48f, -3.1f); lineTo(19f, 15f)
            horizontalLineTo(9f); lineTo(11.5f, 11.67f); close()
            moveTo(2f, 6f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineTo(2f); close()
        }
    }

    val BrokenImage: ImageVector by lazy {
        icon("BrokenImage") {
            moveTo(21f, 5f); verticalLineToRelative(6.59f); lineToRelative(-3f, -3.01f); lineToRelative(-4f, 4.01f)
            lineToRelative(-4f, -4f); lineToRelative(-4f, 4f); lineToRelative(-3f, -3.01f); verticalLineTo(5f)
            curveTo(3f, 3.9f, 3.9f, 3f, 5f, 3f); horizontalLineToRelative(14f); curveTo(20.1f, 3f, 21f, 3.9f, 21f, 5f); close()
            moveTo(18f, 11.42f); lineToRelative(3f, 3.01f); verticalLineTo(19f); curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f); verticalLineToRelative(-6.58f)
            lineToRelative(3f, 2.99f); lineToRelative(4f, -4f); lineToRelative(4f, 4f); lineTo(18f, 11.42f); close()
        }
    }

    val Tune: ImageVector by lazy {
        icon("Tune") {
            moveTo(3f, 17f); verticalLineToRelative(2f); horizontalLineToRelative(6f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(3f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(10f); verticalLineTo(5f); horizontalLineTo(3f); close()
            moveTo(13f, 21f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(-2f); horizontalLineToRelative(-8f)
            verticalLineToRelative(-2f); horizontalLineToRelative(-2f); verticalLineToRelative(6f); horizontalLineTo(13f); close()
            moveTo(7f, 9f); verticalLineToRelative(2f); horizontalLineTo(3f); verticalLineToRelative(2f); horizontalLineToRelative(4f)
            verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(9f); horizontalLineTo(7f); close()
            moveTo(21f, 13f); verticalLineToRelative(-2f); horizontalLineTo(11f); verticalLineToRelative(2f); horizontalLineTo(21f); close()
            moveTo(15f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(4f); verticalLineTo(5f)
            horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineToRelative(-2f); verticalLineTo(9f); close()
        }
    }

    val ZoomIn: ImageVector by lazy {
        icon("ZoomIn") {
            moveTo(15.5f, 14f); horizontalLineToRelative(-0.79f); lineToRelative(-0.28f, -0.27f)
            curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f); curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f)
            reflectiveCurveTo(3f, 5.91f, 3f, 9.5f); reflectiveCurveTo(5.91f, 16f, 9.5f, 16f)
            curveToRelative(1.61f, 0f, 3.09f, -0.59f, 4.23f, -1.57f); lineToRelative(0.27f, 0.28f); verticalLineToRelative(0.79f)
            lineToRelative(5f, 4.99f); lineTo(20.49f, 19f); lineToRelative(-4.99f, -5f); close()
            moveTo(9.5f, 14f); curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f); reflectiveCurveTo(7.01f, 5f, 9.5f, 5f)
            reflectiveCurveTo(14f, 7.01f, 14f, 9.5f); reflectiveCurveTo(11.99f, 14f, 9.5f, 14f); close()
            moveTo(12f, 10f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineTo(9f); verticalLineToRelative(-2f)
            horizontalLineTo(7f); verticalLineTo(9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(1f)
            verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineToRelative(1f); close()
        }
    }

    val ZoomOut: ImageVector by lazy {
        icon("ZoomOut") {
            moveTo(15.5f, 14f); horizontalLineToRelative(-0.79f); lineToRelative(-0.28f, -0.27f)
            curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f); curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f)
            reflectiveCurveTo(3f, 5.91f, 3f, 9.5f); reflectiveCurveTo(5.91f, 16f, 9.5f, 16f)
            curveToRelative(1.61f, 0f, 3.09f, -0.59f, 4.23f, -1.57f); lineToRelative(0.27f, 0.28f); verticalLineToRelative(0.79f)
            lineToRelative(5f, 4.99f); lineTo(20.49f, 19f); lineToRelative(-4.99f, -5f); close()
            moveTo(9.5f, 14f); curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f); reflectiveCurveTo(7.01f, 5f, 9.5f, 5f)
            reflectiveCurveTo(14f, 7.01f, 14f, 9.5f); reflectiveCurveTo(11.99f, 14f, 9.5f, 14f); close()
            moveTo(7f, 9f); horizontalLineToRelative(5f); verticalLineToRelative(1f); horizontalLineTo(7f); close()
        }
    }

    val Favorite: ImageVector by lazy {
        icon("Favorite") {
            moveTo(12f, 21.35f); lineToRelative(-1.45f, -1.32f); curveTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
            curveTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f); curveToRelative(1.74f, 0f, 3.41f, 0.81f, 4.5f, 2.09f)
            curveTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f); curveTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
            curveToRelative(0f, 3.78f, -3.4f, 6.86f, -8.55f, 11.54f); lineTo(12f, 21.35f); close()
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        icon("FavoriteBorder") {
            moveTo(16.5f, 3f); curveToRelative(-1.74f, 0f, -3.41f, 0.81f, -4.5f, 2.09f)
            curveTo(10.91f, 3.81f, 9.24f, 3f, 7.5f, 3f); curveTo(4.42f, 3f, 2f, 5.42f, 2f, 8.5f)
            curveToRelative(0f, 3.78f, 3.4f, 6.86f, 8.55f, 11.54f); lineTo(12f, 21.35f); lineToRelative(1.45f, -1.32f)
            curveTo(18.6f, 15.36f, 22f, 12.28f, 22f, 8.5f); curveTo(22f, 5.42f, 19.58f, 3f, 16.5f, 3f); close()
            moveTo(12.1f, 18.55f); lineToRelative(-0.1f, 0.1f); lineToRelative(-0.1f, -0.1f)
            curveTo(7.14f, 14.24f, 4f, 11.39f, 4f, 8.5f); curveTo(4f, 6.5f, 5.5f, 5f, 7.5f, 5f)
            curveToRelative(1.54f, 0f, 3.04f, 0.99f, 3.57f, 2.36f); horizontalLineToRelative(1.87f)
            curveTo(13.46f, 5.99f, 14.96f, 5f, 16.5f, 5f); curveToRelative(2f, 0f, 3.5f, 1.5f, 3.5f, 3.5f)
            curveToRelative(0f, 2.89f, -3.14f, 5.74f, -7.9f, 10.05f); close()
        }
    }

    val DeleteOutline: ImageVector by lazy {
        icon("DeleteOutline") {
            moveTo(6f, 19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(8f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(7f); horizontalLineTo(6f); verticalLineTo(19f); close()
            moveTo(8f, 9f); horizontalLineToRelative(8f); verticalLineToRelative(10f); horizontalLineTo(8f); verticalLineTo(9f); close()
            moveTo(15.5f, 4f); lineToRelative(-1f, -1f); horizontalLineToRelative(-5f); lineToRelative(-1f, 1f)
            horizontalLineTo(5f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineTo(4f); close()
        }
    }

    val DeleteSweep: ImageVector by lazy {
        icon("DeleteSweep") {
            moveTo(15f, 16f); horizontalLineToRelative(4f); verticalLineToRelative(2f); horizontalLineToRelative(-4f); close()
            moveTo(15f, 8f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineToRelative(-7f); close()
            moveTo(15f, 12f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineToRelative(-6f); close()
            moveTo(3f, 18f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(6f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); horizontalLineTo(3f); verticalLineTo(18f); close()
            moveTo(5f, 10f); horizontalLineToRelative(6f); verticalLineToRelative(8f); horizontalLineTo(5f); verticalLineTo(10f); close()
            moveTo(10f, 4f); horizontalLineTo(6f); lineTo(5f, 5f); horizontalLineTo(2f); verticalLineToRelative(2f)
            horizontalLineToRelative(12f); verticalLineTo(5f); horizontalLineToRelative(-3f); close()
        }
    }

    val ContentCopy: ImageVector by lazy {
        icon("ContentCopy") {
            moveTo(16f, 1f); horizontalLineTo(4f); curveTo(2.9f, 1f, 2f, 1.9f, 2f, 3f); verticalLineToRelative(14f)
            horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(12f); verticalLineTo(1f); close()
            moveTo(19f, 5f); horizontalLineTo(8f); curveTo(6.9f, 5f, 6f, 5.9f, 6f, 7f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(11f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(7f); curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f); close()
            moveTo(19f, 21f); horizontalLineTo(8f); verticalLineTo(7f); horizontalLineToRelative(11f); verticalLineTo(21f); close()
        }
    }

    val ContentPaste: ImageVector by lazy {
        icon("ContentPaste") {
            moveTo(19f, 2f); horizontalLineToRelative(-4.18f); curveTo(14.4f, 0.84f, 13.3f, 0f, 12f, 0f)
            curveToRelative(-1.3f, 0f, -2.4f, 0.84f, -2.82f, 2f); horizontalLineTo(5f)
            curveTo(3.9f, 2f, 3f, 2.9f, 3f, 4f); verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f)
            curveTo(21f, 2.9f, 20.1f, 2f, 19f, 2f); close()
            moveTo(12f, 2f); curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f); close()
            moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(4f); horizontalLineToRelative(2f); verticalLineToRelative(3f)
            horizontalLineToRelative(10f); verticalLineTo(4f); horizontalLineToRelative(2f); verticalLineTo(20f); close()
        }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            moveTo(18f, 16.08f); curveToRelative(-0.76f, 0f, -1.44f, 0.3f, -1.96f, 0.77f); lineTo(8.91f, 12.7f)
            curveToRelative(0.05f, -0.23f, 0.09f, -0.46f, 0.09f, -0.7f); reflectiveCurveToRelative(-0.04f, -0.47f, -0.09f, -0.7f)
            lineToRelative(7.05f, -4.11f); curveToRelative(0.54f, 0.5f, 1.25f, 0.81f, 2.04f, 0.81f)
            curveToRelative(1.66f, 0f, 3f, -1.34f, 3f, -3f); reflectiveCurveToRelative(-1.34f, -3f, -3f, -3f)
            reflectiveCurveToRelative(-3f, 1.34f, -3f, 3f); curveToRelative(0f, 0.24f, 0.04f, 0.47f, 0.09f, 0.7f)
            lineTo(8.04f, 9.81f); curveTo(7.5f, 9.31f, 6.79f, 9f, 6f, 9f)
            curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f)
            curveToRelative(0.79f, 0f, 1.5f, -0.31f, 2.04f, -0.81f); lineToRelative(7.12f, 4.16f)
            curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0f, 1.61f, 1.31f, 2.92f, 2.92f, 2.92f); reflectiveCurveTo(21f, 20.61f, 21f, 19f)
            curveTo(21f, 17.39f, 19.66f, 16.08f, 18f, 16.08f); close()
        }
    }

    val Download: ImageVector by lazy {
        icon("Download") {
            moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(6f)
            horizontalLineTo(5f); lineToRelative(7f, 7f); lineToRelative(7f, -7f); close()
            moveTo(5f, 18f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(5f); close()
        }
    }

    val FileDownload: ImageVector by lazy { Download }

    val Save: ImageVector by lazy {
        icon("Save") {
            moveTo(17f, 3f); horizontalLineTo(5f); curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(7f); lineTo(17f, 3f); close()
            moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(11.17f)
            lineTo(19f, 7.83f); verticalLineTo(19f); close()
            moveTo(12f, 12f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f)
            reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); reflectiveCurveToRelative(3f, -1.34f, 3f, -3f)
            reflectiveCurveTo(13.66f, 12f, 12f, 12f); close()
            moveTo(6f, 6f); horizontalLineToRelative(9f); verticalLineToRelative(4f); horizontalLineTo(6f); close()
        }
    }

    val Print: ImageVector by lazy {
        icon("Print") {
            moveTo(19f, 8f); horizontalLineTo(5f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); verticalLineToRelative(6f)
            horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineToRelative(12f); verticalLineToRelative(-4f)
            horizontalLineToRelative(4f); verticalLineToRelative(-6f); curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f); close()
            moveTo(16f, 19f); horizontalLineTo(8f); verticalLineToRelative(-5f); horizontalLineToRelative(8f); verticalLineTo(19f); close()
            moveTo(19f, 12f); curveToRelative(-0.55f, 0f, -1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f)
            reflectiveCurveToRelative(1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f); close()
            moveTo(18f, 3f); horizontalLineTo(6f); verticalLineToRelative(4f); horizontalLineToRelative(12f); verticalLineTo(3f); close()
        }
    }

    val Crop: ImageVector by lazy {
        icon("Crop") {
            moveTo(17f, 15f); horizontalLineToRelative(2f); verticalLineTo(7f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineTo(9f); verticalLineToRelative(2f); horizontalLineToRelative(8f); verticalLineTo(15f); close()
            moveTo(7f, 17f); verticalLineTo(1f); horizontalLineTo(5f); verticalLineToRelative(4f); horizontalLineTo(1f); verticalLineToRelative(2f)
            horizontalLineToRelative(4f); verticalLineToRelative(10f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(10f)
            verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineToRelative(-4f); horizontalLineToRelative(4f); verticalLineToRelative(-2f)
            horizontalLineTo(7f); close()
        }
    }

    val RotateRight: ImageVector by lazy {
        icon("RotateRight") {
            moveTo(15.55f, 5.55f); lineTo(11f, 1f); verticalLineToRelative(3.07f)
            curveTo(7.06f, 4.56f, 4f, 7.92f, 4f, 12f); curveToRelative(0f, 4.08f, 3.05f, 7.44f, 7f, 7.93f)
            verticalLineToRelative(-2.02f); curveToRelative(-2.84f, -0.48f, -5f, -2.94f, -5f, -5.91f)
            curveToRelative(0f, -2.97f, 2.16f, -5.43f, 5f, -5.91f); verticalLineTo(10f); lineToRelative(4.55f, -4.45f); close()
            moveTo(19.93f, 11f); curveToRelative(-0.17f, -1.39f, -0.72f, -2.73f, -1.62f, -3.89f)
            lineToRelative(-1.42f, 1.42f); curveToRelative(0.54f, 0.75f, 0.88f, 1.6f, 1.02f, 2.47f)
            horizontalLineTo(19.93f); close()
            moveTo(13f, 19.93f); curveToRelative(1.39f, -0.17f, 2.74f, -0.71f, 3.9f, -1.61f)
            lineToRelative(-1.44f, -1.44f); curveToRelative(-0.75f, 0.54f, -1.59f, 0.89f, -2.46f, 1.03f)
            verticalLineTo(19.93f); close()
            moveTo(16.89f, 15.46f); lineToRelative(1.42f, 1.42f); curveToRelative(0.9f, -1.16f, 1.45f, -2.5f, 1.62f, -3.89f)
            horizontalLineToRelative(-2.02f); curveToRelative(-0.14f, 0.87f, -0.48f, 1.72f, -1.02f, 2.47f); close()
        }
    }

    val Palette: ImageVector by lazy {
        icon("Palette") {
            moveTo(12f, 3f); curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f)
            curveToRelative(0f, 4.97f, 4.03f, 9f, 9f, 9f); curveToRelative(0.83f, 0f, 1.5f, -0.67f, 1.5f, -1.5f)
            curveToRelative(0f, -0.39f, -0.15f, -0.74f, -0.39f, -1.01f); curveToRelative(-0.23f, -0.26f, -0.38f, -0.61f, -0.38f, -0.99f)
            curveToRelative(0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f); horizontalLineTo(16f)
            curveToRelative(2.76f, 0f, 5f, -2.24f, 5f, -5f); curveToRelative(0f, -4.42f, -4.03f, -8f, -9f, -8f); close()
            moveTo(6.5f, 12f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveTo(5.67f, 9f, 6.5f, 9f); reflectiveCurveTo(8f, 9.67f, 8f, 10.5f); reflectiveCurveTo(7.33f, 12f, 6.5f, 12f); close()
            moveTo(9.5f, 8f); curveTo(8.67f, 8f, 8f, 7.33f, 8f, 6.5f); reflectiveCurveTo(8.67f, 5f, 9.5f, 5f)
            reflectiveCurveTo(11f, 5.67f, 11f, 6.5f); reflectiveCurveTo(10.33f, 8f, 9.5f, 8f); close()
            moveTo(14.5f, 8f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveTo(13.67f, 5f, 14.5f, 5f); reflectiveCurveTo(16f, 5.67f, 16f, 6.5f); reflectiveCurveTo(15.33f, 8f, 14.5f, 8f); close()
            moveTo(17.5f, 12f); curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveTo(16.67f, 9f, 17.5f, 9f); reflectiveCurveTo(19f, 9.67f, 19f, 10.5f); reflectiveCurveTo(18.33f, 12f, 17.5f, 12f); close()
        }
    }

    val CompareArrows: ImageVector by lazy {
        icon("CompareArrows") {
            moveTo(9.01f, 14f); horizontalLineTo(2f); verticalLineToRelative(2f); horizontalLineToRelative(7.01f)
            verticalLineToRelative(3f); lineTo(13f, 15f); lineToRelative(-3.99f, -4f); verticalLineTo(14f); close()
            moveTo(14.99f, 13f); verticalLineToRelative(-3f); horizontalLineTo(22f); verticalLineTo(8f)
            horizontalLineToRelative(-7.01f); verticalLineTo(5f); lineTo(11f, 9f); lineToRelative(3.99f, 4f); close()
        }
    }

    val Layers: ImageVector by lazy {
        icon("Layers") {
            moveTo(11.99f, 18.54f); lineToRelative(-7.37f, -5.73f); lineTo(3f, 14.07f); lineToRelative(9f, 7f)
            lineToRelative(9f, -7f); lineToRelative(-1.63f, -1.27f); lineToRelative(-7.38f, 5.74f); close()
            moveTo(12f, 16f); lineToRelative(7.36f, -5.73f); lineTo(21f, 9f); lineToRelative(-9f, -7f)
            lineToRelative(-9f, 7f); lineToRelative(1.63f, 1.27f); lineTo(12f, 16f); close()
        }
    }

    val Undo: ImageVector by lazy {
        icon("Undo", autoMirror = true) {
            moveTo(12.5f, 8f); curveToRelative(-2.65f, 0f, -5.05f, 0.99f, -6.9f, 2.6f); lineTo(2f, 7f)
            verticalLineToRelative(9f); horizontalLineToRelative(9f); lineToRelative(-3.62f, -3.62f)
            curveToRelative(1.39f, -1.16f, 3.16f, -1.88f, 5.12f, -1.88f)
            curveToRelative(3.54f, 0f, 6.55f, 2.31f, 7.6f, 5.5f); lineToRelative(2.37f, -0.78f)
            curveTo(21.08f, 11.03f, 17.15f, 8f, 12.5f, 8f); close()
        }
    }

    val Style: ImageVector by lazy {
        icon("Style") {
            moveTo(2.53f, 19.65f); lineToRelative(1.34f, 0.56f); verticalLineToRelative(-9.03f)
            lineToRelative(-2.43f, 5.86f); curveToRelative(-0.41f, 1.02f, 0.08f, 2.19f, 1.09f, 2.61f); close()
            moveTo(22.03f, 15.95f); lineTo(17.07f, 3.98f); curveToRelative(-0.31f, -0.75f, -1.04f, -1.21f, -1.81f, -1.23f)
            curveToRelative(-0.26f, 0f, -0.53f, 0.04f, -0.79f, 0.15f); lineTo(7.1f, 5.95f)
            curveToRelative(-0.75f, 0.31f, -1.21f, 1.03f, -1.23f, 1.8f); curveToRelative(-0.01f, 0.27f, 0.04f, 0.54f, 0.15f, 0.8f)
            lineToRelative(4.96f, 11.97f); curveToRelative(0.31f, 0.76f, 1.05f, 1.22f, 1.83f, 1.23f)
            curveToRelative(0.26f, 0f, 0.52f, -0.05f, 0.77f, -0.15f); lineToRelative(7.36f, -3.05f)
            curveToRelative(1.02f, -0.42f, 1.51f, -1.59f, 1.09f, -2.6f); close()
            moveTo(7.88f, 8.75f); curveToRelative(-0.55f, 0f, -1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f)
            reflectiveCurveToRelative(1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f); close()
        }
    }

    val Apps: ImageVector by lazy {
        icon("Apps") {
            moveTo(4f, 8f); horizontalLineToRelative(4f); verticalLineTo(4f); horizontalLineTo(4f); verticalLineToRelative(4f); close()
            moveTo(10f, 20f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineToRelative(-4f); verticalLineToRelative(4f); close()
            moveTo(4f, 20f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineTo(4f); verticalLineToRelative(4f); close()
            moveTo(4f, 14f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineTo(4f); verticalLineToRelative(4f); close()
            moveTo(10f, 14f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineToRelative(-4f); verticalLineToRelative(4f); close()
            moveTo(16f, 4f); verticalLineToRelative(4f); horizontalLineToRelative(4f); verticalLineTo(4f); horizontalLineToRelative(-4f); close()
            moveTo(10f, 8f); horizontalLineToRelative(4f); verticalLineTo(4f); horizontalLineToRelative(-4f); verticalLineToRelative(4f); close()
            moveTo(16f, 14f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineToRelative(-4f); verticalLineToRelative(4f); close()
            moveTo(16f, 20f); horizontalLineToRelative(4f); verticalLineToRelative(-4f); horizontalLineToRelative(-4f); verticalLineToRelative(4f); close()
        }
    }

    val Payment: ImageVector by lazy {
        icon("Payment") {
            moveTo(20f, 4f); horizontalLineTo(4f); curveToRelative(-1.11f, 0f, -1.99f, 0.89f, -1.99f, 2f)
            lineTo(2f, 18f); curveToRelative(0f, 1.11f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(16f)
            curveToRelative(1.11f, 0f, 2f, -0.89f, 2f, -2f); verticalLineTo(6f)
            curveToRelative(0f, -1.11f, -0.89f, -2f, -2f, -2f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineToRelative(-6f); horizontalLineToRelative(16f); verticalLineTo(18f); close()
            moveTo(20f, 8f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineToRelative(16f); verticalLineTo(8f); close()
        }
    }

    val Person: ImageVector by lazy {
        icon("Person") {
            moveTo(12f, 12f); curveToRelative(2.21f, 0f, 4f, -1.79f, 4f, -4f); reflectiveCurveToRelative(-1.79f, -4f, -4f, -4f)
            reflectiveCurveToRelative(-4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f); close()
            moveTo(12f, 14f); curveToRelative(-2.67f, 0f, -8f, 1.34f, -8f, 4f); verticalLineToRelative(2f)
            horizontalLineToRelative(16f); verticalLineToRelative(-2f); curveToRelative(0f, -2.66f, -5.33f, -4f, -8f, -4f); close()
        }
    }

    val BookmarkAdd: ImageVector by lazy {
        icon("BookmarkAdd") {
            moveTo(17f, 11f); verticalLineToRelative(6.97f); lineToRelative(-5f, -2.14f); lineToRelative(-5f, 2.14f); verticalLineTo(5f)
            horizontalLineToRelative(6f); verticalLineTo(3f); horizontalLineTo(7f); curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
            verticalLineToRelative(16f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(11f); horizontalLineTo(17f); close()
            moveTo(21f, 7f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); verticalLineTo(7f)
            horizontalLineToRelative(-2f); verticalLineTo(5f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(2f)
            verticalLineToRelative(2f); horizontalLineToRelative(2f); verticalLineTo(7f); close()
        }
    }

    val BookmarkAdded: ImageVector by lazy {
        icon("BookmarkAdded") {
            moveTo(17f, 11f); verticalLineToRelative(6.97f); lineToRelative(-5f, -2.14f); lineToRelative(-5f, 2.14f); verticalLineTo(5f)
            horizontalLineToRelative(6f); verticalLineTo(3f); horizontalLineTo(7f); curveTo(5.9f, 3f, 5f, 3.9f, 5f, 5f)
            verticalLineToRelative(16f); lineToRelative(7f, -3f); lineToRelative(7f, 3f); verticalLineTo(11f); horizontalLineTo(17f); close()
            moveTo(17.83f, 9f); lineTo(15f, 6.17f); lineToRelative(1.41f, -1.41f); lineToRelative(1.41f, 1.41f)
            lineToRelative(3.54f, -3.54f); lineToRelative(1.41f, 1.41f); lineTo(17.83f, 9f); close()
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            moveTo(15.5f, 14f); horizontalLineToRelative(-0.79f); lineToRelative(-0.28f, -0.27f)
            curveTo(15.41f, 12.59f, 16f, 11.11f, 16f, 9.5f); curveTo(16f, 5.91f, 13.09f, 3f, 9.5f, 3f)
            reflectiveCurveTo(3f, 5.91f, 3f, 9.5f); reflectiveCurveTo(5.91f, 16f, 9.5f, 16f)
            curveToRelative(1.61f, 0f, 3.09f, -0.59f, 4.23f, -1.57f); lineToRelative(0.27f, 0.28f); verticalLineToRelative(0.79f)
            lineToRelative(5f, 4.99f); lineTo(20.49f, 19f); lineToRelative(-4.99f, -5f); close()
            moveTo(9.5f, 14f); curveTo(7.01f, 14f, 5f, 11.99f, 5f, 9.5f); reflectiveCurveTo(7.01f, 5f, 9.5f, 5f)
            reflectiveCurveTo(14f, 7.01f, 14f, 9.5f); reflectiveCurveTo(11.99f, 14f, 9.5f, 14f); close()
        }
    }

    val ManageSearch: ImageVector by lazy {
        icon("ManageSearch") {
            moveTo(7f, 9f); horizontalLineTo(2f); verticalLineTo(7f); horizontalLineToRelative(5f); verticalLineTo(9f); close()
            moveTo(7f, 12f); horizontalLineTo(2f); verticalLineToRelative(2f); horizontalLineToRelative(5f); verticalLineTo(12f); close()
            moveTo(20.59f, 19f); lineToRelative(-3.83f, -3.83f); curveToRelative(-0.8f, 0.52f, -1.74f, 0.83f, -2.76f, 0.83f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f); reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f); curveToRelative(0f, 1.02f, -0.31f, 1.96f, -0.83f, 2.75f)
            lineTo(22f, 17.59f); lineTo(20.59f, 19f); close()
            moveTo(17f, 11f); curveToRelative(0f, -1.65f, -1.35f, -3f, -3f, -3f)
            reflectiveCurveToRelative(-3f, 1.35f, -3f, 3f); reflectiveCurveToRelative(1.35f, 3f, 3f, 3f)
            reflectiveCurveTo(17f, 12.65f, 17f, 11f); close()
            moveTo(2f, 19f); horizontalLineToRelative(10f); verticalLineToRelative(-2f); horizontalLineTo(2f); verticalLineTo(19f); close()
        }
    }

    val FilterList: ImageVector by lazy {
        icon("FilterList") {
            moveTo(10f, 18f); horizontalLineToRelative(4f); verticalLineToRelative(-2f); horizontalLineToRelative(-4f); verticalLineTo(18f); close()
            moveTo(3f, 6f); verticalLineToRelative(2f); horizontalLineToRelative(18f); verticalLineTo(6f); horizontalLineTo(3f); close()
            moveTo(6f, 13f); horizontalLineToRelative(12f); verticalLineToRelative(-2f); horizontalLineTo(6f); verticalLineTo(13f); close()
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("SelectAll") {
            moveTo(3f, 5f); horizontalLineToRelative(2f); verticalLineTo(3f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f); close()
            moveTo(3f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(7f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(7f); close()
            moveTo(3f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineTo(3f); close()
            moveTo(13f, 3f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); close()
            moveTo(19f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(2f); curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f); close()
            moveTo(5f, 21f); verticalLineToRelative(-2f); horizontalLineTo(3f); curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f); close()
            moveTo(3f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(9f, 3f); horizontalLineTo(7f); verticalLineToRelative(2f); horizontalLineToRelative(2f); close()
            moveTo(11f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); close()
            moveTo(19f, 13f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); close()
            moveTo(19f, 21f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); horizontalLineToRelative(-2f); verticalLineTo(21f); close()
            moveTo(19f, 9f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(-2f); close()
            moveTo(19f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); close()
            moveTo(15f, 21f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f); close()
            moveTo(15f, 5f); horizontalLineToRelative(2f); verticalLineTo(3f); horizontalLineToRelative(-2f); close()
            moveTo(7f, 17f); horizontalLineToRelative(10f); verticalLineTo(7f); horizontalLineTo(7f); verticalLineTo(17f); close()
            moveTo(9f, 9f); horizontalLineToRelative(6f); verticalLineToRelative(6f); horizontalLineTo(9f); verticalLineTo(9f); close()
        }
    }

    val CheckBox: ImageVector by lazy {
        icon("CheckBox") {
            moveTo(19f, 3f); horizontalLineTo(5f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f); curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f); close()
            moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(14f); verticalLineTo(19f); close()
            moveTo(17.99f, 9f); lineToRelative(-1.41f, -1.42f); lineToRelative(-6.59f, 6.59f)
            lineToRelative(-2.58f, -2.57f); lineToRelative(-1.42f, 1.41f); lineToRelative(4f, 3.99f); close()
        }
    }

    val CheckBoxOutlineBlank: ImageVector by lazy {
        icon("CheckBoxOutlineBlank") {
            moveTo(19f, 5f); verticalLineToRelative(14f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineTo(19f)
            moveTo(19f, 3f); horizontalLineTo(5f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f); curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f); close()
        }
    }

    val Edit: ImageVector by lazy {
        icon("Edit") {
            moveTo(3f, 17.25f); verticalLineTo(21f); horizontalLineToRelative(3.75f); lineTo(17.81f, 9.94f)
            lineToRelative(-3.75f, -3.75f); lineTo(3f, 17.25f); close()
            moveTo(20.71f, 7.04f); curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f)
            lineToRelative(-2.34f, -2.34f); curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f)
            lineToRelative(-1.83f, 1.83f); lineToRelative(3.75f, 3.75f); lineTo(20.71f, 7.04f); close()
        }
    }

    val EditNote: ImageVector by lazy {
        icon("EditNote") {
            moveTo(3f, 10f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 8f); horizontalLineToRelative(11f); verticalLineTo(6f); horizontalLineTo(3f); close()
            moveTo(3f, 16f); horizontalLineToRelative(7f); verticalLineToRelative(-2f); horizontalLineTo(3f); close()
            moveTo(18.01f, 12.87f); lineToRelative(0.71f, -0.71f); curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0f)
            lineToRelative(0.71f, 0.71f); curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0f, 1.41f)
            lineToRelative(-0.71f, 0.71f); lineTo(18.01f, 12.87f); close()
            moveTo(17.3f, 13.58f); lineToRelative(-5.3f, 5.3f); verticalLineTo(21f); horizontalLineToRelative(2.12f)
            lineToRelative(5.3f, -5.3f); lineTo(17.3f, 13.58f); close()
        }
    }

    val Inventory2: ImageVector by lazy {
        icon("Inventory2") {
            moveTo(20f, 2f); horizontalLineTo(4f); curveTo(3f, 2f, 2f, 2.9f, 2f, 4f); verticalLineToRelative(3.01f)
            curveTo(2f, 7.73f, 2.43f, 8.35f, 3f, 8.7f); verticalLineTo(20f); curveToRelative(0f, 1.1f, 1.1f, 2f, 2f, 2f)
            horizontalLineToRelative(14f); curveToRelative(0.9f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8.7f)
            curveToRelative(0.57f, -0.35f, 1f, -0.97f, 1f, -1.69f); verticalLineTo(4f)
            curveTo(22f, 2.9f, 21f, 2f, 20f, 2f); close()
            moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(9f); horizontalLineToRelative(14f); verticalLineTo(20f); close()
            moveTo(20f, 7f); horizontalLineTo(4f); verticalLineTo(4f); horizontalLineToRelative(16f); verticalLineTo(7f); close()
            moveTo(9f, 12f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineTo(9f); close()
        }
    }

    val Refresh: ImageVector by lazy {
        icon("Refresh") {
            moveTo(17.65f, 6.35f); curveTo(16.2f, 4.9f, 14.21f, 4f, 12f, 4f)
            curveToRelative(-4.42f, 0f, -7.99f, 3.58f, -7.99f, 8f); reflectiveCurveToRelative(3.57f, 8f, 7.99f, 8f)
            curveToRelative(3.73f, 0f, 6.84f, -2.55f, 7.73f, -6f); horizontalLineToRelative(-2.08f)
            curveToRelative(-0.82f, 2.33f, -3.04f, 4f, -5.65f, 4f); curveToRelative(-3.31f, 0f, -6f, -2.69f, -6f, -6f)
            reflectiveCurveToRelative(2.69f, -6f, 6f, -6f); curveToRelative(1.66f, 0f, 3.14f, 0.69f, 4.22f, 1.78f)
            lineTo(13f, 11f); horizontalLineToRelative(7f); verticalLineTo(4f); close()
        }
    }

    val Fullscreen: ImageVector by lazy {
        icon("Fullscreen") {
            moveTo(7f, 14f); horizontalLineTo(5f); verticalLineToRelative(5f); horizontalLineToRelative(5f); verticalLineToRelative(-2f); horizontalLineTo(7f); close()
            moveTo(5f, 10f); horizontalLineToRelative(2f); verticalLineTo(7f); horizontalLineToRelative(3f); verticalLineTo(5f); horizontalLineTo(5f); close()
            moveTo(17f, 17f); horizontalLineToRelative(-3f); verticalLineToRelative(2f); horizontalLineToRelative(5f); verticalLineToRelative(-5f); horizontalLineToRelative(-2f); close()
            moveTo(14f, 5f); verticalLineToRelative(2f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(2f); verticalLineTo(5f); close()
        }
    }

    val Badge: ImageVector by lazy {
        icon("Badge") {
            moveTo(20f, 7f); horizontalLineToRelative(-5f); verticalLineTo(4f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-2f); curveTo(9.9f, 2f, 9f, 2.9f, 9f, 4f); verticalLineToRelative(3f); horizontalLineTo(4f)
            curveTo(2.9f, 7f, 2f, 7.9f, 2f, 9f); verticalLineToRelative(11f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(9f)
            curveTo(22f, 7.9f, 21.1f, 7f, 20f, 7f); close()
            moveTo(11f, 4f); horizontalLineToRelative(2f); verticalLineToRelative(5f); horizontalLineToRelative(-2f); verticalLineTo(4f); close()
            moveTo(20f, 20f); horizontalLineTo(4f); verticalLineTo(9f); horizontalLineToRelative(5f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(2f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            horizontalLineToRelative(5f); verticalLineTo(20f); close()
            moveTo(7f, 13f); horizontalLineToRelative(10f); verticalLineToRelative(2f); horizontalLineTo(7f); close()
            moveTo(7f, 16f); horizontalLineToRelative(6f); verticalLineToRelative(2f); horizontalLineTo(7f); close()
        }
    }

    val OpenInNew: ImageVector by lazy {
        icon("OpenInNew", autoMirror = true) {
            moveTo(19f, 19f); horizontalLineTo(5f); verticalLineTo(5f); horizontalLineToRelative(7f); verticalLineTo(3f)
            horizontalLineTo(5f); curveTo(3.89f, 3f, 3f, 3.9f, 3f, 5f); verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineToRelative(-7f); horizontalLineToRelative(-2f); verticalLineTo(19f); close()
            moveTo(14f, 3f); verticalLineToRelative(2f); horizontalLineToRelative(3.59f); lineToRelative(-9.83f, 9.83f)
            lineToRelative(1.41f, 1.41f); lineTo(19f, 6.41f); verticalLineTo(10f); horizontalLineToRelative(2f); verticalLineTo(3f); close()
        }
    }

    val WarningAmber: ImageVector by lazy {
        icon("WarningAmber") {
            moveTo(12f, 5.99f); lineTo(19.53f, 19f); horizontalLineTo(4.47f); lineTo(12f, 5.99f)
            moveTo(12f, 2f); lineTo(1f, 21f); horizontalLineToRelative(22f); lineTo(12f, 2f); close()
            moveTo(13f, 16f); horizontalLineToRelative(-2f); verticalLineToRelative(2f); horizontalLineToRelative(2f); close()
            moveTo(13f, 10f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); horizontalLineToRelative(2f); close()
        }
    }

    val Info: ImageVector by lazy {
        icon("Info") {
            moveTo(11f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(11f, 11f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(-2f); close()
            moveTo(12f, 2f); curveTo(6.48f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.48f, 10f, 10f, 10f)
            reflectiveCurveToRelative(10f, -4.48f, 10f, -10f); reflectiveCurveTo(17.52f, 2f, 12f, 2f); close()
            moveTo(12f, 20f); curveToRelative(-4.41f, 0f, -8f, -3.59f, -8f, -8f); reflectiveCurveToRelative(3.59f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.59f, 8f, 8f); reflectiveCurveToRelative(-3.59f, 8f, -8f, 8f); close()
        }
    }

    val PrivacyTip: ImageVector by lazy {
        icon("PrivacyTip") {
            moveTo(12f, 3.19f); lineToRelative(7f, 3.11f); verticalLineTo(11f)
            curveToRelative(0f, 4.52f, -2.98f, 8.69f, -7f, 9.93f)
            curveTo(7.98f, 19.69f, 5f, 15.52f, 5f, 11f); verticalLineTo(6.3f); lineTo(12f, 3.19f)
            moveTo(12f, 1f); lineTo(3f, 5f); verticalLineToRelative(6f)
            curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f); curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f)
            verticalLineTo(5f); lineTo(12f, 1f); close()
            moveTo(11f, 7f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(11f, 11f); horizontalLineToRelative(2f); verticalLineToRelative(6f); horizontalLineToRelative(-2f); close()
        }
    }

    val Security: ImageVector by lazy {
        icon("Security") {
            moveTo(12f, 1f); lineTo(3f, 5f); verticalLineToRelative(6f)
            curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f); curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f)
            verticalLineTo(5f); lineTo(12f, 1f); close()
            moveTo(12f, 11.99f); horizontalLineToRelative(7f); curveToRelative(-0.53f, 4.12f, -3.28f, 7.79f, -7f, 8.94f)
            verticalLineTo(12f); horizontalLineTo(5f); verticalLineTo(6.3f); lineToRelative(7f, -3.11f); verticalLineTo(11.99f); close()
        }
    }

    val Feedback: ImageVector by lazy {
        icon("Feedback") {
            moveTo(20f, 2f); horizontalLineTo(4f); curveTo(2.9f, 2f, 2.01f, 2.9f, 2.01f, 4f)
            lineTo(2f, 22f); lineToRelative(4f, -4f); horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f); curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f); close()
            moveTo(20f, 16f); horizontalLineTo(5.17f); lineTo(4f, 17.17f); verticalLineTo(4f); horizontalLineToRelative(16f); verticalLineTo(16f); close()
            moveTo(11f, 12f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(11f, 6f); horizontalLineToRelative(2f); verticalLineToRelative(4f); horizontalLineToRelative(-2f); close()
        }
    }

    val Language: ImageVector by lazy {
        icon("Language") {
            moveTo(11.99f, 2f); curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f); reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f); reflectiveCurveTo(17.52f, 2f, 11.99f, 2f); close()
            moveTo(18.92f, 8f); horizontalLineToRelative(-2.95f); curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
            curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f); close()
            moveTo(12f, 4.04f); curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f); horizontalLineToRelative(-3.82f)
            curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f); close()
            moveTo(4.26f, 14f); curveTo(4.1f, 13.36f, 4f, 12.69f, 4f, 12f); reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2f)
            horizontalLineToRelative(3.38f); curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2f)
            reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2f); horizontalLineTo(4.26f); close()
            moveTo(5.08f, 16f); horizontalLineToRelative(2.95f); curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
            curveTo(7.57f, 18.93f, 6.04f, 17.66f, 5.08f, 16f); close()
            moveTo(8.03f, 8f); horizontalLineTo(5.08f); curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
            curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8f); close()
            moveTo(12f, 19.96f); curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f); horizontalLineToRelative(3.82f)
            curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f); close()
            moveTo(14.34f, 14f); horizontalLineTo(9.66f); curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2f)
            reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2f); horizontalLineToRelative(4.68f)
            curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2f); reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2f); close()
            moveTo(14.59f, 19.56f); curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f); horizontalLineToRelative(2.95f)
            curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f); close()
            moveTo(16.36f, 14f); curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2f)
            reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2f); horizontalLineToRelative(3.38f)
            curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2f); reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2f); close()
        }
    }

    val Wifi: ImageVector by lazy {
        icon("Wifi") {
            moveTo(1f, 9f); lineToRelative(2f, 2f); curveToRelative(4.97f, -4.97f, 13.03f, -4.97f, 18f, 0f)
            lineToRelative(2f, -2f); curveTo(16.93f, 2.93f, 7.08f, 2.93f, 1f, 9f); close()
            moveTo(9f, 17f); lineToRelative(3f, 3f); lineToRelative(3f, -3f)
            curveToRelative(-1.65f, -1.66f, -4.34f, -1.66f, -6f, 0f); close()
            moveTo(5f, 13f); lineToRelative(2f, 2f); curveToRelative(2.76f, -2.76f, 7.24f, -2.76f, 10f, 0f)
            lineToRelative(2f, -2f); curveTo(15.14f, 9.14f, 8.87f, 9.14f, 5f, 13f); close()
        }
    }

    val Contacts: ImageVector by lazy {
        icon("Contacts") {
            moveTo(20f, 0f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(16f); close()
            moveTo(4f, 24f); horizontalLineToRelative(16f); verticalLineToRelative(-2f); horizontalLineTo(4f); close()
            moveTo(20f, 4f); horizontalLineTo(4f); curveTo(2.9f, 4f, 2f, 4.9f, 2f, 6f); verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(6f); curveTo(22f, 4.9f, 21.1f, 4f, 20f, 4f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineToRelative(16f); verticalLineTo(18f); close()
            moveTo(12f, 12.75f); curveToRelative(1.24f, 0f, 2.25f, -1.01f, 2.25f, -2.25f)
            reflectiveCurveTo(13.24f, 8.25f, 12f, 8.25f); reflectiveCurveTo(9.75f, 9.26f, 9.75f, 10.5f)
            reflectiveCurveTo(10.76f, 12.75f, 12f, 12.75f); close()
            moveTo(16.5f, 16.5f); curveToRelative(0f, -1.5f, -3f, -2.25f, -4.5f, -2.25f)
            reflectiveCurveToRelative(-4.5f, 0.75f, -4.5f, 2.25f); verticalLineTo(17f); horizontalLineToRelative(9f); close()
        }
    }

    val PersonAdd: ImageVector by lazy {
        icon("PersonAdd") {
            moveTo(15f, 12f); curveToRelative(2.21f, 0f, 4f, -1.79f, 4f, -4f); reflectiveCurveToRelative(-1.79f, -4f, -4f, -4f)
            reflectiveCurveToRelative(-4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f); close()
            moveTo(15f, 6f); curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f); reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f)
            reflectiveCurveToRelative(-2f, -0.9f, -2f, -2f); reflectiveCurveToRelative(0.9f, -2f, 2f, -2f); close()
            moveTo(15f, 14f); curveToRelative(-2.67f, 0f, -8f, 1.34f, -8f, 4f); verticalLineToRelative(2f)
            horizontalLineToRelative(16f); verticalLineToRelative(-2f); curveToRelative(0f, -2.66f, -5.33f, -4f, -8f, -4f); close()
            moveTo(9f, 18f); curveToRelative(0.22f, -0.72f, 3.31f, -2f, 6f, -2f)
            curveToRelative(2.7f, 0f, 5.8f, 1.29f, 6f, 2f); horizontalLineTo(9f); close()
            moveTo(6f, 15f); verticalLineToRelative(-3f); horizontalLineToRelative(3f); verticalLineToRelative(-2f)
            horizontalLineTo(6f); verticalLineTo(7f); horizontalLineTo(4f); verticalLineToRelative(3f); horizontalLineTo(1f)
            verticalLineToRelative(2f); horizontalLineToRelative(3f); verticalLineToRelative(3f); close()
        }
    }

    val CalendarMonth: ImageVector by lazy {
        icon("CalendarMonth") {
            moveTo(19f, 4f); horizontalLineToRelative(-1f); verticalLineTo(2f); horizontalLineToRelative(-2f); verticalLineToRelative(2f)
            horizontalLineTo(8f); verticalLineTo(2f); horizontalLineTo(6f); verticalLineToRelative(2f); horizontalLineTo(5f)
            curveTo(3.89f, 4f, 3.01f, 4.9f, 3.01f, 6f); lineTo(3f, 20f); curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f)
            horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f)
            curveTo(21f, 4.9f, 20.1f, 4f, 19f, 4f); close()
            moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(10f); horizontalLineToRelative(14f); verticalLineTo(20f); close()
            moveTo(19f, 8f); horizontalLineTo(5f); verticalLineTo(6f); horizontalLineToRelative(14f); verticalLineTo(8f); close()
            moveTo(9f, 14f); horizontalLineTo(7f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); close()
            moveTo(13f, 14f); horizontalLineToRelative(-2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); close()
            moveTo(17f, 14f); horizontalLineToRelative(-2f); verticalLineToRelative(-2f); horizontalLineToRelative(2f); close()
        }
    }

    val Call: ImageVector by lazy {
        icon("Call") {
            moveTo(6.54f, 5f); curveToRelative(0.06f, 0.89f, 0.21f, 1.76f, 0.45f, 2.59f)
            lineToRelative(-1.2f, 1.2f); curveToRelative(-0.41f, -1.2f, -0.67f, -2.47f, -0.76f, -3.79f); horizontalLineTo(6.54f)
            moveTo(16.4f, 17.02f); curveToRelative(0.85f, 0.24f, 1.72f, 0.39f, 2.6f, 0.45f); verticalLineToRelative(1.49f)
            curveToRelative(-1.32f, -0.09f, -2.59f, -0.35f, -3.8f, -0.75f); lineTo(16.4f, 17.02f)
            moveTo(7.5f, 3f); horizontalLineTo(4f); curveTo(3.45f, 3f, 3f, 3.45f, 3f, 4f)
            curveToRelative(0f, 9.39f, 7.61f, 17f, 17f, 17f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineToRelative(-3.49f); curveToRelative(0f, -0.55f, -0.45f, -1f, -1f, -1f)
            curveToRelative(-1.24f, 0f, -2.45f, -0.2f, -3.57f, -0.57f); curveToRelative(-0.35f, -0.12f, -0.75f, -0.03f, -1.02f, 0.24f)
            lineToRelative(-2.2f, 2.2f); curveToRelative(-2.83f, -1.45f, -5.15f, -3.76f, -6.59f, -6.59f)
            lineToRelative(2.2f, -2.2f); curveToRelative(0.28f, -0.28f, 0.36f, -0.67f, 0.25f, -1.02f)
            curveTo(8.7f, 6.45f, 8.5f, 5.25f, 8.5f, 4f); curveTo(8.5f, 3.45f, 8.05f, 3f, 7.5f, 3f); close()
        }
    }

    val Email: ImageVector by lazy {
        icon("Email") {
            moveTo(22f, 6f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineTo(4f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f); close()
            moveTo(20f, 6f); lineToRelative(-8f, 5f); lineTo(4f, 6f); horizontalLineTo(20f); close()
            moveTo(20f, 18f); horizontalLineTo(4f); verticalLineTo(8f); lineToRelative(8f, 5f); lineToRelative(8f, -5f); verticalLineTo(18f); close()
        }
    }

    val Sms: ImageVector by lazy {
        icon("Sms") {
            moveTo(20f, 2f); horizontalLineTo(4f); curveTo(2.9f, 2f, 2f, 2.9f, 2f, 4f); verticalLineToRelative(18f)
            lineToRelative(4f, -4f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(4f); curveTo(22f, 2.9f, 21.1f, 2f, 20f, 2f); close()
            moveTo(20f, 16f); horizontalLineTo(5.17f); lineTo(4f, 17.17f); verticalLineTo(4f); horizontalLineToRelative(16f); verticalLineTo(16f); close()
            moveTo(7f, 9f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(7f); close()
            moveTo(11f, 9f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
            moveTo(15f, 9f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineToRelative(-2f); close()
        }
    }

    val LocationOn: ImageVector by lazy {
        icon("LocationOn") {
            moveTo(12f, 2f); curveTo(8.13f, 2f, 5f, 5.13f, 5f, 9f); curveToRelative(0f, 5.25f, 7f, 13f, 7f, 13f)
            reflectiveCurveToRelative(7f, -7.75f, 7f, -13f); curveTo(19f, 5.13f, 15.87f, 2f, 12f, 2f); close()
            moveTo(7f, 9f); curveToRelative(0f, -2.76f, 2.24f, -5f, 5f, -5f); reflectiveCurveToRelative(5f, 2.24f, 5f, 5f)
            curveToRelative(0f, 2.88f, -2.88f, 7.19f, -5f, 9.88f); curveTo(9.92f, 16.21f, 7f, 11.85f, 7f, 9f); close()
            moveTo(12f, 7.5f); curveToRelative(0.83f, 0f, 1.5f, 0.67f, 1.5f, 1.5f)
            reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f); reflectiveCurveToRelative(-1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f); close()
        }
    }

    val ShoppingBag: ImageVector by lazy {
        icon("ShoppingBag") {
            moveTo(18f, 6f); horizontalLineToRelative(-2f); curveToRelative(0f, -2.21f, -1.79f, -4f, -4f, -4f)
            reflectiveCurveTo(8f, 3.79f, 8f, 6f); horizontalLineTo(6f); curveTo(4.9f, 6f, 4f, 6.9f, 4f, 8f)
            verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); curveTo(20f, 6.9f, 19.1f, 6f, 18f, 6f); close()
            moveTo(12f, 4f); curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f); horizontalLineToRelative(-4f)
            curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f); close()
            moveTo(18f, 20f); horizontalLineTo(6f); verticalLineTo(8f); horizontalLineToRelative(2f); verticalLineToRelative(2f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); reflectiveCurveToRelative(1f, -0.45f, 1f, -1f)
            verticalLineTo(8f); horizontalLineToRelative(4f); verticalLineToRelative(2f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); reflectiveCurveToRelative(1f, -0.45f, 1f, -1f)
            verticalLineTo(8f); horizontalLineToRelative(2f); verticalLineTo(20f); close()
        }
    }

    val Notes: ImageVector by lazy {
        icon("Notes") {
            moveTo(21f, 11.01f); lineTo(3f, 11f); verticalLineToRelative(2f); horizontalLineToRelative(18f); close()
            moveTo(3f, 16f); horizontalLineToRelative(12f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(21f, 6f); horizontalLineTo(3f); verticalLineToRelative(2.01f); horizontalLineTo(21f); close()
        }
    }

    val Visibility: ImageVector by lazy {
        icon("Visibility") {
            moveTo(12f, 6f); curveToRelative(3.79f, 0f, 7.17f, 2.13f, 8.82f, 5.5f)
            curveTo(19.17f, 14.87f, 15.79f, 17f, 12f, 17f); reflectiveCurveToRelative(-7.17f, -2.13f, -8.82f, -5.5f)
            curveTo(4.83f, 8.13f, 8.21f, 6f, 12f, 6f)
            moveTo(12f, 4f); curveTo(7f, 4f, 2.73f, 7.11f, 1f, 11.5f); curveTo(2.73f, 15.89f, 7f, 19f, 12f, 19f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11f, -7.5f); curveTo(21.27f, 7.11f, 17f, 4f, 12f, 4f); close()
            moveTo(12f, 9f); curveToRelative(1.38f, 0f, 2.5f, 1.12f, 2.5f, 2.5f); reflectiveCurveTo(13.38f, 14f, 12f, 14f)
            reflectiveCurveToRelative(-2.5f, -1.12f, -2.5f, -2.5f); reflectiveCurveTo(10.62f, 9f, 12f, 9f)
            moveTo(12f, 7f); curveToRelative(-2.48f, 0f, -4.5f, 2.02f, -4.5f, 4.5f); reflectiveCurveTo(9.52f, 16f, 12f, 16f)
            reflectiveCurveToRelative(4.5f, -2.02f, 4.5f, -4.5f); reflectiveCurveTo(14.48f, 7f, 12f, 7f); close()
        }
    }

    val VisibilityOff: ImageVector by lazy {
        icon("VisibilityOff") {
            moveTo(12f, 6f); curveToRelative(3.79f, 0f, 7.17f, 2.13f, 8.82f, 5.5f)
            curveToRelative(-0.59f, 1.22f, -1.42f, 2.27f, -2.41f, 3.12f); lineToRelative(1.41f, 1.41f)
            curveToRelative(1.39f, -1.23f, 2.49f, -2.77f, 3.18f, -4.53f)
            curveTo(21.27f, 7.11f, 17f, 4f, 12f, 4f); curveToRelative(-1.27f, 0f, -2.49f, 0.2f, -3.64f, 0.57f)
            lineToRelative(1.65f, 1.65f); curveTo(10.66f, 6.09f, 11.32f, 6f, 12f, 6f); close()
            moveTo(2.01f, 3.87f); lineToRelative(2.68f, 2.68f)
            curveTo(3.06f, 7.83f, 1.77f, 9.53f, 1f, 11.5f); curveTo(2.73f, 15.89f, 7f, 19f, 12f, 19f)
            curveToRelative(1.52f, 0f, 2.98f, -0.29f, 4.32f, -0.82f); lineToRelative(3.42f, 3.42f); lineToRelative(1.41f, -1.41f)
            lineTo(3.42f, 2.45f); lineTo(2.01f, 3.87f); close()
            moveTo(12f, 17f); curveToRelative(-3.79f, 0f, -7.17f, -2.13f, -8.82f, -5.5f)
            curveToRelative(0.64f, -1.32f, 1.56f, -2.49f, 2.69f, -3.4f); lineToRelative(1.99f, 1.99f)
            curveTo(7.63f, 10.52f, 7.5f, 11f, 7.5f, 11.5f); curveToRelative(0f, 2.48f, 2.02f, 4.5f, 4.5f, 4.5f)
            curveToRelative(0.5f, 0f, 0.98f, -0.13f, 1.41f, -0.36f); lineToRelative(1.37f, 1.37f)
            curveTo(13.88f, 16.99f, 12.95f, 17f, 12f, 17f); close()
        }
    }

    val ViewWeek: ImageVector by lazy {
        icon("ViewWeek") {
            moveTo(21f, 4f); horizontalLineTo(3f); curveTo(2.45f, 4f, 2f, 4.45f, 2f, 5f); verticalLineToRelative(14f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f); horizontalLineToRelative(18f); curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineTo(5f); curveTo(22f, 4.45f, 21.55f, 4f, 21f, 4f); close()
            moveTo(8f, 18f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineToRelative(4f); verticalLineTo(18f); close()
            moveTo(14f, 18f); horizontalLineToRelative(-4f); verticalLineTo(6f); horizontalLineToRelative(4f); verticalLineTo(18f); close()
            moveTo(20f, 18f); horizontalLineToRelative(-4f); verticalLineTo(6f); horizontalLineToRelative(4f); verticalLineTo(18f); close()
        }
    }

    val Storage: ImageVector by lazy {
        icon("Storage") {
            moveTo(2f, 20f); horizontalLineToRelative(20f); verticalLineToRelative(-4f); horizontalLineTo(2f); verticalLineToRelative(4f); close()
            moveTo(4f, 17f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(4f); close()
            moveTo(2f, 4f); verticalLineToRelative(4f); horizontalLineToRelative(20f); verticalLineTo(4f); horizontalLineTo(2f); close()
            moveTo(6f, 7f); horizontalLineTo(4f); verticalLineTo(5f); horizontalLineToRelative(2f); close()
            moveTo(2f, 14f); horizontalLineToRelative(20f); verticalLineToRelative(-4f); horizontalLineTo(2f); verticalLineToRelative(4f); close()
            moveTo(4f, 11f); horizontalLineToRelative(2f); verticalLineToRelative(2f); horizontalLineTo(4f); close()
        }
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f)
            curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); reflectiveCurveTo(7f, 3.24f, 7f, 6f)
            verticalLineToRelative(2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(10f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(12f, 17f); curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
            reflectiveCurveToRelative(0.9f, -2f, 2f, -2f); reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
            reflectiveCurveToRelative(-0.9f, 2f, -2f, 2f); close()
            moveTo(15.1f, 8f); horizontalLineTo(8.9f); verticalLineTo(6f)
            curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f); reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f)
            verticalLineToRelative(2f); close()
        }
    }

    val LockOpen: ImageVector by lazy {
        icon("LockOpen") {
            moveTo(12f, 17f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            reflectiveCurveToRelative(-0.9f, -2f, -2f, -2f); reflectiveCurveToRelative(-2f, 0.9f, -2f, 2f)
            reflectiveCurveToRelative(0.9f, 2f, 2f, 2f); close()
            moveTo(18f, 8f); horizontalLineToRelative(-1f); verticalLineTo(6f)
            curveToRelative(0f, -2.76f, -2.24f, -5f, -5f, -5f); reflectiveCurveTo(7f, 3.24f, 7f, 6f)
            horizontalLineToRelative(1.9f); curveToRelative(0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
            reflectiveCurveToRelative(3.1f, 1.39f, 3.1f, 3.1f); verticalLineToRelative(2f); horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(10f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(10f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
        }
    }

    val Shield: ImageVector by lazy { Security }

    val RestartAlt: ImageVector by lazy {
        icon("RestartAlt") {
            moveTo(12f, 5f); verticalLineTo(2f); lineTo(8f, 6f); lineToRelative(4f, 4f); verticalLineTo(7f)
            curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f); curveToRelative(0f, 2.97f, -2.17f, 5.43f, -5f, 5.91f)
            verticalLineToRelative(2.02f); curveToRelative(3.95f, -0.49f, 7f, -3.85f, 7f, -7.93f)
            curveToRelative(0f, -4.42f, -3.58f, -8f, -8f, -8f); close()
            moveTo(6f, 13f); curveToRelative(0f, -1.65f, 0.67f, -3.15f, 1.76f, -4.24f)
            lineTo(6.34f, 7.34f); curveTo(4.9f, 8.79f, 4f, 10.79f, 4f, 13f)
            curveToRelative(0f, 4.08f, 3.05f, 7.44f, 7f, 7.93f); verticalLineToRelative(-2.02f)
            curveToRelative(-2.83f, -0.48f, -5f, -2.94f, -5f, -5.91f); close()
        }
    }

    val Speed: ImageVector by lazy {
        icon("Speed") {
            moveTo(20.38f, 8.57f); lineToRelative(-1.23f, 1.85f); curveToRelative(0.34f, 0.99f, 0.51f, 2.04f, 0.45f, 3.09f)
            horizontalLineToRelative(2f); curveToRelative(0.11f, -1.72f, -0.22f, -3.45f, -1.22f, -4.94f); close()
            moveTo(15.93f, 5.18f); lineToRelative(-1.85f, 1.23f); curveToRelative(1.49f, 0.6f, 2.75f, 1.66f, 3.63f, 3.01f)
            lineToRelative(1.75f, -1.17f); curveToRelative(-1.05f, -1.58f, -2.14f, -2.54f, -3.53f, -3.07f); close()
            moveTo(10.59f, 15.41f); curveToRelative(0.78f, 0.78f, 2.05f, 0.78f, 2.83f, 0f)
            lineToRelative(4.24f, -7.07f); lineToRelative(-7.07f, 4.24f)
            curveToRelative(-0.78f, 0.78f, -0.78f, 2.05f, 0f, 2.83f); close()
            moveTo(4f, 13f); curveToRelative(0f, -4.42f, 3.58f, -8f, 8f, -8f); verticalLineTo(3f)
            curveTo(6.48f, 3f, 2f, 7.48f, 2f, 13f); curveToRelative(0f, 2.04f, 0.62f, 3.94f, 1.67f, 5.52f)
            lineToRelative(1.66f, -1.11f); curveTo(4.49f, 16.14f, 4f, 14.63f, 4f, 13f); close()
        }
    }

    val BugReport: ImageVector by lazy {
        icon("BugReport") {
            moveTo(20f, 8f); horizontalLineToRelative(-2.81f); curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
            lineTo(17f, 4.41f); lineTo(15.59f, 3f); lineToRelative(-2.17f, 2.17f)
            curveTo(12.96f, 5.06f, 12.49f, 5f, 12f, 5f); reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f)
            lineTo(8.41f, 3f); lineTo(7f, 4.41f); lineToRelative(1.62f, 1.63f)
            curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8f); horizontalLineTo(4f); verticalLineToRelative(2f)
            horizontalLineToRelative(2.09f); curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1f)
            verticalLineToRelative(1f); horizontalLineTo(4f); verticalLineToRelative(2f); horizontalLineToRelative(2f)
            verticalLineToRelative(1f); curveToRelative(0f, 0.34f, 0.04f, 0.67f, 0.09f, 1f); horizontalLineTo(4f)
            verticalLineToRelative(2f); horizontalLineToRelative(2.81f); curveToRelative(1.04f, 1.79f, 2.97f, 3f, 5.19f, 3f)
            reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3f); horizontalLineTo(20f); verticalLineToRelative(-2f)
            horizontalLineToRelative(-2.09f); curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1f)
            verticalLineToRelative(-1f); horizontalLineToRelative(2f); verticalLineToRelative(-2f); horizontalLineToRelative(-2f)
            verticalLineToRelative(-1f); curveToRelative(0f, -0.34f, -0.04f, -0.67f, -0.09f, -1f); horizontalLineTo(20f)
            verticalLineTo(8f); close()
            moveTo(14f, 16f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
            moveTo(14f, 12f); horizontalLineToRelative(-4f); verticalLineToRelative(-2f); horizontalLineToRelative(4f); verticalLineToRelative(2f); close()
        }
    }

    val PlayArrow: ImageVector by lazy {
        icon("PlayArrow") {
            moveTo(8f, 5f); verticalLineToRelative(14f); lineToRelative(11f, -7f); close()
        }
    }

    val CenterFocusStrong: ImageVector by lazy {
        icon("CenterFocusStrong") {
            moveTo(12f, 8f); curveToRelative(-2.21f, 0f, -4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f)
            reflectiveCurveToRelative(4f, -1.79f, 4f, -4f); reflectiveCurveToRelative(-1.79f, -4f, -4f, -4f); close()
            moveTo(5f, 15f); horizontalLineTo(3f); verticalLineToRelative(4f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(4f); verticalLineToRelative(-2f); horizontalLineTo(5f); verticalLineToRelative(-4f); close()
            moveTo(5f, 5f); horizontalLineToRelative(4f); verticalLineTo(3f); horizontalLineTo(5f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineTo(5f); close()
            moveTo(19f, 3f); horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineToRelative(4f)
            verticalLineToRelative(4f); horizontalLineToRelative(2f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
            moveTo(19f, 19f); horizontalLineToRelative(-4f); verticalLineToRelative(2f); horizontalLineToRelative(4f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-4f); horizontalLineToRelative(-2f); verticalLineToRelative(4f); close()
        }
    }

    val PlaylistAddCheck: ImageVector by lazy {
        icon("PlaylistAddCheck") {
            moveTo(3f, 10f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 6f); horizontalLineToRelative(11f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(3f, 14f); horizontalLineToRelative(7f); verticalLineToRelative(2f); horizontalLineTo(3f); close()
            moveTo(20.59f, 11.93f); lineToRelative(-4.25f, 4.24f); lineToRelative(-2.12f, -2.12f)
            lineToRelative(-1.41f, 1.41f); lineTo(16.34f, 19f); lineTo(22f, 13.34f); close()
        }
    }

    val VerifiedUser: ImageVector by lazy {
        icon("VerifiedUser") {
            moveTo(12f, 1f); lineTo(3f, 5f); verticalLineToRelative(6f); curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f)
            curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f); verticalLineTo(5f); lineTo(12f, 1f); close()
            moveTo(10f, 17f); lineToRelative(-4f, -4f); lineToRelative(1.41f, -1.41f); lineTo(10f, 14.17f)
            lineToRelative(6.59f, -6.59f); lineTo(18f, 9f); lineToRelative(-8f, 8f); close()
        }
    }

    val FileUpload: ImageVector by lazy {
        icon("FileUpload") {
            moveTo(9f, 16f); horizontalLineToRelative(6f); verticalLineToRelative(-6f); horizontalLineToRelative(4f)
            lineToRelative(-7f, -7f); lineToRelative(-7f, 7f); horizontalLineToRelative(4f); close()
            moveTo(5f, 18f); horizontalLineToRelative(14f); verticalLineToRelative(2f); horizontalLineTo(5f); close()
        }
    }

    val BarChart: ImageVector by lazy {
        icon("BarChart") {
            moveTo(5f, 9.2f); horizontalLineToRelative(3f); verticalLineTo(19f); horizontalLineTo(5f); close()
            moveTo(10.6f, 5f); horizontalLineToRelative(2.8f); verticalLineTo(19f); horizontalLineToRelative(-2.8f); close()
            moveTo(16.2f, 13f); horizontalLineToRelative(2.8f); verticalLineToRelative(6f); horizontalLineToRelative(-2.8f); close()
        }
    }
}
