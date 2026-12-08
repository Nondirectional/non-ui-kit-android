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
 * 用户组：表示多个成员与协作关系。
 */
val IconUsers: ImageVector by lazy {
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
                        "M 3.2 5.2 A 2.4 2.4 0 1 0 8 5.2 A 2.4 2.4 0 1 0 3.2 5.2 Z",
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
                        "M1.8 13.2c.5-2.5 2-3.8 3.8-3.8s3.3 1.3 3.8 3.8",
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
                        "M 9.3 5.8 A 1.9 1.9 0 1 0 13.1 5.8 A 1.9 1.9 0 1 0 9.3 5.8 Z",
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
                        "M11 9.6c1.6 0 2.8 1 3.2 3",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
