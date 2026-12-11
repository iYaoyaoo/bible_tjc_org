# 发版与 CI

> 对应代码：`main`（v0.2.4 发版提交）  
> 关联文档：[README](../README.md) · [开发环境](./development.md) · [交接清单](./handover.md) · [进度与路线图](./progress.md) · [项目日志](./changelog.md) · [协作规范](../AGENTS.md)

## 1. Workflow 概览

文件：[.github/workflows/android.yml](../.github/workflows/android.yml)  
名称：`android-ci`

### 1.1 触发条件

| 事件 | ref | 行为 |
|---|---|---|
| `push` 到 `main` | `refs/heads/main` | 跑 `debug` job，上传 debug APK |
| `push` tag `v*` | `refs/tags/v*` | 跑 `release` job，签名 APK/AAB，创建 GitHub Release |
| `pull_request` | `refs/pull/...` | 跑 `debug` job；不接触 Secrets |
| `workflow_dispatch` | 任意分支 | 跑 `debug` job（当前没有手动版本输入） |

`concurrency` 按 `android-<workflow>-<ref>` 分组，`cancel-in-progress: true`：同一 ref 的新构建会取消旧构建。

### 1.2 权限

- 顶层 `permissions: contents: read`。
- `release` job 单独声明 `contents: write`，只有 tag 发版需要。
- 不使用 `pull_request_target`；PR 不接触签名 Secrets。

### 1.3 作业划分

| Job | 条件 | Runner | 超时 | 关键步骤 |
|---|---|---|---|---|
| `debug` | 非 tag（`!startsWith(github.ref, 'refs/tags/v')`） | `ubuntu-latest` | 30 分钟 | checkout → JDK 17 → 准备 SDK → setup-gradle → `assembleDebug` → 上传 artifact |
| `release` | tag `v*` | `ubuntu-latest` | 30 分钟 | checkout（`fetch-depth: 0`）→ JDK 17 → 准备 SDK → 解析版本 → 检查 tag 未发版 → 解码 keystore → 构建 APK/AAB → `apksigner verify` → SHA256 → 上传 artifact → 创建 Release |

两者都会在失败时上传 `app/build/reports/`、`app/build/test-results/` 作为诊断 artifact。

### 1.4 版本注入

debug：

```bash
./gradlew :app:assembleDebug \
  -PversionName="0.0.${GITHUB_RUN_NUMBER}" \
  -PversionCode="${GITHUB_RUN_NUMBER}"
```

release：

```bash
./gradlew :app:assembleRelease :app:bundleRelease \
  -PversionName="<tag 去掉 v>" \
  -PversionCode="<映射值>"
```

`app/build.gradle.kts` 用 `providers.gradleProperty("versionName"/"versionCode")` 读取，默认 `0.1.0` / `1`。

## 2. 版本号映射规则

### 2.1 规则

```text
tag:          vX.Y.Z 或 vX.Y.Z-suffix
versionName:  X.Y.Z 或 X.Y.Z-suffix（去掉前导 v）
versionCode:  X * 10000 + Y * 100 + Z
约束:         X/Y/Z 为非负整数；Y <= 99；Z <= 99；versionCode <= 2,100,000,000
```

示例：

| tag | versionName | versionCode |
|---|---|---|
| `v0.2.1` | `0.2.1` | `201` |
| `v0.2.2` | `0.2.2` | `202` |
| `v0.2.3` | `0.2.3` | `203` |
| `v0.2.4` | `0.2.4` | `204` |
| `v1.0.0` | `1.0.0` | `10000` |
| `v0.2.3-rc1` | `0.2.3-rc1` | `203`（与稳定版相同，不要这样发） |

### 2.2 注意

- **预发布后缀不会改变 versionCode**。`v0.2.3-rc1` 与 `v0.2.3` 都是 203，可能导致升级/降级歧义；当前流程不建议用后缀发 Release。
- `minor`/`patch` 超过 99 会直接失败；不要把日期直接塞进 minor/patch。
- 版本号必须单调递增；同一 tag 不允许重复发 Release（workflow 用 `gh release view` 检查，存在即失败）。
- 版本号来自 tag，仓库里没有单独的版本文件；改版本 = 打新 tag。

## 3. 签名 Secrets

CI 使用 4 个仓库 Secrets。**这里只写名称与用途，不写任何值。**

| Secret 名称 | 用途 | 敏感级别 |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | release keystore 文件的单行 Base64 | 高 |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 密码 | 高 |
| `ANDROID_KEY_ALIAS` | key alias（当前为 `erhema`） | 低 |
| `ANDROID_KEY_PASSWORD` | key 密码 | 高 |

workflow 中的使用方式：

