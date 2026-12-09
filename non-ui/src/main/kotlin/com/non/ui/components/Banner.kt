package com.non.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.non.ui.icons.IconAlertTriangle
import com.non.ui.icons.IconInfo
import com.non.ui.icons.IconX
import com.non.ui.theme.LocalNonColors
import com.non.ui.theme.LocalNonRadius
import com.non.ui.theme.toComposeColor
import com.non.ui.tokens.NonColors

/**
 * 蓝本 Banner.tsx:5 的三个语义 tone（info / warning / danger，对应 TONE_META
 * Banner.tsx:14-18）。
 */
enum class BannerTone { Info, Warning, Danger }

/**
 * Banner 的查表样式产物（对应蓝本 TONE_META 的 box / icon / role 三项）：
 * [container] = soft 底（info 用中性 surfaceHover，不与三态语义色竞争）、
 * [content] = 同语义字色、[iconTint] = 前置图标色、[icon] = 前置图标向量、
 * [liveRegion] = 读屏播报档位（蓝本 role=status → Polite，role=alert → Assertive）。
 */
data class BannerStyle(
    val container: Color,
    val content: Color,
    val iconTint: Color,
    val icon: ImageVector,
    val liveRegion: LiveRegionMode,
)

/**
 * Banner 的样式单一来源：tone → soft 底 + 同语义字色 + 前置图标查表
 * （Banner.tsx:14-18）。[resolve] 是纯函数、非 @Composable，供纯 JVM 样式表
 * 完整性断言使用。
 *
 * 图标选型对照蓝本：info → [IconInfo]、warning → [IconAlertTriangle]、
 * danger → [IconX]（蓝本 Banner.tsx:17 用的就是 IconX，不是三角）。
 */
object BannerStyles {
    /** 按 tone 查样式；颜色全部来自 [colors]，不出现任何颜色字面量。 */
    fun resolve(
        tone: BannerTone,
        colors: NonColors,
    ): BannerStyle =
        when (tone) {
            BannerTone.Info ->
                BannerStyle(
                    container = colors.surfaceHover.toComposeColor(),
                    content = colors.fgMuted.toComposeColor(),
                    iconTint = colors.fgSubtle.toComposeColor(),
                    icon = IconInfo,
                    liveRegion = LiveRegionMode.Polite,
                )
            BannerTone.Warning ->
                BannerStyle(
                    container = colors.warningSoft.toComposeColor(),
                    content = colors.warning.toComposeColor(),
                    iconTint = colors.warning.toComposeColor(),
                    icon = IconAlertTriangle,
                    liveRegion = LiveRegionMode.Assertive,
                )
            BannerTone.Danger ->
                BannerStyle(
                    container = colors.dangerSoft.toComposeColor(),
                    content = colors.danger.toComposeColor(),
                    iconTint = colors.danger.toComposeColor(),
                    icon = IconX,
                    liveRegion = LiveRegionMode.Assertive,
                )
        }
}

/** 内距：蓝本 px-3.5 py-2.5 = 14dp / 10dp（Banner.tsx:31）。 */
private val PADDING_HORIZONTAL = 14.dp
private val PADDING_VERTICAL = 10.dp

/** 图标列与正文的间距：蓝本 gap-2 = 8px（Banner.tsx:31）。 */
private val CONTENT_GAP = 8.dp

/** 图标顶部对齐偏移：蓝本 mt-0.5 = 2px（Banner.tsx:33）。 */
private val ICON_TOP_OFFSET = 2.dp

/** 正文段落间距：自定 4dp（蓝本 Tailwind preflight 下 <p> 紧贴为 0），多段堆叠取可读性。 */
private val BODY_GAP = 4.dp

/**
 * inline 常驻提示条（页面 / 区块级，与 toast 的瞬时性互补）：蓝本 Banner.tsx:25-39。
 *
 * 蓝本对照：`role={meta.role}`（Banner.tsx:29）→ `liveRegion`（status = Polite、
 * alert = Assertive，读屏即时报）；前置图标 `aria-hidden`（Banner.tsx:33）→
 * `Icon(contentDescription = null)`；正文 `min-w-0 flex-1` 块级容器（Banner.tsx:36）
 * → 权重占满剩余宽度、内部按列纵向排列。
 *
 * 与蓝本的一处签名偏差：正文槽位是 `ColumnScope` 而非 PRD 初稿写的 `RowScope`
 * ——蓝本正文容器是块级 div（多段落纵向堆叠），给 RowScope 会让调用方误用
 * `Modifier.weight` 而在 Column 里失效（详见回报）。
 *
 * @param modifier 外部布局修饰符，内部样式在其后 then（本组件默认填满宽度）。
 * @param tone 语义 tone，默认 [BannerTone.Info]（Banner.tsx:25）。
 * @param content 正文区，可含多段文字；按列纵向排列。
 */
@Composable
fun Banner(
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.Info,
    content: @Composable ColumnScope.() -> Unit,
) {
    val style = BannerStyles.resolve(tone, LocalNonColors.current)
    val shape = RoundedCornerShape(LocalNonRadius.current.md.dp)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(shape)
                .background(style.container)
                .padding(horizontal = PADDING_HORIZONTAL, vertical = PADDING_VERTICAL)
                .semantics { liveRegion = style.liveRegion },
        horizontalArrangement = Arrangement.spacedBy(CONTENT_GAP),
        verticalAlignment = Alignment.Top,
    ) {
        // 图标是装饰性的（蓝本 aria-hidden）：色由 tone 查表的 iconTint 承载。
        Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.iconTint,
            modifier = Modifier.padding(top = ICON_TOP_OFFSET),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(BODY_GAP),
            content = content,
        )
    }
}
