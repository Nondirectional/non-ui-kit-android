# 蓝本调研：non-ui-kit-react（@non/ui v0.8.0）组件清单 + 设计令牌 + 约定

> 调研对象：`/home/non/Projects/non-ui-kit-react`（只读分析，未做任何修改）
> 用途：为 non-ui-kit-android（Compose 原生组件库）PRD 提供迁移范围与对应关系的事实依据。
> 所有结论均带 `file:line` 锚点（路径相对蓝本仓库根）。

---

## 0. 结论摘要

1. **令牌体系极小**：仅 22 个颜色语义 token（明暗两套取值）+ 2 个字体 + 3 个圆角，共 27 个注册 token；无字号/间距/阴影 token，组件直接用 Tailwind 工具类字面量（`src/tokens.css:26-112`）。
2. **组件 38 个 + 内部共享件 1 个**（`src/components/ui/*.tsx`，其中 `select-search.tsx` 不进 barrel），另有 37 个图标、4 个纯函数工具模块、1 个聊天状态机、1 个 hook（`src/index.ts:1-190`）。
3. **三大纪律全部验证属实**：组件内零 `dark:` 分支（仅 ThemeToggle.tsx:25 的对象键名误中）、零颜色字面量（grep 全 src 仅命中 date.ts:147 注释里的 issue 编号）、变体走完整类串查表无 tailwind-merge（cn.ts:10-13 注释明文约定）。
4. **测试 45 个文件全部与源码同目录共置**（Vitest + jsdom + Testing Library + jest-dom），`llms.test.ts` 用双向锁把「llms.txt 索引 ↔ index.ts 导出面」焊死（`src/test/llms.test.ts:44-64`）。
5. **迁移难度分布**：低约 14 个（纯布局/查表样式），中约 14 个（受控状态/弹层/动画），高约 9 个（依赖 DOM/浏览器特性）——详见 §2 难度列。
6. **分发方式是「源码直出 + git tag」**，不发 npm registry（package.json exports 直指 `./src/index.ts`；README「升级」节）。

---

## 1. `src/tokens.css` 完整解剖

文件头注释（`src/tokens.css:1-17`）声明：本文件是「通用令牌」唯一来源，业务令牌（如 `--type-*`）不进包；**颜色字面量只允许出现在本文件**。

### 1.1 分层结构

```
原始 CSS 变量（:root / .dark 两套取值）      tokens.css:26-51 / 53-75
        ↓
@theme inline（var 引用注册为 Tailwind v4 工具类） tokens.css:82-112
        ↓
组件工具类（bg-surface / text-fg-muted / rounded-md …）
        ↓
.dark 类切换（@custom-variant dark）        tokens.css:19
```

- `@custom-variant dark (&:where(.dark, .dark *))`（tokens.css:19）：把 Tailwind v4 默认的媒体查询式暗色改为 `.dark` 类式，主题切换 = 切 `<html>` 上的类。
- `@theme inline`（tokens.css:82，注释 77-81）：`inline` 是必须的——生成的工具类直接引用 `var(--*)`，`.dark` 里的变量覆盖才能透传到 `bg-bg` / `text-fg` 等类。

### 1.2 颜色语义 token 全表（22 个，明暗两套）

| token | Tailwind 类名（@theme inline） | light 取值 | dark 取值 | 语义 |
|---|---|---|---|---|
| `--bg` | `--color-bg` → `bg-bg` | `#f9fafb` | `#0a0b0d` | 页面底 |
| `--sidebar` | `--color-sidebar` | `#f3f4f6` | `#0d0e11` | 侧栏/控件内凹底 |
| `--surface` | `--color-surface` | `#ffffff` | `#101114` | 卡片/面板底 |
| `--surface-hover` | `--color-surface-hover` | `rgba(0,0,0,0.04)` | `rgba(255,255,255,0.045)` | 悬停层/soft 中性底 |
| `--border` | `--color-border` | `#e5e7eb` | `rgba(255,255,255,0.07)` | 常规描边 |
| `--border-strong` | `--color-border-strong` | `#d1d5dc` | `rgba(255,255,255,0.12)` | 输入框描边 |
| `--fg` | `--color-fg` | `#101828` | `#e8eaec` | 主文字 |
| `--fg-muted` | `--color-fg-muted` | `#4a5565` | `#9da1a8` | 次要文字 |
| `--fg-subtle` | `--color-fg-subtle` | `#99a1af` | `#62666e` | 占位/弱提示 |
| `--accent` | `--color-accent` | `#863bff` | `#a06fff` | 品牌紫/选中 |
| `--accent-fg` | `--color-accent-fg` | `#ffffff` | `#1a1030` | accent 上的文字 |
| `--accent-soft` | `--color-accent-soft` | `rgba(134,59,255,0.1)` | `rgba(160,111,255,0.16)` | accent 淡底/焦点环 |
| `--code-bg` | `--color-code-bg` | `#0d1117` | `#0d1117`（同值） | 代码块固定暗底 |
| `--code-fg` | `--color-code-fg` | `#c9d1d9` | `#c9d1d9`（同值） | 代码前景 |
| `--danger` | `--color-danger` | `#e7000b` | `#e5655e` | 危险 |
| `--danger-fg` | `--color-danger-fg` | `#ffffff` | `#ffffff` | danger 上的文字 |
| `--danger-soft` | `--color-danger-soft` | `rgba(231,0,11,0.1)` | `rgba(229,101,94,0.14)` | danger 淡底 |
| `--success` | `--color-success` | `#009966` | `#4cc38a` | 成功 |
| `--success-soft` | `--color-success-soft` | `rgba(0,153,102,0.1)` | `rgba(76,195,138,0.14)` | success 淡底 |
| `--warning` | `--color-warning` | `#e17100` | `#e0a83e` | 警告 |
| `--warning-soft` | `--color-warning-soft` | `rgba(225,113,0,0.1)` | `rgba(224,168,62,0.14)` | warning 淡底 |
| `--overlay` | `--color-overlay` | `rgba(0,0,0,0.3)` | `rgba(0,0,0,0.6)` | 对话框遮罩 |

