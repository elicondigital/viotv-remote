package dev.tvhome.remote.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object RemoteIcons {
    val TvMic: ImageVector by lazy {
        ImageVector.Builder(
            name = "TvMic",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.5f, 5.5f)
                lineTo(20.5f, 5.5f)
                lineTo(20.5f, 16.2f)
                lineTo(3.5f, 16.2f)
                close()
                moveTo(9f, 19.2f)
                lineTo(15f, 19.2f)
                moveTo(12f, 16.2f)
                lineTo(12f, 19.2f)
            }
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 8.1f)
                curveTo(10.9f, 8.1f, 10f, 9f, 10f, 10.1f)
                lineTo(10f, 11.6f)
                curveTo(10f, 12.7f, 10.9f, 13.6f, 12f, 13.6f)
                curveTo(13.1f, 13.6f, 14f, 12.7f, 14f, 11.6f)
                lineTo(14f, 10.1f)
                curveTo(14f, 9f, 13.1f, 8.1f, 12f, 8.1f)
                close()
            }
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(8.8f, 11.7f)
                curveTo(8.8f, 13.5f, 10.2f, 14.8f, 12f, 14.8f)
                curveTo(13.8f, 14.8f, 15.2f, 13.5f, 15.2f, 11.7f)
                moveTo(12f, 14.8f)
                lineTo(12f, 15.6f)
            }
        }.build()
    }

    val Dictate: ImageVector by lazy {
        ImageVector.Builder(
            name = "Dictate",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.4f, 4.6f)
                lineTo(19.6f, 4.6f)
                curveTo(20.4f, 4.6f, 21.1f, 5.3f, 21.1f, 6.1f)
                lineTo(21.1f, 14.2f)
                curveTo(21.1f, 15f, 20.4f, 15.7f, 19.6f, 15.7f)
                lineTo(13.1f, 15.7f)
                lineTo(9.1f, 19.4f)
                lineTo(9.1f, 15.7f)
                lineTo(4.4f, 15.7f)
                curveTo(3.6f, 15.7f, 2.9f, 15f, 2.9f, 14.2f)
                lineTo(2.9f, 6.1f)
                curveTo(2.9f, 5.3f, 3.6f, 4.6f, 4.4f, 4.6f)
                close()
            }
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.6f, 8.6f)
                lineTo(17.4f, 8.6f)
                moveTo(6.6f, 11.8f)
                lineTo(14.6f, 11.8f)
            }
        }.build()
    }

    val Unplug: ImageVector by lazy {
        ImageVector.Builder(
            name = "Unplug",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.2f, 8.2f)
                lineTo(5.6f, 10.8f)
                curveTo(4.4f, 12f, 4.4f, 14f, 5.6f, 15.2f)
                lineTo(8.8f, 18.4f)
                curveTo(10f, 19.6f, 12f, 19.6f, 13.2f, 18.4f)
                lineTo(15.8f, 15.8f)
                moveTo(15.8f, 15.8f)
                lineTo(18.4f, 13.2f)
                curveTo(19.6f, 12f, 19.6f, 10f, 18.4f, 8.8f)
                lineTo(15.2f, 5.6f)
                curveTo(14f, 4.4f, 12f, 4.4f, 10.8f, 5.6f)
                lineTo(8.2f, 8.2f)
                moveTo(9.4f, 4.2f)
                lineTo(7.6f, 2.4f)
                moveTo(14.6f, 19.8f)
                lineTo(16.4f, 21.6f)
                moveTo(4.2f, 9.4f)
                lineTo(2.4f, 7.6f)
                moveTo(19.8f, 14.6f)
                lineTo(21.6f, 16.4f)
                moveTo(4f, 20f)
                lineTo(20f, 4f)
            }
        }.build()
    }

    val VolumeUp: ImageVector by lazy { volumeIcon(plus = true) }
    val VolumeDown: ImageVector by lazy { volumeIcon(plus = false) }

    private fun volumeIcon(plus: Boolean): ImageVector {
        return ImageVector.Builder(
            name = if (plus) "VolumeUpRocker" else "VolumeDownRocker",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 9.2f)
                lineTo(7.2f, 9.2f)
                lineTo(11.2f, 5.8f)
                lineTo(11.2f, 18.2f)
                lineTo(7.2f, 14.8f)
                lineTo(4f, 14.8f)
                close()
            }
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(14.2f, 9.2f)
                curveTo(15.3f, 10.2f, 15.3f, 13.8f, 14.2f, 14.8f)
            }
            path(
                fill = SolidColor(Color.Transparent),
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                if (plus) {
                    moveTo(18.2f, 8.4f)
                    lineTo(18.2f, 15.6f)
                    moveTo(14.6f, 12f)
                    lineTo(21.8f, 12f)
                } else {
                    moveTo(15.2f, 12f)
                    lineTo(21.4f, 12f)
                }
            }
        }.build()
    }
}
