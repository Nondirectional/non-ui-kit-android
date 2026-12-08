# android — 跨模块通用规范

Android 库模块（`non-ui-icons` / `non-ui` / `non-ui-markdown`）与 `sample-app` 共用的通用规范入口。

## Pre-Development Checklist

- [android/quality-guidelines.md](quality-guidelines.md) — **版本基线表 + BOM/AGP 耦合 Gotcha + maven-publish 双守卫 + api/implementation 口径**（子任务 1 已回填）
- [android/kotlin-style.md](kotlin-style.md) — ktlint 配置 + KGP 2.4 的 `compilerOptions` 写法（子任务 1 已回填）
- [android/compose-conventions.md](compose-conventions.md) — 纯受控 / 样式对象 / modifier / 无障碍 / 文案（待子任务 2 / 6 回填）
- [android/testing.md](testing.md) — 两层策略 + Robolectric SDK 36 前置 + ui-test-manifest Gotcha + **三条守卫测试的具体规则**（子任务 1 / 2 已回填）

## Quality Check

```bash
./gradlew build                                # 编译 + 单测（debug/release）+ lint 生命周期
./gradlew ktlintCheck detekt                   # 静态检查（当前零告警）
./gradlew :non-ui:checkDebugAarMetadata        # 升 BOM / AGP 前必跑
./gradlew publishToMavenLocal                  # 4 模块产物到 ~/.m2/repository/com/non/ui/
```

compose-conventions.md 正文待子任务 2 / 6 用真实代码回填；其余三文件已由子任务 1 填入脚手架期契约。