来源：light 块 tokens.css:26-51，dark 块 tokens.css:53-75，@theme 注册 tokens.css:82-104。无「原始值→语义层→别名」三层；就是「原始 CSS 变量 + @theme inline 一层引用」。

### 1.3 非颜色 token

| 类别 | token | 取值 | 锚点 |
|---|---|---|---|
| 字体 | `--font-sans` | `-apple-system, 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif` | tokens.css:106 |
| 字体 | `--font-mono` | `ui-monospace, SFMono-Regular, Menlo, Consolas, monospace` | tokens.css:107 |
| 圆角 | `--radius-sm` / `-md` / `-lg` | `6px` / `8px` / `12px`（覆盖 Tailwind v4 默认，全站只用这一档） | tokens.css:109-112 |
| 字号/间距/阴影 | （无 token） | 组件直接用 Tailwind 字面量类（`text-sm` / `p-4` / `shadow-xl`） | — |

### 1.4 token 总数

颜色 22 + 字体 2 + 圆角 3 = **27 个**（均在 @theme inline 注册为工具类）。

### 1.5 配套全局 CSS（非 token 但随包分发）

| 块 | 锚点 | 用途 |
|---|---|---|
| `@keyframes select-in` | tokens.css:115-123 | Select/MultiSelect 弹层进入动画，仅 opacity（popper 定位依赖 Content 自身 transform，动画不能覆盖它）；退出即卸载无 exit 动画 |
| `@keyframes tooltip-in` | tokens.css:125-132 | Tooltip 气泡淡入，同上仅 opacity |
| `@media (max-width: 767px)` + `[data-radix-popper-content-wrapper]:has(> [data-mobile-sheet])` | tokens.css:134-145 | 小屏把 Radix popper 包装层钉为 fixed（包装层自带 transform 会劫持子级 fixed 的包含块） |
| `@media (max-width: 767px)` + `[data-mobile-sheet]` | tokens.css:146-155 | 小屏 bottom sheet：`data-mobile-sheet` 属性标记的弹层强制贴底全宽、`max-height: min(70dvh,560px)`、顶部圆角；桌面零影响。组件在移动端给弹层 Content 加该属性即获得此形态 |
| 不含的部分 | tokens.css:11-13 注释 | `@layer base` 的 body 字号/color-scheme/背景前景**刻意不进包**，属应用层决策（template/src/index.css 有示例） |

---

## 2. 组件清单表（38 个导出组件/模块 + 内部件）

难度口径：**低**=纯布局/样式封装无状态逻辑；**中**=有受控状态、弹层或动画；**高**=依赖 DOM/浏览器特性或需自建复杂交互。

### 2.1 基础组件（0.1.0 起）

