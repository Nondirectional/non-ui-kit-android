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
 * 用户：表示单个人物账户。
 */
val IconUser: ImageVector by lazy {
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
                        "M 5.2 5.6 A 2.8 2.8 0 1 0 10.8 5.6 A 2.8 2.8 0 1 0 5.2 5.6 Z",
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
                        "M2.8 13.4c.7-3 2.8-4.6 5.2-4.6s4.5 1.6 5.2 4.6",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
