# 公共件（internal/，不进公开 API）

> 依据：子任务 4 实现与 reviewer 评审（含 AAR 解包实证与蓝本逐行对照）。internal 符号只在 non-ui 模块内可见，测试源集是 friend 可直测。

## NonPopup（弹层统一骨架）

- 签名：`NonPopup(onDismissRequest, modifier, useSheet: Boolean? = null, animate: Boolean = true, content: @Composable ColumnScope.() -> Unit)`。
- 尺寸分支：`useSheet == null` 时 `BoxWithConstraints { maxWidth < 600.dp }` → `ModalBottomSheet`，否则 foundation `Popup`。600dp 是 M3 Compact/Medium 分界，对应蓝本 <768px 媒体查询（tokens.css:134-155）。
- **不要改回 material3-window-size-class**：1.4.0 没有公开的 `LocalWindowWidthSizeClass`（reviewer 解包 `material3-window-size-class-android-1.4.0.aar` 实证，只有 `WindowSizeClass` / `calculateFromSize`），该依赖曾按 PRD 加入后因零使用被删。未来若在 NonTheme 全局提供 WindowSizeClass，再重新评估。
- 定位：`calculatePopupPosition(anchor: IntRect, windowSize, popupSize): IntOffset` **纯函数**（Robolectric 测不了跨窗口 Popup，定位必须 JVM 直测）：锚点下方 4dp、下方放不下翻上、右溢出收右缘、小窗钳制。另有带 `gapPx` 的重载供高密度屏换算。
- 容器视觉单一来源：`surface` 底 + `border` 1dp + `LocalNonRadius.md` + 阴影——对应蓝本 `POPOVER_SURFACE_CLASS`（select-search.tsx:20-23），4 个弹层组件共用，改视觉只改这里。
- 实验注解 `@OptIn(ExperimentalMaterial3Api::class)` 只写在文件内（ModalBottomSheet），不外泄。
- 已知留白（子任务 8/9 复核）：sheet 分支内容列复用 popup 的阴影视觉可能发灰（蓝本媒体查询钉 sheet 时无 box-shadow）。

## NonPickerTrigger（选择触发器）

- `text: String?`（null → placeholder 走 fgSubtle）、`enabled=false` → alpha 0.5 且点击不回调、无障碍名 `ariaLabel ?: placeholder`（mergeDescendants）、默认图标 `IconChevronDown`（装饰性 `clearAndSetSemantics`）、focus 边框切 `accent`。
- 内边距横向 12dp / 纵向 8dp（蓝本 px-3 py-2 量级，不做像素强锁）。
- 已知留白（子任务 9）：物理键盘 Enter 不触发 `onOpen`（蓝本 DOM button 原生触发，Compose `clickable` 不处理硬件 Enter）。

## SearchableList（可过滤列表核心）

- **禁用项导航语义（已裁决，勿再改）**：count = **全部可见项（含禁用）**，对齐蓝本 `useListNavigation(filtered.length)`（select-search.tsx:82 → Select.tsx:210）——高亮**可以**停在禁用项上（蓝本 `data-highlighted` 照挂，Select.tsx:296-300）；Enter 把高亮项**原样**交 `onPick`，**调用方自查 disabled**（Select：不回调不关闭，Select.test.tsx:225 锁定；MultiSelect 蓝本 MultiSelect.tsx:227 未查 disabled 是蓝本自身 bug，Kotlin 侧建议两处都自查）。
- 空态条件是 `visible.isEmpty()`（蓝本 Select.tsx:284）：**全禁用列表仍渲染禁用行**，不显示「无匹配选项」。
- `filterByQuery`：大小写不敏感子串匹配 label、query trim 后空 → 全量（select-search.tsx:61-65 逐字平移）。
- 高亮渲染钳制 `[0, visible.lastIndex]` **不回写调用方**（纯受控 D8a，对应蓝本 useEffect 钳制）；Enter/Click 之外的行为（单选关闭 / 多选不关 / Esc）由调用方处理。
- 键事件：Home/End 用 `Key.MoveHome` / `Key.MoveEnd`（`Key.Home` 是系统键，Compose 1.11.4 起编译期禁用）；容器双挂 `onPreviewKeyEvent` + `onKeyEvent` 同一处理器。
- 限高 288dp + `verticalScroll`（蓝本 max-h-72）；**不做** popper available-height 变量分支（Compose 无 DOM popper 的可用高度问题，research §11.4 红利 2）。
- 已知留白（子任务 9）：勾选行无 checkmark 视觉（蓝本自研行有 `absolute left-2.5 IconCheck` + `pl-8`=32px 缩进位），届时给 SearchableList 加勾选槽或组件层画。

## LabelsZh（跨组件默认文案）

- `internal object LabelsZh`：`CONFIRM`「确认」/ `CANCEL`「取消」（ConfirmProvider.tsx:61,66）、`NO_MATCH`「无匹配选项」（select-search.tsx:142）、`SEARCH_PLACEHOLDER`「搜索」（select-search.tsx:129，原文无省略号）。每条 KDoc 带蓝本 file:line。
- 组件专属 `XxxLabels` data class 不进本文件（各组件 PRD 自带），merge 模式约定：`fun XxxLabels.merge(overrides: XxxLabels?): XxxLabels = overrides ?: this`。