| 名称 | 源文件 | 三方依赖 | 变体/尺寸 | 主要 props | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|---|
| Button | src/components/ui/Button.tsx | 无 | variant: primary/secondary/ghost/danger-text/danger-solid × size: sm/md（Button.tsx:5-6） | 受控无关；`loading`(Button.tsx:14) | ✓ | 低 | 5×2 完整类串查表 + spinner，无状态 |
| IconButton | src/components/ui/IconButton.tsx | 无 | variant: ghost/active/danger × size: sm/md（:6-7） | `aria-label` 必填、可选 `tooltip` 自动包 Tooltip | ✓ | 低 | 查表样式 + 可选 Tooltip 包裹 |
| Input | src/components/ui/Input.tsx:10 | 无 | 无 | 原生 input 属性透传 + forwardRef | ✓ | 低 | 单类串薄封装 |
| Textarea | src/components/ui/Textarea.tsx | 无 | 无 | 同上 | ✓ | 低 | 同上 |
| InlineCode | src/components/ui/InlineCode.tsx:12 | 无 | 无 | HTMLAttributes 透传 | ✓ | 低 | 单 chip 样式 |
| Select / SelectItem | src/components/ui/Select.tsx:58 | Radix Select + Popover（searchable 时） | width: full/auto（:44-47） | 受控 `value`('' =未选)、`searchable`(:56) | ✓ | 中 | 弹层 + 可搜索分支双路径 |
| MultiSelect | src/components/ui/MultiSelect.tsx:68 | Radix DropdownMenu + Popover | 固定 w-full | 受控 `value: string[]`、`maxPreview`、`searchable`(:46) | ✓ | 中 | 多选弹层、勾选不关闭菜单 |
| RadioGroup / RadioGroupItem | src/components/ui/RadioGroup.tsx:11,28 | Radix RadioGroup | 16px 圆圈 | 受控 value + onValueChange（Radix 原生签名） | ✓ | 低 | Radix 薄封装（Compose 有原生 RadioButton 对应） |
| Checkbox | src/components/ui/Checkbox.tsx:15 | Radix Checkbox | 16px 方块 | 受控 checked + onCheckedChange（含 `'indeterminate'`） | ✓ | 低 | 同上 |
| AppDialog | src/components/ui/Dialog.tsx:37 | Radix Dialog | width: sm/md/lg/xl 档查表（:25-33） | 受控 `open`/`onOpenChange`、title、footer 槽 | ✓ | 中 | 遮罩 + 弹层 + 小屏 bottom sheet 形态 |
| DatePicker / CalendarPanel | src/components/ui/DatePicker.tsx:69,174 | Radix Popover | — | 受控 `value:'yyyy-MM-dd'`、clearable/min/max | ✓ | 高 | 自建月历矩阵（utils/date 支撑）+ Popover 弹层；Compose 需自绘或用.material3 DatePicker |
| DateTimePicker | src/components/ui/DateTimePicker.tsx:88 | Radix Popover | — | 受控 `value:'yyyy-MM-ddTHH:mm'`、缺省 09:00 | ✓ | 高 | 月历 + 时分输入行 + clamp 逻辑 |
| Tooltip / TooltipProvider | src/components/ui/Tooltip.tsx:8,26 | Radix Tooltip | side: top 等 | label + children；Provider 缺失直接抛错 | ✓ | 中 | 气泡定位/翻转（Compose 有 Popup 对应） |
| Dot | src/components/ui/Dot.tsx:7 | 无 | 8px 危险红点 | `label`(sr-only) | ✓ | 低 | 纯样式 |
| Banner | src/components/ui/Banner.tsx:25 | 无 | tone: info/warning/danger（:5） | 纯展示 | ✓ | 低 | tone 查表 + role 切换 |

### 2.2 看板组件（0.2.0 起）

| 名称 | 源文件 | 三方依赖 | 变体 | 主要 props | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|---|
| Card（+Header/Title/Description/Content/Footer 6 件） | src/components/ui/Card.tsx:25-85 | 无 | default/highlight（:14-18） | 纯展示 | ✓ | 低 | 容器套件，查表两态 |
| Tabs（+List/Trigger/Content 4 件） | src/components/ui/Tabs.tsx:13- | Radix Tabs | 分段控件形态 | 受控 value（或 Radix defaultValue 非受控） | ✓ | 低 | Compose 有 TabRow 直接对应 |
| Table（+Header/Body/Row/Head/Cell 6 件） | src/components/ui/Table.tsx | 无 | — | 受控排序 `sort`+`onSortChange`（Table.tsx:9-13,24-27），数据重排归消费方 | ✓ | 中 | 排序状态机 + aria-sort/chevron；Layout 对应 Compose Column 组合 |
| Badge | src/components/ui/Badge.tsx:32 | 无 | neutral/accent/success/warning/danger（:5,19-25） | `dot` 前置圆点 | ✓ | 低 | 单条查表 |
| Switch | src/components/ui/Switch.tsx:12 | Radix Switch | 36×20 轨道 | 受控 checked/onCheckedChange | ✓ | 低 | Compose 有 Switch 对应 |

### 2.3 数据视图（0.3.0 起）

