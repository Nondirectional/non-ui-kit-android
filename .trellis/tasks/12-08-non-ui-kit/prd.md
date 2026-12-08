# non-ui-kit-android：以 non-ui-kit-react 为蓝本的 Compose 原生组件库

## Goal

以 `../non-ui-kit-react`（`@non/ui` v0.8.0）为蓝本，从零搭建 Android 原生 Jetpack Compose 组件库，
让自家 Android 宿主 App 能以**同一套视觉语言、同一套组件语义**拿到 React 版已有的通用 UI 件：
语义设计令牌（明暗双主题）、薄封装组件套件、线性图标、工具函数，并配套测试与 LLM 友好索引。

父任务：拥有需求总集、子任务地图、跨子任务验收标准与最终集成评审。实际交付由子任务承载。

## Background（已确认事实）

### 蓝本现状（`../non-ui-kit-react`）
- 技术栈：React 19 + TypeScript strict + Tailwind CSS v4（CSS-first），**源码直出**（exports 指向 `./src/index.ts`，无 dist 构建），消费方为 Vite。
- 规模：`src/components/ui/` 下 **38 个导出组件 + 1 个内部共享件**（`select-search.tsx` 不进 barrel），45 个测试文件与源码同目录共置（`*.tsx` / `*.test.tsx`），另有 `src/hooks/`、`src/chat/`、`src/theme/`、`src/utils/`、`src/icons.tsx`、`src/cn.ts`。
- 分发：git tag 语义化版本（`vX.Y.Z`），不发 npm registry；`CHANGELOG.md` 记录每个版本。
- 文档策略：**源码 JSDoc 即 API 文档**，不做独立文档站；根目录 `llms.txt` 是给 AI 的组件索引，由 `src/test/llms.test.ts` 双向锁（索引死链 / 新导出未登记 → 测试红）。
- 配套 `template/`：copy 出去用的最小消费应用（非 workspace 子包）。

> 详细清单（含 file:line 锚点、每个组件的难度评估、跨组件约定证据）：`research/react-blueprint-inventory.md`

### 蓝本的核心纪律（迁移时必须保留的"灵魂"）
| 纪律 | 证据 |
|---|---|
| 颜色字面量只允许出现在 `tokens.css`，组件只消费语义 token | `src/tokens.css` 头注释 + `:root` / `.dark` 两套取值 |
| 组件零 `dark:` 分支，明暗靠 `.dark` 类切换 CSS 变量 | 同上；`src/test/theme.tsx` 的 `renderInTheme` 断言"暗色容器下类串与亮色逐字一致" |
| 变体走**完整类串查表**，一次只取一条（无 tailwind-merge） | `Button.tsx` `VARIANT_CLASSES: Record<ButtonVariant, Record<ButtonSize, string>>`；`Badge.tsx` `VARIANT_CLASSES` |
| 调用方只能通过 `className` 追加**布局类**，不改颜色/尺寸 | `Button.tsx` JSDoc；`llms.txt` `cn` 条目 |
| 受控优先，受控/非受控并存（`open`+`onOpenChange` / `defaultOpen`） | `Disclosure.tsx`：`controlled = open !== undefined` |
| 默认文案简体中文，`labels` 可覆盖（i18n 留口） | `Pagination` / `FilterBar` / `ChatComposer` / `ThemeToggle` |
| 无障碍语义由文案/aria 承载，不单靠颜色 | `Badge.dot` `aria-hidden`；`StatusDot` sr-only 文案 |
| 薄封装：交互基座交给三方（Radix），本库只管皮肤与 API 形态 | `package.json` dependencies 列表 |

### 令牌清单（`src/tokens.css`，共 22 个颜色 + 字体/圆角）
- 颜色 22 个：`bg` `sidebar` `surface` `surface-hover` `border` `border-strong` `fg` `fg-muted` `fg-subtle` `accent` `accent-fg` `accent-soft` `code-bg` `code-fg` `danger` `danger-fg` `danger-soft` `success` `success-soft` `warning` `warning-soft` `overlay`
- 圆角 3 档：`sm=6px` `md=8px` `lg=12px`
- 字体 2 族：sans（系统字体栈 + PingFang SC / Microsoft YaHei）、mono
- 配套全局 CSS：`select-in` / `tooltip-in` 淡入关键帧；小屏（<768px）bottom sheet 媒体查询
- 业务令牌（如 `--type-*`）**不进包**，由消费方自行追加

