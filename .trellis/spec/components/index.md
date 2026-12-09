# components — 组件模块规范

`non-ui` 模块的组件层规范：样式对象范式与公共件。

## Pre-Development Checklist

- [components/style-objects.md](style-objects.md) — **样式对象范式实现形状 + 完整性守卫 toColorSet 模板 + 评审拍板记录（子任务 6 已回填，新组件必读）**
- [components/popups.md](popups.md) — **NonPopup 双路径与定位纯函数 / NonPickerTrigger / SearchableList 禁用项导航裁决（子任务 9 必读）/ LabelsZh**（子任务 4 已回填）

## Quality Check

```bash
./gradlew :non-ui:testDebugUnitTest   # Robolectric 组件契约测试
./gradlew ktlintCheck detekt
```

正文待 00-bootstrap-guidelines 回填。
