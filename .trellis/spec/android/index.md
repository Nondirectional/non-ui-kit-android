# android — 跨模块通用规范

Android 库模块（`non-ui-icons` / `non-ui` / `non-ui-markdown`）与 `sample-app` 共用的通用规范入口。

## Pre-Development Checklist

- [android/kotlin-style.md](kotlin-style.md)
- [android/compose-conventions.md](compose-conventions.md)
- [android/testing.md](testing.md)
- [android/quality-guidelines.md](quality-guidelines.md)

## Quality Check

```bash
./gradlew build                # 编译 + 单测 + lint 生命周期
./gradlew ktlintCheck detekt   # 静态检查
./gradlew :non-ui:testDebugUnitTest   # Robolectric 测试链路
```

正文待 00-bootstrap-guidelines 回填。
