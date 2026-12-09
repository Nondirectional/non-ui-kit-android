# implement.md — non-ui-kit-android 父任务执行计划

> 父任务本身**不直接写组件代码**。它负责：① 建子任务树并按序推进；② 每个子任务完成后做集成检查；
> ③ 最后一个子任务做全量收口。每个子任务的详细 checklist 在各自的 `implement.md`。
> 设计依据：`design.md`（章节号 §x.y 在子任务 PRD 里直接引用）。

---

## 0. 推进方式（主会话约定）

- 每个子任务：`task.py create --parent .trellis/tasks/12-08-non-ui-kit` → 写子任务 `prd.md`（引用父 design §）→ `task.py start` → 派 `worker` 实现 → 派 `reviewer` 检查 → 集成验证 → `task.py archive`。
- **一次只 start 一个子任务**；父任务保持 `planning` 直到子任务 1 启动前（子任务 1 的 PRD 即父任务的「实施批准」）。
- 子任务完成后**在本文件 §3 的表格里打勾**并写一行「实际偏差」。

---

## 1. 全局验证命令（每个子任务收口必跑）

```bash
# 工程（子任务 1 建好后才有）
./gradlew ktlintCheck detekt                         # 静态检查
./gradlew :non-ui-tokens:test                        # 纯 JVM 守卫（ms 级）
./gradlew :non-ui:testDebugUnitTest                  # Robolectric 契约（2-5 s/类）
./gradlew :non-ui-markdown:testDebugUnitTest         # 仅子任务 15 后
./gradlew publishToMavenLocal                        # 发布链路
# llms 双向锁（子任务 16 后为全量；之前只锁已落地组件）
./gradlew :non-ui:testDebugUnitTest --tests "*LlmsIndexTest*"
```

**未安装 Android SDK 时**（当前状态，PRD「本机环境」）：先按子任务 1 的 PRD 装 cmdline-tools + `platforms;android-36` + `build-tools;36.0.0`，设 `ANDROID_HOME` 与 `local.properties`。

---

## 2. 子任务执行顺序与依赖

```
1 脚手架 ──► 2 令牌 ──► 3 图标 ──► 6 基础展示 ──► 7 表单基座 ──► 8 浮层 ──► 15 Markdown
   │           │                    │                 │             │
   │           └──► 4 公共件 ───────┘                 ├──► 9 选择器 ──► 10 日期
   │                    │                              │        │
   └──► 5 纯函数 ───────┘                              │        └──► 12 数据表格
                        │                              │
                        └──────────────────────────────┴──► 11 精度输入
                                                       13 版式交互（依赖 5, 6）
                                                       14 聊天（依赖 7, 13）
16 文档收口（依赖 1–15 全部）
```

---

## 3. 子任务清单

### ☑ 1. 工程脚手架 + SDK + spec 骨架 　✅ 2026-12-08 完成（commit 0593c61..5823536）
- **入口**：父 design §1.1 / §1.2；PRD D2 / D4 / D5 / D6 / D9。
- **产出**：
  - Git init（`.gitignore` 含 `local.properties` / `.gradle` / `build/` / `*.iml`）；`settings.gradle.kts` 含 5 模块；`gradle/libs.versions.toml`（版本基线按 design §1.1 表）；Gradle wrapper（8.1x）。
  - 4 库模块 `build.gradle.kts`（`non-ui-tokens` = `kotlin("jvm")`，其余 `com.android.library`，统一 `compileSdk=36 / minSdk=26`，不上 desugaring）；`sample-app` 空壳（`Application` + 一个 `Text("non-ui")`）。
  - `maven-publish`：每个库模块 `singleVariant("release") { withSourcesJar() }`，`group = "com.non.ui"`，`version = "0.1.0"`；`publishToMavenLocal` 跑通并在 `~/.m2` 看到 pom。
  - ktlint-gradle 15.0.0 + detekt 1.23.8（根 `build.gradle.kts` `plugins` + `subprojects { apply }`）。
  - 测试基建：`non-ui-tokens` 一个 `1+1=2` JVM 测试；`non-ui` 一个 Robolectric `@Config(sdk=[36])` + `createComposeRule()` 的 `Text("hi")` 冒烟测试——**这是 Robolectric 4.18 + sdk 36 + JDK 21 组合的验证点**。
  - `.trellis/spec/` 重组：删 `backend/` `frontend/`；建 `android/` `tokens/` `components/` `markdown/` 各含 `index.md`（Pre-Dev Checklist + Quality Check 骨架）+ design 列出的文件名（空但带章节标题）；改 `00-bootstrap-guidelines/prd.md` 指向新结构。