### 蓝本组件分类与迁移难度（来源 `llms.txt` + `research/` §2；难度：低=纯样式 / 中=受控状态或弹层 / 高=依赖 DOM 特性或需自建复杂交互）

| 类别 | 低 | 中 | 高 |
|---|---|---|---|
| 表单 | Button · IconButton · Input · Textarea · InlineCode · RadioGroup · Checkbox | Select · MultiSelect · AppDialog · Tooltip | DatePicker · DateTimePicker · MoneyInput |
| 看板 | Card 套件 · Tabs 套件 · Badge · Switch | Table 套件（受控排序） | — |
| 数据视图 | EmptyState · FormField · PageHeader · FilterBar · QuantityInput | DataTable · Pagination | — |
| 通用交互与版式 | NavItem · ThemeToggle · JsonView | Disclosure | SplitPane · DiffView |
| 聊天 UI | createChatStreamReducer（纯函数） | useStickToBottom | Markdown · ChatComposer |
| 反馈与浮层 | Dot · StatusDot · Banner | ConfirmProvider · ToastProvider | — |
| 图标与工具 | 37 个图标 · date 工具 · diffLines · cn | — | — |

合计约 **低 23 / 中 14 / 高 9**。高难度集中在：Markdown 渲染栈（react-markdown 全家桶无 Compose 对应物）、SplitPane 拖拽、ChatComposer 自适应与 IME、DatePicker 自建月历、MoneyInput 两态编辑、DiffView。

### 目标仓库现状（`/home/non/Projects/non-ui-kit-android`）
- 仅有 Trellis 脚手架（`.trellis/`、`.agents/`、`.pi/`、`AGENTS.md`），**无 Git、无任何代码**。
- 本机环境（2026-12-08 核查）：Java Temurin 21 ✅；**无 Android SDK**（`ANDROID_HOME` 未设、无 `sdkmanager`、无 `platforms;android-36`）；无 gradle / kotlinc（由 Gradle wrapper 解决）。脚手架子任务前置：安装 cmdline-tools + `platforms;android-36` + `build-tools`。
- `.trellis/spec/` 现为 `backend` / `frontend` 两层（init 时选的 fullstack 模板），与 Android 组件库不匹配，需在子任务中重组。
- 已有任务 `00-bootstrap-guidelines`（in_progress，未动）：其 PRD 指向 `backend/`/`frontend/`，按 D9 改为指向新结构后继续用于填规范正文。

### 已定决策
- D1 技术路线：**Jetpack Compose**（用户 2026-12-08 确认）。View 体系与双栈不做。
- D2 minSdk = **26**（用户 2026-12-08 确认）。依据：Android 16 = API 36 → `compileSdk`/`targetSdk` = 36；Compose 官方 minSdk ≥ 21；选 26 使 `java.time` 原生可用、无需 core library desugaring，且不受 AndroidX 新版本提升 minSdk 的影响。消费方为自有 App，不覆盖 Android 7.x 设备。
- D3 首版范围：**全量 38 组件**，拆成细粒度子任务逐个推进（用户 2026-12-08 确认）。不按蓝本版本节奏分批发布；每个高难度件单独成子任务（DatePicker 需定基座、MoneyInput 需定 BigDecimal 策略、Markdown 需先选库），避免阻塞其他组件。
- D4 分发形态：**`maven-publish` → `mavenLocal` 为主，JitPack 预留**（用户 2026-12-08 确认）。工程配好 `group`/`version`（语义化 `X.Y.Z`，对应蓝本 git tag 版本），日常开发 `publishToMavenLocal` + 宿主 `mavenLocal()` 消费；JitPack 只需同一套 `maven-publish` 配置，不在首版搭建。不走本地 `include` 路径耦合（多模块下宿主 `settings.gradle` 会膨胀）。
- D5 模块划分：**按层切 4 模块**（用户 2026-12-08 确认）：
  - `non-ui-tokens`：**纯 JVM Kotlin 模块，无 Android / Compose 依赖**。`NonColors`（22 字段）+ `NonRadius`（3 档）+ `NonTypography` + `NonTheme` 明暗两套。令牌一致性测试与「组件源码无颜色字面量」守卫在此模块跑，不需要 Robolectric。
  - `non-ui-icons`：37 个 `ImageVector`，依赖 tokens（取默认 tint）。
  - `non-ui`：组件套件 + 工具函数 + 聊天 reducer，依赖上两个；所有组件子任务只碰此模块。
  - `non-ui-markdown`：可选模块，Markwon 三方依赖隔离于此（D7）；脚手架阶段只建空壳 `build.gradle.kts`，内容由独立子任务填充。
  - 不按蓝本分类切（DataTable 依赖 Table + Pagination + EmptyState + Select，按类别切会导致模块图打结）。
