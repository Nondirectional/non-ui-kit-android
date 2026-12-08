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
 * 看板四宫格：表示多列任务看板。
 */
val IconBoard: ImageVector by lazy {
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
                        "M 3.2 2.2 H 6.4 A 1 1 0 0 1 7.4 3.2 V 6.4 A 1 1 0 0 1 6.4 7.4 H 3.2 A 1 1 0 0 1 2.2 6.4 " +
                            "V 3.2 A 1 1 0 0 1 3.2 2.2 Z",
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
                        "M 9.6 2.2 H 12.8 A 1 1 0 0 1 13.8 3.2 V 6.4 A 1 1 0 0 1 12.8 7.4 H 9.6 A 1 1 0 0 1 8.6 " +
                            "6.4 V 3.2 A 1 1 0 0 1 9.6 2.2 Z",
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
                        "M 3.2 8.6 H 6.4 A 1 1 0 0 1 7.4 9.6 V 12.8 A 1 1 0 0 1 6.4 13.8 H 3.2 A 1 1 0 0 1 2.2 " +
                            "12.8 V 9.6 A 1 1 0 0 1 3.2 8.6 Z",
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
                        "M 9.6 8.6 H 12.8 A 1 1 0 0 1 13.8 9.6 V 12.8 A 1 1 0 0 1 12.8 13.8 H 9.6 A 1 1 0 0 1 8.6 " +
                            "12.8 V 9.6 A 1 1 0 0 1 9.6 8.6 Z",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