- **验证**：`./gradlew build publishToMavenLocal` 全绿；`./gradlew :non-ui:testDebugUnitTest` 冒烟通过。
- **回滚点**：整个工程是新建目录，回滚 = 删文件；无存量代码风险。
- **风险**：① Android SDK 安装约 1-2 GB，可能需镜像；② Robolectric 首次下载 `android-all-instrumented-36` 约 100 MB+；③ AGP 8.10 + Gradle 版本匹配（AGP 8.10 需 Gradle ≥ 8.11.1）。
- **实际偏差**：① **Compose BOM 2026.12.00 → 2026.06.01**（m3 1.5.0 → 1.4.0）：2026.12.00 全部 Compose artifact 在 `aar-metadata` 要求 AGP ≥ 9.1，AGP 8.x 硬错误（`checkDebugAarMetadata` 实证）；research §A 漏查此项，已加勘误；design §1.1 / §7 / §8 已同步。净影响：`BasicAlertDialog` / `ExposedDropdownMenuBox` 退回 `@ExperimentalMaterial3Api`（组件内 `@OptIn`），`TextFieldState` 在 foundation 1.11.4 已 stable——不改架构。② AGP 用 8.13.0 + Gradle 8.14.3（非 PRD 表的 8.10 线，在允许范围内）。③ 库模块依赖用 `api` 而非 `implementation`（reviewer 修正：公开签名暴露 tokens / Compose 类型）。④ Worker 首跑被 acp-delegate 空闲看门狗（5 min 无工具调用）误杀于 SDK 下载等待——**后续子任务派发时必须要求长任务后台 + 轮询**（已写进 spec `android/testing.md`）。⑤ spec 正文：quality-guidelines / kotlin-style / testing 三文件已由本子任务回填脚手架期契约（BOM/AGP 耦合、KGP 2.4 compilerOptions、ui-test-manifest、Robolectric JDK 21），剩余待 00-bootstrap。

### ☑ 2. 令牌系统 + NonTheme 　✅ 2026-12-08 完成
- **入口**：design §2.1 / §2.2；D8c。
- **依赖**：1。
- **产出**：`non-ui-tokens`：`NonColor` / `NonColors`（22 字段）/ `NonRadius` / `NonThemeMode` / `Light.kt` / `Dark.kt`。`non-ui/theme`：`toComposeColor()` / `NonTypography` / `LocalNonColors` / `LocalNonRadius` / `NonTheme(mode)` / `NonColors.toM3()`。
- **测试**（design §5.3）：① 明暗各 22 字段非 `Unspecified`、`codeBg` / `codeFg` / `dangerFg` 明暗同值；② 字段名集合 = PRD 22 色清单（反射）；③ `toM3()` 每个 `ColorScheme` 字段 ∈ `NonColors` 字段集合；④ Robolectric：`NonTheme(Light)` / `NonTheme(Dark)` 下 `LocalNonColors.current` 分别 == `NonLightColors()` / `NonDarkColors()`。
- **llms**：登记 `tokens/*` 与 `theme/*` 条目。
- **回滚点**：独立模块 + `theme/` 包，可整体删除。
- **实际偏差**：① PRD 的 ULong 是 32 位 ARGB，Compose `Color(ULong)` 要高 32 位——`NonColor.argb()` 工厂 `shl 32`（worker 发现，design §2.1 已同步，主会话补硬锁测试）。② 守卫扩到三模块 + 正则补 Float/命名参数/android.graphics.Color + 白名单按路径 + 找不到根目录默认 fail（reviewer 发现 PRD 缺口）。③ `.editorconfig` `ktlint_official` + `@Composable` 命名豁免（ktlint + detekt）——后续组件不用逐个 `@Suppress`。④ reviewer 核实 44/44 色值精确、`Color(value)` 字节码级同构、`toM3` 36 槽位逐项一致、`argb` 重载无 Int→ULong 歧义。⑤ 未采纳：dark 下 `surfaceContainerLowest/Highest` 层级倒置（判断题，兜底轨可接受）。

