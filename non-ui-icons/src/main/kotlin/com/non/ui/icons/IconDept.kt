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
 * 部门：表示组织层级关系。
 */
val IconDept: ImageVector by lazy {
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
                        "M 6.5 1.9 H 9.5 A 0.8 0.8 0 0 1 10.3 2.7 V 4.3 A 0.8 0.8 0 0 1 9.5 5.1 H 6.5 A 0.8 0.8 0 " +
                            "0 1 5.7 4.3 V 2.7 A 0.8 0.8 0 0 1 6.5 1.9 Z",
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
                        "M8 5.1v2.2M3 7.3h10M4.3 7.3v1.9M11.7 7.3v1.9",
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
                        "M 2.5 9.2 H 6.1 A 0.8 0.8 0 0 1 6.9 10 V 11.6 A 0.8 0.8 0 0 1 6.1 12.4 H 2.5 A 0.8 0.8 0 " +
                            "0 1 1.7 11.6 V 10 A 0.8 0.8 0 0 1 2.5 9.2 Z",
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
                        "M 9.9 9.2 H 13.5 A 0.8 0.8 0 0 1 14.3 10 V 11.6 A 0.8 0.8 0 0 1 13.5 12.4 H 9.9 A 0.8 " +
                            "0.8 0 0 1 9.1 11.6 V 10 A 0.8 0.8 0 0 1 9.9 9.2 Z",
                    ),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.4f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }.build()
}
