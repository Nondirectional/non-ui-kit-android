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
 * 大脑：表示智能记忆能力。
 */
val IconBrain: ImageVector by lazy {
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
                        "M8 2.3a2.3 2.3 0 0 0-4.2 1.4c-1 .3-1.7 1.2-1.7 2.3 0 .5.1.9.4 1.3-.3.4-.4.8-.4 1.3 0 " +
                            "1.1.7 2 1.7 2.3A2.3 2.3 0 0 0 8 12.4z",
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
                        "M8 2.3a2.3 2.3 0 0 1 4.2 1.4c1 .3 1.7 1.2 1.7 2.3 0 .5-.1.9-.4 1.3.3.4.4.8.4 1.3 0 " +
                            "1.1-.7 2-1.7 2.3A2.3 2.3 0 0 1 8 12.4z",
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
                        "M8 2.3v10.1",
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
                        "M5.1 5.1h1M9.9 5.1h1M5.1 8h1M9.9 8h1",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