### ☑ 3. 图标 　✅ 2026-12-08 完成 37 个
- **入口**：design §4.8。
- **依赖**：2（取 `LocalContentColor` tint）。
- **产出**：`non-ui-icons/Icon*.kt` × 37（蓝本 `icons.tsx` 的 SVG `d` 字符串原样进 `addPathNodes()`，stroke 1.4f / Round / viewport 16）+ `Icons.kt` 聚合 `NonIcons`。
- **测试**：① `NonIcons.size == 37`；② 每个 `ImageVector` `viewportWidth == 16f` 且根 path `strokeLineWidth == 1.4f`；③ 名称集合 == 蓝本 `llms.txt:79` 名单。
- **llms**：`icons/Icons.kt` 一条。
- **回滚点**：独立模块。
- **实际偏差**：① rect/circle 24 节点几何等价转 path（reviewer 全量复算）；② IconMore/IconStop 主会话裁决改回蓝本实心形态（worker 按 PRD 硬契约描边化了）；③ IconDownload 蓝本 d 本就越界（bug-for-bug 保留）；④ 实参名 pathData；⑤ detekt PropertyNaming 未触发零豁免。

### ☑ 4. 公共件 　✅ 2026-12-08 完成（internal）
- **入口**：design §3.3；`high-difficulty-components.md` §11.3。
- **依赖**：2。
- **产出**：`non-ui/internal/`：`NonPopup`（Popup / ModalBottomSheet 按 `LocalWindowWidthSizeClass` 分支；外部点击 / Back 关闭；容器 token 化）、`NonPickerTrigger`、`SearchableList`（`filterByQuery` + 键盘导航 + 高亮钳制 + `bringIntoView`）、`Labels.kt`（merge 模式）。
- **测试**：Robolectric 契约：① `NonPopup` Compact 宽度下渲染 sheet 分支 / 宽屏渲染 Popup 分支；② 外部点击触发 `onDismiss`；③ `SearchableList.filterByQuery` 大小写不敏感、`↑↓` 循环、高亮项可见。
- **llms**：`internal/` **不登记**（对应蓝本 `select-search.tsx` 不进 barrel）；在 llms 引言「规约」节提一句。
- **回滚点**：`internal/` 包。

