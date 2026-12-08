// stroke 用 Color.Black 占位，tint 由调用方 Icon(imageVector, tint = …) 覆盖（默认 LocalContentColor）。

package com.non.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * 反馈：表示用户意见与回访记录。
 */
val IconFeedback: ImageVector by lazy {
    ImageVector
        .Builder(
            defaultWidth = 16.dp,
            defaultHeight = 16.dp,
            viewportWidth = 16f,
            viewportHeight = 16f,
        ).apply {
            addPath(
                pathData =
                    addPathNodes(
                        "M13.2 8.2c0 2.7-2.3 4.8-5.2 4.8-.6 0-1.2-.1-1.7-.3L3 14l.8-2.4A4.6 4.6 0 0 1 2.8 " +
                            "8.2c0-2.7 2.3-4.8 5.2-4.8s5.2 2.1 5.2 4.8z",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData =
                    addPathNodes(
                        "M8 6.2v2.4",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            addPath(
                pathData =
                    addPathNodes(
                        "M 7.9 10.2 A 0.1 0.1 0 1 0 8.1 10.2 A 0.1 0.1 0 1 0 7.9 10.2 Z",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
