# tokens — 令牌模块规范

`non-ui-tokens`（纯 JVM）模块的规范：22 色系统、命名、打包格式与守卫测试。

## Pre-Development Checklist

- [tokens/token-naming.md](token-naming.md) — **`NonColor` 位布局与 `argb()` 工厂 Gotcha / 22 色命名表 / 颜色字面量禁令 / toM3**（子任务 2 已回填）
- 父任务 `design.md` §2.1（结构）/ §2.2（主题双轨）— 实现时对照
- 蓝本 `../non-ui-kit-react/src/tokens.css:26-75` — 取值的唯一来源

## 模块约束（子任务 1 建立，不要改）

- `kotlin("jvm")`，**零 Android / Compose 依赖**（`ui-graphics` 只发 stubs，JVM 模块解析它运行会 `NoSuchMethodError`）。
- `java { toolchain.languageVersion = 21 }`。
- 测试依赖只有 `kotlin-test`。

## Quality Check

```bash
./gradlew :non-ui-tokens:test     # 令牌一致性 + 守卫测试（纯 JVM，毫秒级）
./gradlew publishToMavenLocal     # ~/.m2/.../non-ui-tokens/0.1.0/ 产出 jar + sources + pom + module
```

守卫测试的具体断言见 `android/testing.md`「守卫测试」节。
