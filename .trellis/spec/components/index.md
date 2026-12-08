# components — 组件模块规范

`non-ui` 模块的组件层规范：样式对象范式与公共件。

## Pre-Development Checklist

- [components/style-objects.md](style-objects.md)
- [components/popups.md](popups.md)

## Quality Check

```bash
./gradlew :non-ui:testDebugUnitTest   # Robolectric 组件契约测试
./gradlew ktlintCheck detekt
```

正文待 00-bootstrap-guidelines 回填。