- D6 测试基础设施：**纯 JVM 单测 + Robolectric 两层，截图 / instrumented 不进首版**（用户 2026-12-08 确认）：
  - 纯 JVM（`kotlin("jvm")`，毫秒级）：纯函数（date / diffLines / chat reducer）、`NonColors` 令牌一致性、llms.txt 双向锁、「组件源码无颜色字面量」守卫。
  - Robolectric + Compose UI Test（`createComposeRule()`，每类 2-5 秒）：组件行为契约，断言**语义树**而非像素（`onNodeWithText` / `performClick` / `contentDescription` / `semantics`）；暗色主题下语义树与亮色一致，对应蓝本「暗色下类串逐字一致」。
  - Paparazzi / Shot 截图与 instrumented 留给后续独立子任务；蓝本自身亦无截图测试。
- D7 Markdown 渲染：**Markwon（`io.noties.markwon:core` 系）+ `AndroidView { TextView }` 互操作**（用户 2026-12-08 确认）：
  - 基座：Markwon core + GFM 扩展（表格 / 任务列表 / 删除线）+ `syntax-highlight`（Prism4j）代码高亮，对应蓝本 react-markdown + remark-gfm + rehype-highlight。
  - 皮肤：`MarkwonTheme` 从 `NonColors` 取值生成 span 样式（前景 / 代码块底 / 链接 / 引用边），对应蓝本 `markdown.css` 只引用语义 token；暗色零分支。
  - 流式：蓝本靠 React memo 只重解析正在流的消息；Compose 侧用 `key(content)` + `remember(content)` 守卫，Markwon 渲染 1KB 约 1-2ms，50ms flush 可接受。
  - 不选 compose-markdown（多一层封装且不读 Compose 主题）；不自建纯 Compose 渲染器（违反「薄封装」纪律，工作量 2-3 倍）。
  - 落在 `non-ui-markdown` 独立模块，三方依赖不污染 `non-ui`。
- D8 蓝本纪律的 Compose 侧 API 形态（用户 2026-12-08 确认）：
  - **D8a 纯受控**：有状态组件只收 `state` + `onStateChange`，不提供 `defaultXxx`；需要记忆状态的调用方自己 `rememberSaveable`。蓝本的 `defaultOpen` / `defaultRatio` 是 React 没有内置"调用方一行记状态"原语的补偿，Compose 不需要。
  - **D8b 变体走 data class 样式对象 + 静态查表**：`XxxStyle` data class + `XxxStyles.resolve(variant, size, colors)` 纯函数，一次只取一条；`@Composable` 只消费 `style`，调用方经 `modifier` 只能追加布局（对应蓝本 `className` 只许布局类），拿不到颜色/尺寸覆盖权。`resolve()` 是纯函数，可在纯 JVM 测试断言全组合颜色均来自 `NonColors`（R6）。
  - **D8c 主题三态与持久化分离**：`NonThemeMode`（Light / Dark / System）+ `NonTheme(mode, content)`；`System` 经 `isSystemInDarkTheme()` 解析；**持久化不进库**（Compose 无全局 localStorage，存储介质是宿主决策），宿主用 DataStore / SharedPreferences 自存。`applyStoredTheme` 防白闪在 Compose 单 Activity 下对应 SplashScreen XML 主题预设，库只提供 `NonThemeMode.resolve()` 纯函数 + README 接线模板，不提供 Activity。`ThemeToggle` 照迁。