| 名称 | 源文件 | 三方依赖 | 主要 props | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|
| DataTable | src/components/ui/DataTable.tsx:63 | 无（组装件） | 泛型 `Column<T>[]`(columns:14-24)、rowKey、loading 骨架、pagination(:27-33)、sort | ✓ | 中 | 骨架屏 + 空态 + 排序/分页组装，本身无数据逻辑 |
| Pagination | src/components/ui/Pagination.tsx:56 | Select（内部） | 受控 page/pageSize/total + onChange(:5-11)、labels(:22-28) | ✓ | 中 | 5 页窗口计算 + 状态联动 |
| EmptyState | src/components/ui/EmptyState.tsx:21 | 无 | title/description/action/icon | ✓ | 低 | 纵排版式 |
| FormField | src/components/ui/FormField.tsx:28 | 无 | label/htmlFor/required/error/hint(:4-17) | ✓ | 低 | 三行版式，error 优先 hint（role=alert） |
| PageHeader | src/components/ui/PageHeader.tsx:20 | 无 | title/description/actions | ✓ | 低 | 两端对齐版式 |
| FilterBar | src/components/ui/FilterBar.tsx:33 | 无 | children + onSearch/onReset/loading(:5-12)、labels(:20-25) | ✓ | 低 | `<form>` 提交语义；Compose 换成键盘 action |
| MoneyInput | src/components/ui/MoneyInput.tsx:38 | decimal.js | 受控 value: string、precision(:9)、allowNegative(:17) | ✓ | 高 | 聚焦草稿/失焦 Decimal 归一化两态（Compose 用 TextField 可做，decimal 精度逻辑可平移） |
| QuantityInput | src/components/ui/QuantityInput.tsx:21 | decimal.js | MoneyInput 预设（4 位小数、禁负数） | ✓ | 低 | 只是预设参数 |

### 2.4 通用交互与版式（0.4.0 起）

| 名称 | 源文件 | 三方依赖 | 变体 | 主要 props | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|---|
| NavItem | src/components/ui/NavItem.tsx:17 | 无 | active 态 | icon 槽 + aria-current | ✓ | 低 | 单行样式 |
| Disclosure | src/components/ui/Disclosure.tsx:41 | 无 | plain/card（:26-35） | 受控 open/onOpenChange 或非受控 defaultOpen(:10-16) | ✓ | 中 | 受控/非受控并存（见 §3.3） |
| ThemeToggle | src/components/ui/ThemeToggle.tsx:41 | 无 | 三态循环 | storageKey、labels(:13-19)、size | ✓ | 低 | useTheme + IconButton 组合 |
| SplitPane | src/components/ui/SplitPane.tsx:41 | 无 | — | 受控 ratio 或非受控 defaultRatio、min/max 钳制(:10-24) | ✓ | 高 | pointer capture 拖拽 + 键盘调整（Compose 需自实现 pointerInput 拖拽） |
| JsonView | src/components/ui/JsonView.tsx:21 | 无 | — | value/label/tag/maxHeight(:3-13) | ✓ | 低 | JSON.stringify + 降级 |
| DiffView | src/components/ui/DiffView.tsx:32 | 无 | 行型 ctx/del/add（:6-11） | rows、maxLines 默认 300(:4) | ✓ | 高 | 配套自写 LCS（utils/diff.ts:15）；Compose 无现成 diff，算法可平移 |
| Markdown | src/components/ui/Markdown.tsx:24 | react-markdown + remark-gfm + rehype-highlight | — | content/streaming(:7-14) | ✓ | 高 | 依赖整个 Markdown AST 渲染栈，Android 侧需换库（如 Markwon/自建） |

### 2.5 聊天 UI（0.6.0 起）

| 名称 | 源文件 | 三方依赖 | 主要 props | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|
| ChatComposer | src/components/ui/ChatComposer.tsx:123 | 无 | 受控 value/onValueChange/onSubmit、busy/onStop、minRows/maxRows(:13-38)、labels(:6-11) | ✓ | 高 | `field-sizing: content` 自适应（Chromium 123+，:31-32 注释）、IME 合成判断——Compose 用 TextField + onKeyEvent 另一套做法 |
| createChatStreamReducer | src/chat/streamReducer.ts:147 | 无（纯 reducer） | reduce/flushDue/finalize；按 conversationId 分桶、delta 进 pending、50ms flush 由消费方调度 | ✓（streamReducer.test.ts） | 低 | 零 React 纯函数，可直接平移成 Kotlin |
| useStickToBottom / isNearBottom | src/hooks/useStickToBottom.ts:27,52 | 无 | threshold 默认 24px(:57)、stick() | ✓ | 中 | 滚动跟随逻辑；Compose 用 LazyListState 换思路重写 |

### 2.6 反馈与全局 Provider（挂应用根部）

| 名称 | 源文件 | 三方依赖 | 主要 props/API | 测试 | 难度 | 理由 |
|---|---|---|---|---|---|---|
| ConfirmProvider / useConfirm | src/components/ui/ConfirmProvider.tsx:29,78 | AppDialog（Radix Dialog） | `await confirm({title,description,confirmText,cancelText,danger}) → boolean`(:6-16) | ✓ | 中 | Promise 化命令式确认框；Compose 对应 Kotlin 协程 suspend |
| ToastProvider / useToast | src/components/ui/ToastProvider.tsx:50 | 无（Context 自建零依赖，:45 注释） | error/success/info/warning 四级(:13-19)，3.5s 自动消失(:27)，z-[60] | ✓ | 中 | 计时器 + 堆叠；Compose 对应 Snackbar/自建 overlay |