### ☑ 5. 纯函数：DateUtils / DiffLines / ChatStreamReducer
- **入口**：design §4.9 / §4.5；`high-difficulty-components.md` §1（date 12 函数签名）/ §5（diff）/ §10（reducer）。
- **依赖**：1（只需工程）。
- **产出**：`non-ui/utils/DateUtils.kt`（`java.time`）、`utils/DiffLines.kt`、`chat/ChatStreamReducer.kt` + `ChatStreamModels.kt`。
- **测试**：蓝本 `date.test.ts`（32）/ `diff.test.ts`（6）/ `streamReducer.test.ts`（20）**逐条平移**为 Kotlin JVM 测试；diff 必须含「del 在 add 前」用例。
- **llms**：3 条。
- **回滚点**：3 个文件。
- **实际偏差**：① PRD R3 签名草案错（flushDue 实为 (map, conversationIds)、finalize 实为 (state, event)），取蓝本；② daysInMonth 越界月蓝本 undefined ≠ Kotlin 0 兜底（未定义行为，KDoc 注明）；③ MonthCell 补位格非 null；④ DiffLineType 枚举名与蓝本字面量映射；⑤ jsDateTime 复刻 JS Date 0-99 年映射（蓝本真实依赖）+ 越界进位，双端实测一致；⑥ 导出实为 15 声明。
- **实际偏差**：① **禁用项导航语义改对齐蓝本**（count 含禁用、高亮可停禁用项、调用方自查 disabled——PRD 写「跳过禁用」是错的，Select.test.tsx:225 锁定蓝本行为，子任务 9 受益）；② LocalWindowWidthSizeClass 在 1.4.0 不存在（AAR 解包实证）→ BoxWithConstraints(<600dp)，window-size-class 依赖零使用已删；③ LabelsZh.kt 文件名 + UPPER_SNAKE 常量；④ 弱测试修复 + 3 条新语义测试（SearchableListTest 13 条）；⑤ checkmark/物理 Enter/sheet 阴影留给子任务 9。
- **可并行**：与 2 / 3 / 4 无代码依赖，可并行派发。

### ☑ 6. 基础展示 　✅ 2026-12-08 完成 基础展示 12 件
- **组件**：Button · IconButton · Badge · Dot · StatusDot · Banner · InlineCode · Card 套件（6）· NavItem · EmptyState · PageHeader · FormField。
- **入口**：design §3.2（样式对象）/ §3.4（无障碍）；蓝本各 `*.tsx` + `*.test.tsx`。
- **依赖**：2, 3。
- **产出**：12 个组件文件 + 12 个 `XxxStyle` / `XxxStyles` + 12 个 `XxxTest.kt`。
- **测试**：蓝本各 `*.test.tsx` 契约逐条平移（语义树断言）；每个 `XxxStyles.resolve` 全组合 ∈ `NonColors`（纯 JVM）；`renderInTheme` 双跑一致。
- **llms**：12 条。
- **回滚点**：按文件；`FormFielld` 依赖 `InlineCode`（hint 槽可选），其余独立。
- **实际偏差**：① 双 worker 撞 30m 看门狗两轮（产出 95% 在盘，resumeFrom 续跑收尾）——行长 ≤120 纪律进 spec；② 蓝本 66 it → Kotlin 77 测试（含 12 条样式完整性守卫，R2 首次落地）；③ 有意偏差裁决：spinner 可读、Dot clearAndSetSemantics 保留、ghost 统一禁用透明；④ 样式可见性约定（有变体公开 / 无变体 internal）；⑤ reviewer 应修全清（NavItem alpha 顺序 bug、spinner track、弱断言补强）；⑥ focus 环缺口全组性留待统一焦点策略。
- **注意**：`IconButton.tooltip` 参数本子任务先不实现（依赖 Tooltip，子任务 7），留 TODO 并在 7 回补。

### ☐ 7. 表单基座 6 件
- **组件**：Input · Textarea · Switch · Checkbox · RadioGroup（+Item）· Tooltip。
- **入口**：design §4.1（Input 走 `BasicTextField` + `TextFieldState`）/ §4.6（Tooltip `@OptIn` 隔离）。
- **依赖**：6。
- **产出**：6 组件 + 样式对象 + 契约测试；回补 `IconButton.tooltip`。
- **测试**：蓝本 `Input.test` / `Textarea.test` / `Switch.test` / `Checkbox.test`（含 Indeterminate）/ `RadioGroup.test`（点击已选不触发）/ `Tooltip.test`。
- **llms**：6 条（+ IconButton 条目更新）。
- **风险**：`TextFieldState` API 在 material3 1.5.0 的确切签名（`BasicTextField(state: TextFieldState, ...)`）以 IDE 补全为准；`TooltipBox` 实验注解。
- **回滚点**：按文件。