- D9 `.trellis/spec/` 重组：**按模块切 + `android/` 放跨模块通用规范**（用户 2026-12-08 确认）：
  - 新结构：`spec/android/`（kotlin-style · compose-conventions ← D8 · testing ← D6 · quality-guidelines）、`spec/tokens/`、`spec/components/`、`spec/markdown/`（← D7）、保留 `spec/guides/`。
  - 删除 `spec/backend/` / `spec/frontend/`（全为 fullstack Web 模板，无可复用内容）。
  - 子任务 jsonl 按模块目录注入；`00-bootstrap-guidelines` 改 PRD 指向新结构后继续用于填规范。
  - 由「脚手架」子任务顺带建 spec 骨架（空 index.md + 章节标题），规范正文由 `00-bootstrap-guidelines` 在首批组件落地后回填。

## Requirements

- R1 工程脚手架：可构建的 Gradle 多模块工程（D5 的 4 模块 + 示例 App），含版本目录、ktlint/detekt、单测基础设施、`maven-publish`。基线：`compileSdk`/`targetSdk` = 36、`minSdk` = 26（D2）；`java.time` 直接使用，不开 core library desugaring。
- R2 设计令牌：把蓝本 22 个语义颜色 + 圆角 + 字体迁为 Compose 主题系统，明暗双主题，组件零暗色分支（对应蓝本「颜色字面量只在 tokens」）；主题入口 `NonTheme(mode)` 三态（D8c）。
- R3 组件套件：**全量 38 组件**逐个迁移（D3），按蓝本分类分组、每个组件一个可独立验收的单元；API 形态统一按 D8（纯受控 / 样式对象查表 / modifier 只追加布局）。
- R4 图标：蓝本 37 个线性图标迁为 `ImageVector` / 路径渲染（stroke 1.4 / 16px 默认 / tint 随前景色）。
- R5 工具函数：日期、diffLines 等纯函数平移为 Kotlin（`cn` 在 Compose 侧无对应物，不迁）。
- R6 测试：按 D6 两层配置；测试与源码同目录共置（蓝本约定）；组件行为契约测试 + 令牌一致性测试（对应蓝本「暗色下类串逐字一致」）。
- R7 文档：JSDoc→KDoc 即文档；`llms.txt` 索引 + 双向锁测试；README；CHANGELOG。
- R8 示例 App：对应蓝本 `template/`，覆盖全部组件的 demo + 接线示例。
- R9 分发形态：`maven-publish` 插件 + 语义化 `version`；`publishToMavenLocal` 可用；宿主经 `mavenLocal()` 消费（D4）。

## Acceptance Criteria

> 父任务级；逐组件的细粒度契约在各子任务 PRD（引用蓝本 `*.test.tsx` 清单）。集成评审按本节逐条打勾。

