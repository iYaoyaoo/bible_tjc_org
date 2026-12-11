# 交接清单

> 目标：接手人拿到仓库与凭据后，能在第一天独立构建、验证、发版。  
> 先读[协作与文档同步规范](../AGENTS.md)：任何代码/配置/行为改动都必须同步更新文档与[项目日志](./changelog.md)。  
> 关联文档：[README](../README.md) · [开发环境](./development.md) · [发版与 CI](./release-ci.md) · [进度与路线图](./progress.md)

## 1. 第一天要做什么

按顺序执行，任何一步失败先停下来排查，不要跳到发版。

### 1.1 获取访问权

- [ ] 接受 GitHub 仓库邀请，确认能打开 <https://github.com/iYaoyaoo/bible_tjc_org>。
- [ ] 确认能看到 Actions、Releases、Settings → Secrets and variables → Actions。
- [ ] 本地 `gh auth status` 显示已登录且有 `repo`、`workflow` 权限。
- [ ] 拿到 release keystore 与密码（见第 2 节），不要通过聊天工具明文传输。

### 1.2 通读文档

至少按这个顺序读：

1. [README](../README.md)：项目定位、当前版本、快速开始。
2. [需求文档](./requirements.md)：做什么、为什么、不做什么。
3. [架构与实现](./architecture.md)：代码结构、注入脚本、桥、持久化。
4. [开发环境](./development.md)：本机路径、从零恢复、故障排查。
5. [发版与 CI](./release-ci.md)：tag、Secrets、回滚、签名冲突。
6. [进度与路线图](./progress.md)：已完成、已知问题、待修正。
7. [项目日志](./changelog.md)：逐提交/逐版本变更、发版产物与验证记录。
8. [决策记录](./adr.md)：关键取舍与理由。
9. [iOS 规划](./ios-plan.md)：如果接手 iOS。

### 1.3 恢复环境并构建

```bash
git clone https://github.com/iYaoyaoo/bible_tjc_org.git
cd bible_tjc_org

export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"
export ANDROID_HOME="$HOME/.local/share/erhema/android-sdk"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$HOME/.local/bin:$PATH"

chmod +x gradlew
java -version
./gradlew --version
./gradlew :app:assembleDebug -PversionName="0.2.4-local" -PversionCode=204
```

如果路径不存在，按[开发环境](./development.md)从零安装 JDK/SDK。

### 1.4 验证 CI 与 Release

```bash
gh run list --repo iYaoyaoo/bible_tjc_org --limit 5
gh release list --repo iYaoyaoo/bible_tjc_org
gh release view v0.2.4 --repo iYaoyaoo/bible_tjc_org

mkdir -p /tmp/erhema-check && cd /tmp/erhema-check
gh release download v0.2.4 --repo iYaoyaoo/bible_tjc_org
shasum -a 256 -c SHA256SUMS.txt
```

- [ ] 最近一次 `main` debug run 成功。
- [ ] `v0.2.4` Release 存在，含 APK/AAB/SHA256。
- [ ] SHA256 校验通过。

### 1.5 装机验证

```bash
adb devices
adb install -r app-release.apk
```

