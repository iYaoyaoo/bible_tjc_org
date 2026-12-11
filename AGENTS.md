# 协作与文档同步规范

> 本文件对本仓库的所有维护者、自动化会话与后续接手人生效。  
> 关联文档：[README](./README.md) · [项目日志](./docs/changelog.md) · [发版与 CI](./docs/release-ci.md)

## 1. 强制同步规则

任何代码、配置、构建、CI 或行为改动，必须在**同一次提交**中同步更新：

- [项目日志](./docs/changelog.md)：记录日期、类型、变更、影响与验证。
- 受影响的项目文档：README、需求、架构、开发环境、发版 CI、交接清单、ADR。
- 版本或发版相关改动：README 当前版本、进度状态、changelog 发布记录。

不允许“先改代码，文档以后再说”。如果确实无法在同一提交完成，最迟在推送或打 tag 前补齐。

## 2. 就地修正，不并列新旧说法

- 项目说明、需求、架构、开发、发版、交接文档以**当前仓库事实**为准。
- 发现过时内容时，直接修正或覆盖原段落，不要只在末尾追加新说明，避免新旧说法同时存在。
- 需要保留历史事实时，把历史放进[项目日志](./docs/changelog.md)的对应提交/版本记录，而不是让旧说法继续留在现行文档中。
- changelog 的历史条目本身是历史记录；如果条目内容有误，直接修正该条目并注明更正来源，不新增一条重复描述。
- 任何“已通过”“已验证”的表述必须有命令输出、CI run、Release 资产或真机记录作为依据；没有依据就写“未验证/待补”。

## 3. 日志记录格式

日常改动先写入[项目日志第 3 节“未发布”](./docs/changelog.md#3-未发布)，格式：

```text
### YYYY-MM-DD · <type>: <summary>
- 变更：
- 影响：
- 验证：
- 提交：<hash，发版或补记时填写>
```

`type` 沿用仓库已有前缀：`init`、`feat`、`fix`、`refactor`、`docs`。

发版时把“未发布”条目移入对应版本段，补齐 tag、目标提交、`versionName` / `versionCode`、APK/AAB、SHA256、CI 与真机验证结果。

## 4. 发版流程

发版必须遵循[发版与 CI](./docs/release-ci.md)：

1. 版本号 `vX.Y.Z`，`versionCode = X * 10000 + Y * 100 + Z`。
2. 本地 debug 与 signed release 构建通过，`apksigner verify` 通过。
3. 更新 README、进度文档、项目日志中的版本与发版记录。
4. 提交后创建 annotated tag，推送 `main` 与 tag。
5. CI 成功后核验 Release 资产、SHA256 与 artifacts，并把结果补记到项目日志。
6. tag 不可变；回滚发新 patch，不移动已有 tag。

## 5. 提交前检查

- [ ] 代码/配置/行为改动已同步到项目文档。
- [ ] `docs/changelog.md` 已更新，验证一栏有实际证据。
- [ ] 现行文档没有与仓库现状冲突的旧说法。
- [ ] README 文档索引与目录结构没有遗漏新增文档。
- [ ] 没有提交 keystore、密码、`local.properties` 或构建产物。
