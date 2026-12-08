# Journal - non (Part 1)

> AI development session journal
> Started: 2026-12-08

---



## Session 1: non-ui-kit-android 规划完成 + 子任务 1 脚手架落地
<!-- trellis-session: v=2 fp=218823577273cea7 -->

**Date**: 2026-12-08
**Task**: non-ui-kit-android 规划完成 + 子任务 1 脚手架落地
**Branch**: `main`

### Summary

父任务 12-08-non-ui-kit 规划：D1–D9 决策（Compose / minSdk 26 / 全量 38 组件细拆 / mavenLocal / 4 模块按层切 / JVM+Robolectric / Markwon / 纯受控+样式对象 / spec 按模块切），3 份 research，16 子任务地图。子任务 1 脚手架：Android SDK 安装、5 模块 Gradle 工程、ktlint/detekt/maven-publish/Robolectric SDK 36 全链路跑通，publishToMavenLocal 4 artifact。关键发现：Compose BOM 2026.12.00 要求 AGP ≥ 9.1（aar-metadata），锁 2026.06.01（m3 1.4.0）；TextFieldState 在 foundation 1.11.4 已 stable。spec/android 三文件已回填脚手架期契约。

### Git Commits

| Hash | Message |
|------|---------|
| `0cdd2b9` | docs(spec): 回填脚手架期契约 + 子任务 1 收口 |

### Status

[OK] **Completed**


## Session 2: 子任务 2：令牌系统 + NonTheme 落地
<!-- trellis-session: v=2 fp=cc148194f3bfcc06 -->

**Date**: 2026-12-08
**Task**: 子任务 2：令牌系统 + NonTheme 落地
**Branch**: `main`

### Summary

non-ui-tokens：NonColor（ULong = ARGB shl 32）/ NonColors 22 色 × 明暗 / NonRadius / NonThemeMode；non-ui/theme：NonTheme 三态 + LocalNonColors + toM3 36 槽位。三条源码守卫（颜色字面量 / 零暗色分支 / 禁 MaterialTheme.colorScheme）扫三模块 + 自证用例 + fail-fast。关键发现：Compose Color(ULong) 要 ARGB 在高 32 位（直接传 32 位会 AIOOBE 63）；ktlint_code_style 有效值是 ktlint_official；@Composable 命名豁免走 editorconfig + detekt ignoreAnnotated。reviewer 字节码级核实 44/44 色值与 Color 同构。6 commits (0ad0fc0..f224ea3)。

### Git Commits

| Hash | Message |
|------|---------|
| `f224ea3` | docs(spec): 令牌命名/打包格式 + 守卫测试规则回填 |

### Status

[OK] **Completed**
