@file:Suppress("MagicNumber") // 这里的字面量是 PRD 锁定的期望值，不是实现里的魔法数字。

package com.non.ui.tokens

import kotlin.reflect.full.memberProperties
import kotlin.reflect.full.primaryConstructor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** 令牌一致性：把 PRD 的 22 色取值表逐字段锁死，防止手抄错或后续误改。 */
class NonColorsTest {
    private val light = NonLightColors()
    private val dark = NonDarkColors()

    @Test
    fun `亮色 22 个字段与 PRD 取值表逐项一致`() {
        assertToken(0xFFF9FAFBUL, light.bg, "bg")
        assertToken(0xFFF3F4F6UL, light.sidebar, "sidebar")
        assertToken(0xFFFFFFFFUL, light.surface, "surface")
        assertToken(0x0A000000UL, light.surfaceHover, "surfaceHover")
        assertToken(0xFFE5E7EBUL, light.border, "border")
        assertToken(0xFFD1D5DCUL, light.borderStrong, "borderStrong")
        assertToken(0xFF101828UL, light.fg, "fg")
        assertToken(0xFF4A5565UL, light.fgMuted, "fgMuted")
        assertToken(0xFF99A1AFUL, light.fgSubtle, "fgSubtle")
        assertToken(0xFF863BFFUL, light.accent, "accent")
        assertToken(0xFFFFFFFFUL, light.accentFg, "accentFg")
        assertToken(0x1A863BFFUL, light.accentSoft, "accentSoft")
        assertToken(0xFF0D1117UL, light.codeBg, "codeBg")
        assertToken(0xFFC9D1D9UL, light.codeFg, "codeFg")
        assertToken(0xFFE7000BUL, light.danger, "danger")
        assertToken(0xFFFFFFFFUL, light.dangerFg, "dangerFg")
        assertToken(0x1AE7000BUL, light.dangerSoft, "dangerSoft")
        assertToken(0xFF009966UL, light.success, "success")
        assertToken(0x1A009966UL, light.successSoft, "successSoft")
        assertToken(0xFFE17100UL, light.warning, "warning")
        assertToken(0x1AE17100UL, light.warningSoft, "warningSoft")
        assertToken(0x4D000000UL, light.overlay, "overlay")
    }

    @Test
    fun `暗色 22 个字段与 PRD 取值表逐项一致`() {
        assertToken(0xFF0A0B0DUL, dark.bg, "bg")
        assertToken(0xFF0D0E11UL, dark.sidebar, "sidebar")
        assertToken(0xFF101114UL, dark.surface, "surface")
        assertToken(0x0BFFFFFFUL, dark.surfaceHover, "surfaceHover")
        assertToken(0x12FFFFFFUL, dark.border, "border")
        assertToken(0x1FFFFFFFUL, dark.borderStrong, "borderStrong")
        assertToken(0xFFE8EAECUL, dark.fg, "fg")
        assertToken(0xFF9DA1A8UL, dark.fgMuted, "fgMuted")
        assertToken(0xFF62666EUL, dark.fgSubtle, "fgSubtle")
        assertToken(0xFFA06FFFUL, dark.accent, "accent")
        assertToken(0xFF1A1030UL, dark.accentFg, "accentFg")
        assertToken(0x29A06FFFUL, dark.accentSoft, "accentSoft")
        assertToken(0xFF0D1117UL, dark.codeBg, "codeBg")
        assertToken(0xFFC9D1D9UL, dark.codeFg, "codeFg")
        assertToken(0xFFE5655EUL, dark.danger, "danger")
        assertToken(0xFFFFFFFFUL, dark.dangerFg, "dangerFg")
        assertToken(0x24E5655EUL, dark.dangerSoft, "dangerSoft")
        assertToken(0xFF4CC38AUL, dark.success, "success")
        assertToken(0x244CC38AUL, dark.successSoft, "successSoft")
        assertToken(0xFFE0A83EUL, dark.warning, "warning")
        assertToken(0x24E0A83EUL, dark.warningSoft, "warningSoft")
        assertToken(0x99000000UL, dark.overlay, "overlay")
    }

    @Test
    fun `字段集合与顺序严格等于 22 个语义名`() {
        assertEquals(22, expectedNames.size)
        assertEquals(expectedNames, NonColors::class.primaryConstructor?.parameters?.map { it.name })
        assertEquals(
            expectedNames.toSet(),
            NonColors::class.memberProperties.map { it.name }.toSet(),
        )
    }

    @Test
    fun `ULong 打包格式硬锁：高 32 位 ARGB、低 32 位为 0（Compose Color 色域槽位）`() {
        // 不经过生产代码的 argb() 工厂，直接断言 value 的位布局——改了 shl 32 这里必须红
        assertEquals(0xFF863BFF00000000UL, NonColor.argb(0xFF863BFFUL).value)
        assertEquals(0x1A863BFF00000000UL, NonColor.argb(0x1A863BFFUL).value)
        assertEquals(0uL, NonColor.argb(0xFF863BFFUL).value and 0xFFFFFFFFUL, "低 32 位必须是 0，否则 Compose 读成非法色域")
    }

    @Test
    fun `四参工厂与单参工厂等价，分量越界抛 IllegalArgumentException`() {
        assertEquals(NonColor.argb(0xFF, 0x86, 0x3B, 0xFF), NonColor.argb(0xFF863BFFUL))
        assertEquals(NonColor.rgb(0x86, 0x3B, 0xFF), NonColor.argb(0xFF863BFFUL))
        assertFailsWith<IllegalArgumentException> { NonColor.argb(256, 0, 0, 0) }
        assertFailsWith<IllegalArgumentException> { NonColor.rgb(0, -1, 0) }
    }

    @Test
    fun `代码块与危险前景色明暗同值`() {
        assertEquals(light.codeBg, dark.codeBg, "codeBg")
        assertEquals(light.codeFg, dark.codeFg, "codeFg")
        assertEquals(light.dangerFg, dark.dangerFg, "dangerFg")
    }

    private fun assertToken(
        expectedArgb: ULong,
        actual: NonColor,
        name: String,
    ) {
        assertEquals(NonColor.argb(expectedArgb), actual, name)
    }

    private companion object {
        val expectedNames =
            listOf(
                "bg",
                "sidebar",
                "surface",
                "surfaceHover",
                "border",
                "borderStrong",
                "fg",
                "fgMuted",
                "fgSubtle",
                "accent",
                "accentFg",
                "accentSoft",
                "codeBg",
                "codeFg",
                "danger",
                "dangerFg",
                "dangerSoft",
                "success",
                "successSoft",
                "warning",
                "warningSoft",
                "overlay",
            )
    }
}