1. `ANDROID_KEYSTORE_BASE64` 解码到 `$RUNNER_TEMP/release.keystore`。
2. `keytool -list` 校验 keystore 可读。
3. Gradle 从环境变量读取 `ANDROID_KEYSTORE_PATH/PASSWORD`、`ANDROID_KEY_ALIAS/KEY_PASSWORD`。
4. 构建后 `apksigner verify --print-certs`。
5. runner 临时目录随作业销毁；日志中 Secrets 会被 GitHub 掩码。

### 3.1 设置/更新 Secrets（不打印值）

```bash
export PATH="$HOME/.local/bin:$PATH"
REPO="iYaoyaoo/bible_tjc_org"
KEY_DIR="$HOME/.local/share/erhema/keys"

base64 -i "$KEY_DIR/erhema-release.keystore" | tr -d '\n' > /tmp/erhema-keystore.b64

gh secret set ANDROID_KEYSTORE_BASE64 --repo "$REPO" < /tmp/erhema-keystore.b64
gh secret set ANDROID_KEYSTORE_PASSWORD --repo "$REPO" < "$KEY_DIR/keystore-password.txt"
gh secret set ANDROID_KEY_ALIAS --repo "$REPO" --body "erhema"
gh secret set ANDROID_KEY_PASSWORD --repo "$REPO" < "$KEY_DIR/keystore-password.txt"

rm -f /tmp/erhema-keystore.b64
```

查看名称（不显示值）：

```bash
gh secret list --repo iYaoyaoo/bible_tjc_org
```

## 4. Keystore 的保存、备份与恢复

### 4.1 本地位置

```text
~/.local/share/erhema/keys/erhema-release.keystore   # 签名密钥
~/.local/share/erhema/keys/erhema-release.keystore.b64
~/.local/share/erhema/keys/keystore-password.txt     # 密码文件
```

这些文件**不在仓库内**，`.gitignore` 覆盖 `*.keystore`、`*.jks`、`*.b64`、`*.p12`、`*.pfx`。

### 4.2 备份

至少保留两份离线备份（加密磁盘/密码管理器附件/离线 U 盘）：

```bash
mkdir -p ~/erhema-backup
cp ~/.local/share/erhema/keys/erhema-release.keystore ~/erhema-backup/
cp ~/.local/share/erhema/keys/keystore-password.txt ~/erhema-backup/
chmod 600 ~/erhema-backup/*
```

注意：

- 不要把备份放进仓库、聊天工具、公开云盘明文目录。
- 密码文件与 keystore 分开存放更安全，但要保证接手人能同时拿到。
- 定期验证备份可读：`keytool -list -keystore <备份文件> -storepass "$(cat <密码文件>)"`。

### 4.3 恢复

```bash
mkdir -p ~/.local/share/erhema/keys
cp <备份>/erhema-release.keystore ~/.local/share/erhema/keys/
cp <备份>/keystore-password.txt ~/.local/share/erhema/keys/
chmod 600 ~/.local/share/erhema/keys/*

keytool -list -keystore ~/.local/share/erhema/keys/erhema-release.keystore \
  -storepass "$(cat ~/.local/share/erhema/keys/keystore-password.txt)"
```

如果 keystore 丢失：

- 无法再为已安装用户提供可覆盖升级的 APK（Android 要求同一包名 + 同一签名证书）。
- 只能让用户卸载重装（会丢失应用私有数据/Cookie），或更换包名重新发布。
- 因此 keystore 与密码必须作为最高优先级资产备份。

## 5. Tag → Release 完整步骤

### 5.1 发版前检查

- [ ] `main` 工作区干净，已拉取最新：`git status`、`git pull --ff-only`。
- [ ] 本地 debug 构建成功：`./gradlew :app:assembleDebug`。
- [ ] 本地 signed release 构建成功，`apksigner verify` 通过。
- [ ] CI 在 `main` 的最近一次 debug run 成功。
- [ ] 版本号符合 `X.Y.Z`，`Y/Z <= 99`，且大于上一版。
- [ ] 目标 tag 不存在：`git tag -l vX.Y.Z`、`gh release view vX.Y.Z` 均应无结果。
- [ ] Release Secrets 四个都在：`gh secret list`。
- [ ] 关于页/README/进度文档的版本信息已更新（如果本次改动涉及）。
- [ ] [项目日志](./changelog.md)的“未发布”条目已与实际提交核对。
- [ ] 没有提交 keystore、密码、`local.properties`、构建产物。

### 5.2 打 tag 并推送

```bash
export PATH="$HOME/.local/bin:$PATH"

git checkout main
git pull --ff-only
git status

git tag -a v0.2.5 -m "eRhema 0.2.5"
git push origin v0.2.5
```

> tag 一旦推送就不要移动或删除；发版失败时修代码后打新 patch tag。

### 5.3 观察流水线

