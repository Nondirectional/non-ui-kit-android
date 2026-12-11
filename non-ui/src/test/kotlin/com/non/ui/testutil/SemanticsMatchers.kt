package com.non.ui.testutil

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.test.SemanticsMatcher

/**
 * 测试库 1.11.4 没有公开的 hasRole，按语义键自行断言（原 RadioGroupTest 内联版上收，
 * 供多个测试类共用）。
 */
fun hasRole(role: Role): SemanticsMatcher =
    SemanticsMatcher("has Role.$role") { node ->
        node.config.contains(SemanticsProperties.Role) && node.config[SemanticsProperties.Role] == role
    }

/**
 * 期望某语义属性等于给定值（NonFocusable.FocusRingApplied 等自建 key 用）。
 * 库里的 expectValue 是 SemanticsMatcher.Companion 成员，包一层便于测试代码直呼。
 */
fun <T> expectValue(
    key: SemanticsPropertyKey<T>,
    value: T,
): SemanticsMatcher = SemanticsMatcher.expectValue(key, value)

/**
 * 期望节点未设置 StateDescription 语义属性（对应「属性不存在」而非「属性为空串」）。
 * 库里只有 hasStateDescription(String)（空串也匹配已设置的属性），无法表达这个断言。
 */
fun hasNoStateDescription(): SemanticsMatcher =
    SemanticsMatcher("has no StateDescription") { node -> !node.config.contains(SemanticsProperties.StateDescription) }