### 2.7 图标与工具

| 模块 | 源文件 | 内容 | 测试 | 难度 |
|---|---|---|---|---|
| Icon*（37 个） | src/icons.tsx:12（`icon()` 工厂） | stroke 1.4 / currentColor / 16px 默认 / aria-hidden / 默认 `inline-block align-[-0.125em]` 防被挤换行（:27-32 注释）；名单见 llms.txt:79 | — | 低 | Android 对应自定义 painter/ImageVector；37 个数自 `grep -c "^export const Icon"` |
| cn | src/cn.ts:10-13 | 零依赖 join，无 tailwind-merge | ✓ cn.test.ts | — | Compose 无需此类（对应 Modifier 链） |
| date 工具（12 函数） | src/utils/date.ts:1-9 | 本地时区纯函数，形状 'yyyy-MM-dd' / 'yyyy-MM-ddTHH:mm' | ✓ | 低 | 直接平移 Kotlin（或换 java.time） |
| diffLines | src/utils/diff.ts:15 | 零依赖 LCS（公共前后缀裁剪 + Int32Array DP，del 在 add 前） | ✓ | 低 | 纯算法可平移 |

### 2.8 不进 barrel 的内部共享件

`src/components/ui/select-search.tsx`（index.ts:5 注释明示不进 barrel）：SearchRow / NoMatchRow / filterByQuery / useListNavigation / POPOVER_SURFACE_CLASS 等类串常量，是 Select 与 MultiSelect 的 `searchable` 弹层共享实现。

---

## 3. 跨组件约定（带证据）

### 3.1 「颜色只走语义 token、组件零 dark: 分支」

- **验证**：`grep -rn "dark:" src/components src/hooks src/chat src/icons.tsx src/cn.ts`（排除测试）仅命中 `ThemeToggle.tsx:25` 的 JS 对象键名 `{ dark: IconMoon }` 和 `:30` 的中文文案——**零 Tailwind `dark:` 变体类**，属实。
- **颜色字面量**：`grep -rn "#[0-9a-fA-F]{3,8}" src/components src/hooks src/chat src/utils src/icons.tsx`（排除测试）仅命中 `src/utils/date.ts:147` 注释里的历史 issue 编号 `#027`——**零颜色字面量**，属实。
- **测试锁**：`src/test/theme.tsx:11-14` 提供暗色容器渲染 helper，断言哲学是「暗色容器下行为与类串与亮色逐字一致」——任何 `dark:` 分支或 JS 侧主题判断都会让断言失败（theme.tsx:11-14 注释）。

### 3.2 「变体完整类串查表、无 tailwind-merge」

`cn.ts:10-13` 注释明文约定：无 tailwind-merge，同名工具类胜者由样式表顺序决定、不可预测，所以「组件内部变体类必须一次只拼一条完整类串（查表），消费者只允许追加布局类」。

例 1 — Button 双维查表（variant × size 每格都是含内距/字号/配色的完整串，一次只取一格）：

```ts
// Button.tsx:22-24
const VARIANT_CLASSES: Record<ButtonVariant, Record<ButtonSize, string>> = {
  primary: {
    md: 'rounded-md bg-accent px-4 py-2 text-sm font-medium text-accent-fg transition-colors hover:brightness-110 focus-visible:ring-2 ...',
    sm: 'rounded-md bg-accent px-2.5 py-1.5 text-xs font-medium ...',
  }, ...
```

例 2 — Badge 单维查表（soft 底 + 同语义字色，深浅主题免分支由 token 承载）：

```ts
// Badge.tsx:19-25
const VARIANT_CLASSES: Record<BadgeVariant, string> = {
  neutral: 'bg-surface-hover text-fg-muted',
  accent:  'bg-accent-soft text-accent', ...
```

同型还有：Dialog 的 WIDTH_CLASSES（Dialog.tsx:25-33，连 `w` 都进表，0.7.0 CHANGELOG 记录了基类 calc 压过档位类的实测教训）、IconButton SIZE/VARIANT 双表（IconButton.tsx:20,26）、StatusDot STATE_CLASSES（StatusDot.tsx:10）、Toast KIND_META（ToastProvider.tsx:34）。

### 3.3 受控/非受控并存模式

标准写法（Disclosure.tsx:53-63）：

```ts
const [innerOpen, setInnerOpen] = useState(defaultOpen)
const controlled = open !== undefined          // 传了 open 即受控
const expanded = controlled ? open : innerOpen
// onToggle: 非受控才 setInnerOpen；onOpenChange 两种模式都回调
```

同模式组件：SplitPane（`ratio` vs `defaultRatio`，SplitPane.tsx:14-18）；Tabs 走 Radix 原生 defaultValue；其余表单组件（Select/Checkbox/Switch/DatePicker…）均为**纯受控**（无内部状态），受控优先是全库口径（llms.txt:3-4 引言）。