```bash
gh run list --repo iYaoyaoo/bible_tjc_org --limit 5
gh run watch --repo iYaoyaoo/bible_tjc_org <run_id>
```

release job 的关键日志：

- `Resolve version`：确认 `versionName` / `versionCode`。
- `Verify tag is new`：确认没有重复 Release。
- `Decode keystore`：确认 keystore 可读。
- `Build signed release`：确认构建成功。
- `Verify APK signature`：确认签名证书。
- `Create GitHub Release`：确认 Release 创建。

### 5.4 校验 Release

```bash
gh release view v0.2.5 --repo iYaoyaoo/bible_tjc_org

mkdir -p /tmp/erhema-release && cd /tmp/erhema-release
gh release download v0.2.5 --repo iYaoyaoo/bible_tjc_org
shasum -a 256 -c SHA256SUMS.txt
```

真机安装：

```bash
adb install -r app-release.apk
```

验证清单见[需求文档 5.2](./requirements.md#52-真机功能)。

### 5.5 发布后

- 确认 Release 不是 draft/prerelease（除非明确要预发布）。
- 更新 README 的“当前版本”和 Release 链接。
- 在[进度文档](./progress.md)记录版本、commit、已知问题。
- 在[项目日志](./changelog.md)归档本次版本：tag、目标提交、`versionCode`、产物、SHA256、CI 与验证结果。
- 通知使用者：签名未变可覆盖安装；debug 版需先卸载。

## 6. 回滚

### 6.1 原则

- **tag 不可变**：不要 `git tag -f`、不要强推 tag、不要删除已有 tag 来“重发同一版本”。
- **versionCode 必须递增**：回滚不是把版本号改小，而是发布一个包含修复的新 patch 版本（例如 `0.2.5`）。
- 旧 Release 保留，便于用户下载上一版；不要用 `--clobber` 覆盖资产。

### 6.2 发布坏了怎么办

1. 如果只是 Release 说明/资产缺失：修复 workflow 后打新 patch tag，重新构建。
2. 如果 APK 有严重问题：
   - 保留出问题的 tag 与 Release（历史可追溯）；
   - 打新 patch tag（versionCode 更大）修复；
   - 在 Release notes 标注“请升级到 vX.Y.Z”。
3. 如果 Release 误建但尚未有人下载：可以删除 GitHub Release（**不要删 tag**），再重新走流程；但更推荐新 patch，避免 tag 与 Release 不一致。
4. 如果 keystore 泄露：立即停止发版，生成新 keystore 意味着老用户无法覆盖升级；需要评估更换包名/通知用户卸载重装，并轮换所有 Secrets。

## 7. Debug/Release 签名不同导致覆盖安装失败

- debug 使用 Android 默认 debug keystore；release 使用 `erhema-release.keystore`。两者证书不同。
- Android 安装时校验 `applicationId` + 签名证书；不同证书会报：

```text
INSTALL_FAILED_UPDATE_INCOMPATIBLE: Package io.github.iyaoyaoo.erhema signatures do not match previously installed version
```

处理：

```bash
adb uninstall io.github.iyaoyaoo.erhema
adb install -r app-release.apk
```

注意：卸载会清除应用私有数据（包括 WebView Cookie/登录态）；如果用户已登录，提醒先确认是否可重新登录。

## 8. CI 失败排查

| 失败步骤 | 常见原因 | 处理 |
|---|---|---|
| `Prepare Android SDK` | runner 没有 `sdkmanager` 或许可未接受 | workflow 已做 best-effort；若自定义 runner，手动 `sdkmanager --licenses` |
| `Resolve version` | tag 不是 `vX.Y.Z`、minor/patch > 99、versionCode 溢出 | 修正 tag 或版本规则；不要强推 tag，打新 tag |
| `Verify tag is new` | 该 tag 已有 Release | 换新版本号；不要覆盖 |
| `Decode keystore` | Secret 为空、Base64 多行/损坏、密码错误 | `gh secret list` 检查名称；重新生成单行 Base64；本地 `keytool -list` 验证 |
| `Build signed release` | 签名环境变量缺失/错误、依赖下载失败、R8 规则问题 | 看 `--stacktrace --info`；先在本地复现 |
| `Verify APK signature` | 产物未签名或 apksigner 路径错 | 确认 `app-release.apk` 存在且本地 `apksigner verify` 通过 |
| `Create GitHub Release` | `contents: write` 不足、Release 已存在、资产未匹配 | 检查 job 权限与 `fail_on_unmatched_files`；确认文件路径 |
| 下载 artifact 为空 | `if-no-files-found: error` 触发 | 看构建日志与 diagnostics artifact |

失败时先下载 `diagnostics-*` artifact（保留 7 天），再决定是否重跑。重跑同一 tag 的 workflow 不会创建新 Release；如果 Release 已存在，`Verify tag is new` 会拦截。