### ☐ 8. 浮层 3 件
- **组件**：AppDialog · `NonConfirmHost` + `rememberConfirm()` · `NonToastHost` + `rememberToast()`。
- **入口**：design §4.6 / §3.3（NonPopup）。
- **依赖**：4, 7。
- **产出**：3 组件 + 契约测试。
- **测试**：蓝本 `Dialog.test`（width 档、footer 槽、关闭钮）/ `ConfirmProvider.test`（`confirm()` suspend 返回 true/false、danger 态）/ `ToastProvider.test`（4 级、点击关闭、自动消失用 `mainClock.advanceTimeBy(3500)`）。
- **llms**：3 条。
- **回滚点**：按文件。

### ☐ 9. 选择器 3 件
- **组件**：Select · MultiSelect · Tabs 套件（4）。
- **入口**：design §4.1（Select 单一路径）/ §4.2（Tabs 走 `SegmentedButton`）；`high-difficulty-components.md` §8。
- **依赖**：4, 7。
- **产出**：3 组件 + 契约测试。
- **测试**：蓝本 `Select.test`（26 条）/ `MultiSelect.test`（18 条）/ `Tabs.test`——逐条平移，`aria-activedescendant` 契约改为 `selected` 语义。
- **llms**：3 条。
- **回滚点**：按文件。

### ☐ 10. 日期 3 件
- **组件**：DatePicker · CalendarPanel（导出件）· DateTimePicker。
- **入口**：design §4.1（月历自建，周一起始硬契约）；`high-difficulty-components.md` §1 / §2。
- **依赖**：5, 9（`NonPickerTrigger`）。
- **产出**：3 组件 + `WEEKDAY_LABELS` + 契约测试。
- **测试**：蓝本 `DatePicker.test`（17）/ `DateTimePicker.test`（8）逐条；含「周一起始：2026-08-01 周六落首行第 6 列」「跨年翻月」「min/max 闭区间」「草稿时段不回调」。
- **llms**：3 条。
- **回滚点**：按文件。

### ☐ 11. 精度输入 2 件
- **组件**：MoneyInput · QuantityInput。
- **入口**：design §4.1；`high-difficulty-components.md` §3。
- **依赖**：7。
- **产出**：2 组件 + `DecimalNormalize.kt`（internal）+ 契约测试。
- **测试**：蓝本 `MoneyInput.test`（6）/ `QuantityInput.test`（2）+ `BigDecimal.setScale(HALF_UP)` 边界用例。
- **llms**：2 条。
- **回滚点**：按文件。

### ☐ 12. 数据表格 4 件
- **组件**：Table 套件（6）· Pagination · DataTable · FilterBar。
- **入口**：design §4.2（Table 全自建）/ §4.3。
- **依赖**：9（Pagination 内嵌 Select）。
- **产出**：4 组件 + `Column<T>` / `SortSpec` 模型 + 契约测试。
- **测试**：蓝本 `Table.test`（同列翻转 / 新列默认降序 / `initialDirection`）/ `Pagination.test`（5 页窗口 / 切每页回第 1 页 / 首末页禁用）/ `DataTable.test`（骨架 / 空态 / 受控排序）/ `FilterBar.test`。
- **llms**：4 条。
- **回滚点**：按文件。

### ☐ 13. 版式交互 5 件
- **组件**：Disclosure · ThemeToggle · JsonView · SplitPane · DiffView。
- **入口**：design §4.4；`high-difficulty-components.md` §4 / §5 / §6。
- **依赖**：5, 6。
- **产出**：5 组件 + 契约测试。
- **测试**：蓝本各 `*.test`；SplitPane 含「ratio 钳制」「←/→/Home/End 键盘调整」；DiffView 含「maxLines=300 截断」。
- **llms**：5 条。
- **已知盲区**（design §5.4）：SplitPane 拖拽手感需 instrumented 抽查——在子任务 PRD 标注，不阻塞。
- **回滚点**：按文件。