### 3.4 默认中文 + `labels` 可覆盖

grep 确认有 `labels` props 的组件共 4 个：**Pagination**（Pagination.tsx:22-28，`PaginationLabels` 含 total 函数/perPage/prev/next/pageSizeAria）、**FilterBar**（FilterBar.tsx:20-25，reset/search）、**ChatComposer**（ChatComposer.tsx:6-11，send/stop；0.8.0 起语义变为 aria-label）、**ThemeToggle**（ThemeToggle.tsx:13-19，theme/light/dark/system）。实现模式统一为 `DEFAULT_LABELS` 常量 + `{ ...DEFAULT_LABELS, ...labels }` 展开（ThemeToggle.tsx:44）。

### 3.5 测试约定

- **位置**：与源码同目录共置，`Xxx.tsx ↔ Xxx.test.tsx`（llms.txt:6「各组件同目录 *.test.tsx 是行为契约」）；全库共 45 个测试文件（find 统计）。
- **框架**：Vitest 4 + jsdom + @testing-library/react + jest-dom（package.json devDependencies；vitest.config.ts:9-13：environment jsdom / globals / setupFiles）。
- **setup stub**：src/test/setup.ts:9-45 stub 了 hasPointerCapture/releasePointerCapture/scrollIntoView/scrollTo（Radix 需要）和 matchMedia（useTheme 模块加载期读取，默认按桌面匹配，:36-44）。
- **典型断言**：角色查询 + 类串契约。如 renderInTheme 的「暗色下类串与亮色逐字一致」。
- **llms.test.ts 双向锁**（src/test/llms.test.ts:44-64）锁三件事：
  1. 正向：llms.txt 里每个相对链接都指向真实文件（防死链，:47-51）；
  2. 反向：`src/index.ts` 每个 re-export 的源文件都必须被 llms.txt 收录——**新增组件漏登索引直接测试红**（:53-60）；
  3. 规约锚点：tokens.css / README / CHANGELOG 必须在索引内（:62-64）。
  文件读取走 `import.meta.glob` 而非 node:fs——src 随包直出会被消费方 tsc 检查，不能引入 node 类型（:9-12 注释）。

### 3.6 JSDoc 即文档

每个导出都有成段中文 JSDoc（含设计动机与坑），是唯一 API 文档层，无独立文档站（README「LLM 友好索引」节）。典型示例：

- Button.tsx:19-21（查表配方出处）+ :50-53（shrink-0 与 whitespace-nowrap 必须成对的原因）；
- useTheme.ts:8-14（key 参数化的适用边界：`<html>.dark` 全局唯一，同页面多 key 互相顶替）；
- MultiSelect.tsx:57-64（勾选不关闭菜单需 preventDefault 的原因）。

llms.txt（101 行）是给 AI 的索引层：每个导出「源文件相对链接 + 一句话 API 摘要」，与 index.ts 的同步由 llms.test.ts 锁定。

---

## 4. 主题

| 件 | 源文件 | 逻辑 |
|---|---|---|
| useTheme | src/theme/useTheme.ts:79-91 | `useSyncExternalStore` 订阅模块级 store（每 storage key 一个，Map 管理 :29-44）；返回 `{ theme, resolvedTheme, setTheme }` |
| setTheme | src/theme/useTheme.ts:67-76 | 写 `localStorage[key]` + `document.documentElement.classList.toggle('dark', resolved)` + 通知监听器；key 默认 `DEFAULT_THEME_STORAGE_KEY = 'theme'`（:13） |
| 三态 | ThemeSetting = 'light' / 'dark' / 'system'（:4） | system 态经 `matchMedia('(prefers-color-scheme: dark)')` 解析（:24-29）；模块加载期注册一次 OS 变化监听器，只刷新 system 态 store（:46-54） |
| applyStoredTheme | src/theme/applyStoredTheme.ts:13-24 | 零依赖无 React 首屏防白闪；子路径 `@non/ui/theme/preload` 供 index.html 早期脚本用；key 默认 'theme'，异常时保持亮色 |
| ThemeToggle | src/components/ui/ThemeToggle.tsx:36-40,41-57 | `CYCLE = ['light','dark','system']` 循环（:32）；图标 Sun/Moon/Monitor 映射（:33）；aria-label/title 提示下一档；基于 useTheme + IconButton |
| 存储约定 | key 默认 `'theme'`（useTheme.ts:13） | 多应用同域时传独立 key（一域多应用各占页面场景；同页面多 key 会互顶 `<html>.dark`，useTheme.ts:12-13 注释） |
| FOUC 防闪 | template/index.html:9-19 | bundle 前内联脚本按 `localStorage['theme']` 挂 `.dark`，逻辑与 applyStoredTheme 等价 |

---

## 5. 工程与分发