按[需求文档 5.2](./requirements.md#52-真机功能)抽查：

- [ ] 冷启动进入站点。
- [ ] 返回键行为正常。
- [ ] 右侧把手打开菜单，6 项可用。
- [ ] 繁转简开关生效。
- [ ] 状态栏图标在深/浅色页面可见。
- [ ] 外链跳到浏览器。
- [ ] 无网/错误页有浏览器出口。

### 1.6 备份与安全

- [ ] 把 keystore 与密码复制到至少两份离线安全位置。
- [ ] 确认 `git status` 没有 keystore、密码、`local.properties`。
- [ ] 确认自己能列出 4 个 Actions Secrets 名称（不需要看到值）。
- [ ] 不要在公开渠道贴 Release 资产、日志中的签名信息或私密链接。

## 2. 需要向原作者索取的凭据

| 凭据 | 用途 | 必要性 | 备注 |
|---|---|---|---|
| GitHub 仓库权限 | clone、push、Actions、Releases | 必须 | 建议 Collaborator + Write；发版/改 Secrets 需要 Admin 或相应权限 |
| `ANDROID_KEYSTORE_BASE64` 对应的 keystore 文件 | 本地签名 release | 必须 | 只传输文件，不走仓库；配合密码 |
| keystore 密码 | 本地签名、恢复 Secrets | 必须 | 高敏感；离线传递 |
| key alias | 签名配置 | 必须 | 当前为 `erhema` |
| key 密码 | 签名配置 | 必须 | 高敏感；可能与 keystore 密码相同，以实际为准 |
| GitHub Actions Secrets 写权限 | 更新/轮换签名 Secrets | 发版需要 | 仓库 Settings 权限 |
| 发布资产访问权 | 下载历史 APK/AAB | 必须 | 私有仓库需登录 |

**不需要**：站点账号、Google 账号、Vercel 账号、Apple 开发者账号（当前项目未使用）。

如果拿不到原 keystore：

- 无法为已安装用户提供可覆盖升级的 APK；只能让用户卸载重装，或更换包名。
- CI 的 4 个 Secrets 无法“读回”，只能在有权限的账号里重新设置。
- 因此交接时 keystore 的优先级高于代码。

## 3. 项目可用的自检步骤

### 3.1 代码与历史

```bash
git log --oneline --decorate -10
git tag -l
git describe --tags
```

预期：HEAD 在 `main`，最新 tag 为 `v0.2.4`，提交历史包含 `55cf402`、`aec4ee0`、`cbb629c`、`b9e8686`、`8b35aeb`、`15591b3`、`3fcf050`、`a64afee`、`8bf3f7d`、`5a02262` 以及 `v0.2.4` tag 提交。

### 3.2 构建

```bash
./gradlew :app:assembleDebug -PversionName="check" -PversionCode=9999
test -f app/build/outputs/apk/debug/app-debug.apk && echo "debug OK"
```

不要求 `versionName=check` 符合语义；本地自检只需要构建通过。正式发版必须用 `X.Y.Z` 与映射后的 `versionCode`。

### 3.3 签名 Release

```bash
export ANDROID_KEYSTORE_PATH="$HOME/.local/share/erhema/keys/erhema-release.keystore"
export ANDROID_KEYSTORE_PASSWORD="$(cat "$HOME/.local/share/erhema/keys/keystore-password.txt")"
export ANDROID_KEY_ALIAS="erhema"
export ANDROID_KEY_PASSWORD="$ANDROID_KEYSTORE_PASSWORD"

./gradlew :app:assembleRelease -PversionName="0.2.4" -PversionCode=204
"$HOME/.local/share/erhema/android-sdk/build-tools/36.0.0/apksigner" \
  verify --print-certs app/build/outputs/apk/release/app-release.apk
```

- [ ] 产物是 `app-release.apk`，不是 `app-release-unsigned.apk`。
- [ ] `apksigner verify` 输出 `Verifies` / `Verified using ...: true`。
- [ ] 证书与历史 Release 一致（对比证书指纹，不要只看 DN）。

### 3.4 CI

```bash
gh workflow list --repo iYaoyaoo/bible_tjc_org
gh run list --repo iYaoyaoo/bible_tjc_org --limit 10
gh secret list --repo iYaoyaoo/bible_tjc_org
```

- [ ] workflow `android-ci` 存在。
- [ ] 最近 `main` push 的 debug run 成功。
- [ ] 4 个签名 Secrets 名称齐全。
- [ ] 不要试图读取 Secret 值；GitHub 不提供读回。

### 3.5 Release

- [ ] `gh release view v0.2.4` 能看到 APK/AAB/SHA256。
- [ ] 下载后 SHA256 与 `SHA256SUMS.txt` 一致。
- [ ] APK 可安装、能打开站点。
- [ ] 关于页版本号显示 `0.2.4 (204)`。

### 3.6 仓库卫生

```bash
git status --short
git ls-files | grep -E 'keystore|\.jks|\.b64|local\.properties|password' || echo "no secrets tracked"
```

- [ ] 没有未提交的功能改动（文档除外）。
- [ ] 没有 keystore/密码/`local.properties` 被跟踪。
- [ ] `.gitignore` 覆盖 `.gradle/`、`build/`、`local.properties`、`*.keystore`、`*.jks`、`*.b64`、`.DS_Store`、`build-output/`、`.trae/`、`.screenshots/`、`.kotlin/`。

## 4. 环境差异注意点

### 4.1 macOS vs Windows

| 项目 | macOS | Windows |
|---|---|---|
| 构建 | `./gradlew` | `gradlew.bat` |
| JDK | `.../Contents/Home` | `C:\Program Files\Eclipse Adoptium\jdk-17...` |
| SDK | `~/Library/Android/sdk` 或 `~/.local/share/erhema/android-sdk` | `%LOCALAPPDATA%\Android\Sdk` |
| `local.properties` | `sdk.dir=/Users/.../android-sdk` | `sdk.dir=C\:\\Users\\...\\Android\\Sdk` |
| 环境变量 | `export` | `set` / `setx` |
| adb | `$ANDROID_HOME/platform-tools/adb` | `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe` |
| gh | `~/.local/bin/gh` | `where gh` |
| 路径分隔 | `/` | `\`（properties 中转义） |
| 可执行位 | `chmod +x gradlew` | 不需要 |
| CI Runner | ubuntu-latest | 同左（不要用 Windows runner） |

### 4.2 JDK

- 必须 JDK 17；不要用系统自带 JDK 或 JDK 21/24 直接构建。
- `./gradlew --version` 显示的 JVM 必须是 17。
- Gradle daemon 可能缓存旧 JVM；切换 JDK 后 `./gradlew --stop`。

### 4.3 Android SDK

- 必须 `platforms;android-36`、`build-tools;36.0.0`；`platform-tools` 用于 adb。
- `local.properties` 不提交；新机器必须自己创建或设置 `ANDROID_HOME`。
- `sdkmanager` 不在 PATH 时用绝对路径 `$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager`。

### 4.4 签名

- keystore 路径可以是任意本地路径，只要四个环境变量指向正确。
- 不要把 keystore 放在仓库目录内；即使 `.gitignore` 覆盖，也有误提交风险。
- CI 的 keystore 只在 `$RUNNER_TEMP` 中存在，作业结束销毁。
- 更换 keystore 会导致老用户无法覆盖升级；交接时务必确认拿到的是同一份。

### 4.5 其他

- 项目没有 `LICENSE` 文件；对外分发/改许可前需要维护者决定。
- 私有仓库的 Release 资产需要登录 GitHub 才能下载；交接时确认对方有仓库访问权。
- 站点是第三方服务，任何“登录/离线/429”问题都不应通过修改壳来绕过访问控制。

## 5. 交接完成标准

- [ ] 新机器能独立完成 debug 与 signed release 构建。
- [ ] 能独立解释 `page-fix.js` 的五段作用与两个 JS 桥。
- [ ] 能独立完成一次 tag 发版（在测试 tag 上演练，或明确由原作者陪同）。
- [ ] 能独立回滚/发 patch 版本。
- [ ] keystore 有至少两份离线备份，且接手人知道位置。
- [ ] 知道哪些问题是站点限制（429/Google 登录/离线），哪些是壳的实现限制。
- [ ] 知道文档与代码不一致处在[进度文档 3.3](./progress.md#33-文档与代码不一致处理状态)。
