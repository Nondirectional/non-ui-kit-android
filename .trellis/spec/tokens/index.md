# tokens — 令牌模块规范

`non-ui-tokens`（纯 JVM）模块的规范：22 色系统、命名、打包格式与守卫测试。

## Pre-Development Checklist

- [tokens/token-naming.md](token-naming.md) — 22 色命名 / 明暗成对 / `NonColor` ULong 打包 / 颜色字面量禁令（待子任务 2 回填）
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

token-naming.md 正文待子任务 2 回填。
