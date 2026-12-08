# tokens — 令牌模块规范

`non-ui-tokens`（纯 JVM）模块的规范：22 色系统、命名、打包格式与守卫测试。

## Pre-Development Checklist

- [tokens/token-naming.md](token-naming.md)

## Quality Check

```bash
./gradlew :non-ui-tokens:test   # 令牌一致性 + 守卫测试（纯 JVM，毫秒级）
./gradlew publishToMavenLocal   # jar 产物
```

正文待 00-bootstrap-guidelines 回填。