- [ ] **AC1 工程**（R1 / D2 / D4 / D5）：`./gradlew build` 全绿；5 模块（tokens / icons / non-ui / markdown / sample-app）可独立构建；`compileSdk`=36、`minSdk`=26、无 core library desugaring；`publishToMavenLocal` 在 `~/.m2/repository/com/non/ui/` 产出 4 个 artifact + sources jar；ktlint / detekt 零告警。
- [ ] **AC2 令牌**（R2 / D8c）：`NonColors` 恰好 22 字段且与 `tokens.css` 清单逐名一致；`NonLightColors()` / `NonDarkColors()` 取值与 `tokens.css:26-51` / `:53-75` 逐条一致（含 `codeBg` / `codeFg` / `dangerFg` 明暗同值）；`NonTheme(Light|Dark|System)` 下 `LocalNonColors.current` 正确切换；`System` 态跟随 `isSystemInDarkTheme()`。
- [ ] **AC3 组件覆盖**（R3 / D3）：`non-ui` 公开 `@Composable` 清单 ⊇ 蓝本 `src/index.ts` 的 38 个导出组件（按 `react-blueprint-inventory.md` §2 表逐行核对，含套件子件 Card ×6 / Tabs ×4 / Table ×6 / RadioGroupItem / SelectItem / CalendarPanel）；每个组件有对应 `*Test.kt`。
- [ ] **AC4 API 形态**（D8）：所有有状态组件**无** `defaultXxx` / `initialXxx` 参数（grep 守卫）；所有带变体的组件有 `XxxStyle` data class + `XxxStyles.resolve(...)` 纯函数，且 `resolve` 全组合返回的颜色 ∈ `NonColors` 字段集合（测试守卫）；所有 `@Composable` 公开函数有 `modifier: Modifier = Modifier` 参数。
- [ ] **AC5 纪律守卫**（R2 / R6 / D8b）：五条守卫测试全绿——① `non-ui` / `non-ui-icons` / `non-ui-markdown` 源码无 `Color(0x` / `Color.Red` 类字面量（`Color(value)` 桥接除外）；② 组件源码无 `isSystemInDarkTheme` / `NonThemeMode.Dark` 分支；③ 组件源码无 `MaterialTheme.colorScheme`；④ 暗色主题下每个组件的语义树 == 亮色下（`renderInTheme` 双跑）；⑤ llms.txt 双向锁（死链 / 新导出未登记 → 红）。
- [ ] **AC6 测试**（R6 / D6）：Kotlin 测试类数量 ≥ 45（蓝本测试文件数）；蓝本纯函数测试逐条平移（date 32 / diff 6 / streamReducer 20 / Money 8）；`date.test` / `diff.test` / `streamReducer.test` 的每条 `it(` 在 Kotlin 侧有对应用例（子任务 PRD 列清单）；全部单测 `./gradlew test` 在本机 < 5 分钟跑完。
- [ ] **AC7 图标**（R4）：`NonIcons.size == 37`；名称集合 == 蓝本 `llms.txt:79` 名单；每个 `viewportWidth == 16f`、stroke `1.4f`；渲染 tint == `LocalContentColor.current`。
- [ ] **AC8 工具函数**（R5）：`DateUtils` 12 个公开函数签名与 `date.ts:16-150` 一一对应（KDoc 标注蓝本函数名）；`diffLines` 签名 `(String, String) -> DiffResult(lines, added, removed)`；`ChatStreamReducer.reduce / flushDue / finalize` 三函数；`cn` 不迁。
- [ ] **AC9 Markdown**（R3 / D7）：`non-ui-markdown` 独立构建；`Markdown(content, streaming)` 渲染 GFM 表格 / 任务列表 / 删除线 / 代码高亮；`streaming=true` 显示光标；`content` 引用不变不重渲染（`remember(content)` 守卫测试）；Markwon 依赖**不出现在** `non-ui` 的 POM 里。
- [ ] **AC10 文档**（R7）：`llms.txt` 覆盖全部公开导出 + tokens / README / CHANGELOG；README 含 mavenLocal 接线 / `NonTheme` 接线 / DataStore 持久化示例 / SplashScreen 防白闪模板 / M3 BOM 版本要求；CHANGELOG `0.1.0` 条目标明「消费方是否需改动」；每个公开 `@Composable` 有中文 KDoc。
- [ ] **AC11 示例 App**（R8）：`sample-app` 可 `assembleDebug` 并在模拟器启动；`NavHost` 列表 → 每组件一屏；含明暗切换（`ThemeToggle` + DataStore 持久化）演示。
- [ ] **AC12 spec**（D9）：`.trellis/spec/{android,tokens,components,markdown}/` 各 `index.md` 含 Pre-Dev Checklist + Quality Check；正文引用真实 `file:line`；`backend/` / `frontend/` 已删除；`00-bootstrap-guidelines` 已 archive。


## Out of Scope

- 业务令牌（`--type-*` 等）——由消费方在宿主自行追加
- View 体系 / XML 自定义 View 版本（D1）
- iOS / KMP 多平台目标（tokens 模块用纯 Kotlin 是为了可测性，不是为了多平台）
- 主题持久化（DataStore / SharedPreferences）与 SplashScreen 接线——库只给 README 模板（D8c）
- JitPack / 私有 Maven 发布链路搭建——只保证 `maven-publish` 配置就位（D4）
- Paparazzi / Shot 截图测试、instrumented 测试——留给后续独立子任务（D6）
- instrumented 才能验证的契约（IME composition 跨输入法、真实拖拽手感、滚动惯性下距底判断）——记为各子任务「已知盲区」（design §5.4）
- 蓝本 `TooltipProvider` / `ConfirmProvider` / `ToastProvider` 的「Provider 缺失抛错」契约——Compose 无 Context 要求，自然消失
- `cn` 工具——Compose `Modifier` 链天然有序（design §7）