### ☐ 14. 聊天 2 件
- **组件**：ChatComposer · `rememberStickToBottom`。
- **入口**：design §4.5；`high-difficulty-components.md` §6 / §9。
- **依赖**：7, 13（`Tooltip` 给停止按钮）。
- **产出**：2 组件 + 契约测试。
- **测试**：蓝本 `ChatComposer.test`（19 条）/ `useStickToBottom.test`（10 条）；Robolectric 可覆盖 `minLines/maxLines`、Enter 提交、busy 切换、`composition != null` 时不提交。
- **llms**：2 条。
- **已知盲区**：IME composition 跨输入法、`LazyListState` 距底推导——instrumented 抽查项。
- **回滚点**：按文件。

### ☐ 15. Markdown
- **入口**：design §4.7（D7）。
- **依赖**：6, 8。
- **产出**：`non-ui-markdown`：`Markdown` + `MarkwonTheme` + Markwon 依赖（core / ext-tables / ext-tasklist / ext-strikethrough / syntax-highlight / prism4j）。
- **测试**：蓝本 `Markdown.test`（8 条）可平移部分：GFM 表格 / 任务列表 / 删除线 / 代码块语言标注触发高亮 / `streaming=true` 渲染光标 / `content` 引用不变不重解析（Robolectric 用 `AndroidView` 可跑）。
- **llms**：1 条 + `markdown.css` 对应的 `MarkwonTheme` 条目。
- **回滚点**：独立模块。

### ☐ 16. 文档与收口
- **依赖**：1–15 全部。
- **产出**：
  - `llms.txt` 全量索引（引言含 D1–D9 纪律摘要 + 分区块 38 组件 / 图标 / 主题 / 工具 / 规约）+ `LlmsIndexTest` 双向锁全绿（design §5.3）。
  - `README.md`：安装（mavenLocal）/ `NonTheme` 接线 / DataStore 持久化示例 / SplashScreen 防白闪模板 / Markdown 可选依赖 / M3 BOM 版本要求。
  - `CHANGELOG.md`：`0.1.0` 条目（按子任务分组，标「消费方是否需改动」）。
  - `sample-app`：每组件一屏 demo（`NavHost` 列表 → 详情），对应蓝本 `template/src/demo`。
  - `00-bootstrap-guidelines`：用已落地代码回填 `spec/android|tokens|components|markdown/*.md` 正文（真实 file 锚点），archive 该任务。
- **验证**：§1 全部命令 + `./gradlew :sample-app:assembleDebug` + 全部 `*.test` 数量 ≥ 蓝本对应测试数量（45 个测试文件 → ≥ 45 个 Kotlin 测试类）。
- **父任务收口**：`reviewer` 做最终集成评审（对照 PRD Acceptance Criteria 逐条）→ `trellis-update-spec` → `task.py archive`。

---

## 4. 集成检查点（每子任务 archive 前由主会话执行）

1. `./gradlew build` 全绿（含 ktlint / detekt）。
2. 守卫测试全绿（§5.3 五条）。
3. 新组件已登记 `llms.txt` 且 `LlmsIndexTest` 绿。
4. `publishToMavenLocal` 成功，`~/.m2/repository/com/non/ui/` 下版本号更新。
5. 子任务 PRD 的 Acceptance Criteria 逐条打勾（reviewer 回执为准）。
6. 本文件 §3 对应条目打勾 + 一行「实际偏差」。

---

## 5. 回滚策略

- **单组件回滚**：删文件 + 删 llms 条目 + 删 sample-app 对应屏；无跨组件状态耦合。
- **模块回滚**：`non-ui-markdown` / `non-ui-icons` 可整体从 `settings.gradle.kts` 注释掉，`non-ui` 编译不受影响（icons 是 `non-ui` 的依赖——若回滚 icons 需同时去掉 `non-ui` 对它的 `implementation`，仅 EmptyState 默认图标受影响）。
- **工程级回滚**：全部为新建文件，`git revert` 到子任务 N 的 commit 即可。
- **版本回滚**：mavenLocal 无版本历史，宿主改 `version` 即可；JitPack 预留后按 tag 回滚。