### 5.1 package.json

- **exports**（package.json:15-21）：`.`→`./src/index.ts`、`./theme/preload`→applyStoredTheme、`./tokens.css`、`./markdown.css`、`./llms.txt`——**源码直出**，无 dist。
- **peerDependencies**：`react ^19`、`react-dom ^19`（package.json:44-47）。
- **dependencies**：10 个 Radix 包（checkbox/dialog/dropdown-menu/popover/radio-group/select/slot/switch/tabs/tooltip）+ decimal.js + react-markdown + react-remove-scroll + rehype-highlight + remark-gfm（package.json:48-64）。
- **devDependencies**：testing-library ×2、types ×2、jsdom、react/react-dom 19、typescript 5.9、vite 8、vitest 4。
- **分发**：git tag 语义化版本，不发 npm registry（README「安装/升级」节；CHANGELOG.md:3）。

### 5.2 README「消费方必配」接线（为什么需要）

| # | 接线 | 锚点 | 为什么 |
|---|---|---|---|
| 1 | vite.config.ts `optimizeDeps.exclude: ['@non/ui']` | README「消费方两处必配」第 1 处 | 包是 TS 源码，阻止 Vite 预打包 |
| 2 | 同文件 `optimizeDeps.include: [9 个 radix 包 + react-remove-scroll]` | 同上 | 与 exclude **成对**：缺省时应用直接 import radix 会双实例加载，Radix DismissableLayer 层栈（pointer-events 协调）断裂 → dialog 内弹层不可点（README 注释 + CHANGELOG 0.1.0 dogfood E2E 回归记录） |
| 3 | index.css `@import '@non/ui/tokens.css'` | 第 2 处 | 令牌 + 类式暗色 + 配套全局 CSS |
| 4 | index.css `@source '../node_modules/@non/ui/src'` | 同上 | Tailwind v4 扫描包内类名，漏了组件裸奔 |
| 5（可选） | `@import '@non/ui/markdown.css'` + 自引 highlight.js 主题 | 「可选第三处」 | Markdown 排版样式不随 JS 走；用 Markdown 才需要 |
| 6（可选） | Vite `optimizeDeps.include` + `resolve.dedupe` 加 react-markdown 三件 | 同上 | 漏 dedupe 会内联第二份 React → 白屏 |
| 7 | index.html FOUC 内联脚本 | 「主题防白闪」 | bundle 前挂 `.dark`，防主题闪白 |

### 5.3 template/ 目录

copy 即用的最小 Vite + React 19 + Tailwind v4 应用（非 workspace 子包，template/README.md:1-4）。已内置：index.css 三行接线 + 应用基础样式、vite.config 双保险、index.html FOUC 脚本、main.tsx 挂三个根 Provider、demo 页覆盖全部组件、视口高度链布局骨架（template/README.md「已内置」节）。Android 蓝本意义：相当于「接入示例 App + 常见踩坑 FAQ」。

### 5.4 CHANGELOG 版本节奏（12 个版本）

| 版本 | 日期 | 新增大类 |
|---|---|---|
| 0.1.0 | 09-04 | 首版：12 基础组件 + 30 图标 + useTheme + date 工具 + tokens.css + template 接线 |
| 0.2.0 | 09-08 | 数据看板 5 件：Card/Tabs/Table/Badge/Switch；引入 renderInTheme 零 dark: 锁 |
| 0.2.1 | 09-08 | 文档：llms.txt + 双向锁 + `./llms.txt` exports |
| 0.2.2 | 09-29 | 反馈件：StatusDot/Banner + Toast 扩 info/warning + 2 图标 |
| 0.2.3 | 09-29 | 单图标 IconMonitor |
| 0.2.4 | 10-19 | RadioGroup |
| 0.2.5 | 11-03 | Checkbox |
| 0.2.6 | 11-05 | DatePicker min 下限 |
| 0.2.7 | 11-05 | 修复 TableHead 对齐（text-start 基类 + TEXT_ALIGN_RE 让位机制） |
| 0.2.8 | 11-10 | 修复图标被 preflight 挤换行（inline-block + align） |
| 0.3.0 | 11-10 | 数据视图 8 件：DataTable/Pagination/EmptyState/PageHeader/FilterBar/FormField/MoneyInput/QuantityInput + decimal.js |
| 0.4.0 | 11-10 | 交互版式 7 件：IconButton/NavItem/Disclosure/ThemeToggle/SplitPane/JsonView/DiffView + diff 纯函数 + 2 图标 |
| 0.5.0 | 11-10 | InlineCode + applyStoredTheme（theme/preload 子路径） |
| 0.6.0 | 11-27 | 聊天 4 件：Markdown/ChatComposer/useStickToBottom/createChatStreamReducer + markdown.css 子路径 + code-bg/code-fg token |
| 0.7.0 | 12-02 | AppDialog width xl 档（宽度类进表的教训） |
| 0.7.1 | 12-04 | 修复 Button flex 压缩/CJK 断行（shrink-0+nowrap 成对） |
| 0.8.0 | 12-04 | ChatComposer 框内圆钮 + field-sizing 自适应（minRows/maxRows） |

节奏特征：小步纯增量为主、破坏性变更为零；每个版本都写明「消费方是否需改动」；改动动机全部可追溯到具体消费方项目（work-dispatcher / non-erp / wenjin / zhiyu / tunnl / nontica）。

---

## 6. 对 Compose 迁移的启示（≤15 条）

1. **可直接映射**（概念一一对应）：Button/Badge/Card/Banner/StatusDot/EmptyState/PageHeader/FormField/Pagination → Composable + sealed class 变体；Radix Switch/Checkbox/RadioGroup/Tabs → Material3 同名件套皮或自绘。
2. **tokens.css → Compose 直接平移**：22 色语义 token 映射为 `Color` 常量对 + `isSystemInDarkTheme()` 切换的轻量 Theme（无需 CompositionLocal 大工程）；`--*-soft` 的 rgba 半透明在 Compose 用 `.copy(alpha=)` 表达。
3. **主题机制换载体**：React 靠 `<html>.dark` + CSS 变量；Compose 靠 MaterialTheme 色 Token 树。22 个 token 规模小，建议不做「原始/语义」两层，直接一层语义 Color，保持「组件零明暗分支」纪律用编译期约束（组件签名只收语义色参数）实现。
4. **「变体查表」纪律可平移**：Tailwind 类串查表 → Kotlin `data class` / 函数查表返回样式（颜色+圆角+内距），保持「变体互斥、一次取一条」思想。
5. **受控优先 API 哲学保留**：Compose 天然受控（state hoisting），与蓝本口径一致；Disclosure/SplitPane 的「受控/非受控并存」在 Compose 简化为纯受控 + `rememberSaveable` 示例，不建议做双模式。
6. **cn/无 tailwind-merge 问题整体消失**：Modifier 链天然有序（后者覆盖），蓝本因无 merge 而生的 4 条踩坑（0.2.7/0.7.0/0.7.1/0.8.0 className 覆盖类）在 Compose 不存在——这是**迁移红利**。
7. **Markdown 建议延后**：react-markdown+rehype 栈无对应物；Android 需 Markwon/自建 AnnotatedStrings 渲染器，工作量大，建议独立任务后期做。
8. **聊天状态机直接平移**：createChatStreamReducer 是零 React 纯函数 → 改写为 Kotlin sealed class + reducer 函数即可，50ms flush 调度对应协程 Flow；这是迁移成本最低的模块之一。
9. **DiffView 算法平移、渲染重写**：diffLines LCS 可直接翻译；行渲染换成 LazyColumn。
10. **SplitPane 降级或延后**：pointer capture 拖拽在 Compose 可做（pointerInput + expectDrag）但无障碍键盘调整语义（role=separator）需自建；桌面场景少，建议延后。
11. **DatePicker 系换基座**：自建月历可平移（date.ts 纯函数直接翻译），但 Compose Material3 自带 DatePicker；建议评估用 Material3 壳 + 蓝本 API 形状（'yyyy-MM-dd' 字符串受控值）。
12. **MoneyInput/QuantityInput 平移**：Decimal 精度逻辑换 BigDecimal，聚焦草稿/失焦归一化两态在 TextField 的 `onValueChange`/focus 事件里等价实现。
13. **全局 Provider → CompositionLocal / 单例门面**：ConfirmProvider（Promise→suspend 函数）与 ToastProvider（→ SnackbarHost 封装或自建 overlay）语义保留；applyStoredTheme 的 FOUC 问题在 Compose 单 Activity 下对应「splash/SplashScreen 主题预设」，机制不同需重设计。
14. **测试约定平移**：同目录共置 + 行为契约断言的形态保留（Compose 换 Robolectric/Compose UI test）；「暗色下类串一致」锁换成「语义色参数断言」；llms.txt 索引锁可平移为「导出清单 ↔ 文档索引」一致性测试。
15. **llms.txt + JSDoc 即文档的形态保留**：KDoc 承担 JSDoc 角色；llms.txt 变体（Android 侧组件索引）值得第一版就建，双向锁测试同样值得。

---

## 7. 待确认

- `select-search.tsx` 的 `useListNavigation` 键盘漫游细节未逐行精读（select-search.tsx:72-110），迁移 searchable 弹层时需精读。
- ConfirmProvider 的实现主体（AppDialog 组装、focus 陷阱）只读了签名段（ConfirmProvider.tsx:6-18），Promise 化细节未逐行核。
- 蓝本无 Storybook/文档站（确认过无相关目录）；llms.txt 是唯一索引层。
- 图标 37 个的完整名单以 llms.txt:79 为准（icons.tsx 内逐个未展开）。
