# 开发环境与构建

> 对应代码：`main` @ `a64afee`（tag `v0.2.3`）  
> 关联文档：[README](../README.md) · [架构与实现](./architecture.md) · [发版与 CI](./release-ci.md) · [交接清单](./handover.md)

## 1. 当前维护环境（已实测）

| 项目 | 值 |
|---|---|
| 机器 | macOS 15.8.3，`Darwin x86_64` |
| JDK | Temurin `17.0.21.1+2`，路径 `~/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home` |
| Android SDK | `~/.local/share/erhema/android-sdk` |
| 已装 Platform | `android-36` |
| 已装 Build-Tools | `36.0.0`、`35.0.0` |
| Platform-Tools | ADB `1.0.41`（`37.0.3`），位于 SDK 的 `platform-tools/adb` |
| cmdline-tools | `~/.local/share/erhema/android-sdk/cmdline-tools/latest/bin/sdkmanager` |
| Gradle | Wrapper `8.11.1`（无需全局安装；本机没有 `gradle` 命令） |
| AGP / Kotlin | `8.10.1` / `2.1.21` |
| gh | `~/.local/bin/gh`，已登录 `iYaoyaoo` |
| 构建验证 | 2026-12-11：debug 33s、signed release 41s；release APK 约 590 KB |

`java`、`adb`、`sdkmanager`、`gh` 都不一定在默认 `PATH` 中。每个新终端都要显式导出：

```bash
export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"
export ANDROID_HOME="$HOME/.local/share/erhema/android-sdk"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$HOME/.local/bin:$PATH"
```

验证：

```bash
java -version          # 应显示 17.0.21.1
adb version            # 应显示 1.0.41 / 37.0.3
sdkmanager --list_installed | grep -E 'platforms;android-36|build-tools;36.0.0'
./gradlew --version    # Gradle 8.11.1
```

## 2. 从零在新机器恢复

以下以 macOS + zsh 为例；Windows 见第 6 节差异说明。

### 2.1 安装 JDK 17

方式 A：Homebrew

```bash
brew install --cask temurin@17
/usr/libexec/java_home -V
export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
```

方式 B：Adoptium 手动安装

1. 从 <https://adoptium.net/temurin/releases/?version=17> 下载 macOS x64/arm64 的 JDK 17。
2. 解压到 `~/.local/share/erhema/`，例如 `jdk-17.0.21.1+2`。
3. `export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"`。

本项目锁定 JDK 17；不要用 JDK 21/24 直接构建，AGP 8.10.1 虽支持更高版本，但当前 CI 与本地验证基线是 17。

### 2.2 安装 Android SDK

1. 下载 Android command-line tools：<https://developer.android.com/studio#command-line-tools-only>。
2. 解压到 `~/.local/share/erhema/android-sdk/cmdline-tools/latest`（注意目录结构必须是 `cmdline-tools/latest/bin/sdkmanager`）。
3. 接受许可并安装组件：

```bash
export ANDROID_HOME="$HOME/.local/share/erhema/android-sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"

yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0"
```

4. 确认：

```bash
sdkmanager --list_installed
ls "$ANDROID_HOME/platforms/android-36"
ls "$ANDROID_HOME/build-tools/36.0.0/apksigner"
```

### 2.3 配置 SDK 路径

在仓库根目录创建 `local.properties`（**已被 `.gitignore` 忽略，绝不能提交**）：

```properties
sdk.dir=/Users/<你的用户名>/.local/share/erhema/android-sdk
```

也可以不创建，改用 `ANDROID_HOME` 环境变量；两者都存在时 `local.properties` 优先。

### 2.4 获取代码并验证

```bash
git clone https://github.com/iYaoyaoo/bible_tjc_org.git
cd bible_tjc_org
chmod +x gradlew
./gradlew --version
./gradlew :app:assembleDebug -PversionName="0.2.3-local" -PversionCode=203
```

产物：

```text
app/build/outputs/apk/debug/app-debug.apk
```

### 2.5 安装到真机/模拟器

```bash
export PATH="$HOME/.local/share/erhema/android-sdk/platform-tools:$PATH"
adb devices
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

如果设备上已安装 release 版，debug 版签名不同，会报 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`。先卸载：

```bash
adb uninstall io.github.iyaoyaoo.erhema
```

## 3. 本地构建命令

### 3.1 Debug

```bash
export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"
export PATH="$JAVA_HOME/bin:$HOME/.local/share/erhema/android-sdk/platform-tools:$PATH"

./gradlew :app:assembleDebug \
  -PversionName="0.2.3-local" \
  -PversionCode=203
```

- 不混淆、不裁剪资源。
- 开启 WebView 调试（`BuildConfig.DEBUG`），可用 `chrome://inspect` 调试。
- 不传版本参数时默认 `versionName=0.1.0`、`versionCode=1`。

### 3.2 签名 Release

签名材料**不在仓库**。默认位置：

```text
~/.local/share/erhema/keys/erhema-release.keystore
~/.local/share/erhema/keys/keystore-password.txt
```

构建前导出四个环境变量（下面命令不会打印密码）：

```bash
export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"
export PATH="$JAVA_HOME/bin:$HOME/.local/share/erhema/android-sdk/build-tools/36.0.0:$PATH"

export ANDROID_KEYSTORE_PATH="$HOME/.local/share/erhema/keys/erhema-release.keystore"
export ANDROID_KEYSTORE_PASSWORD="$(cat "$HOME/.local/share/erhema/keys/keystore-password.txt")"
export ANDROID_KEY_ALIAS="erhema"
export ANDROID_KEY_PASSWORD="$ANDROID_KEYSTORE_PASSWORD"

./gradlew :app:assembleRelease :app:bundleRelease \
  -PversionName="0.2.3" \
  -PversionCode=203
```

产物：

```text
app/build/outputs/apk/release/app-release.apk
app/build/outputs/bundle/release/app-release.aab
app/build/outputs/mapping/release/mapping.txt
```

校验签名：

```bash
"$HOME/.local/share/erhema/android-sdk/build-tools/36.0.0/apksigner" \
  verify --print-certs app/build/outputs/apk/release/app-release.apk
```

预期输出包含 `Signer #1 certificate DN` 与 `Verified using v1/v2/v3 scheme: true`。

**重要**：如果四个环境变量不齐，Gradle 不会快速失败，而是产出**未签名**的 `app-release-unsigned.apk`。发版前必须确认文件名是 `app-release.apk` 且 `apksigner verify` 通过。

### 3.3 常用变体

```bash
./gradlew :app:assembleDebug --stacktrace --info   # 完整日志
./gradlew :app:lintDebug                            # 本地 lint
./gradlew :app:clean                                # 清理
./gradlew :app:assembleRelease -PversionName=0.2.3 -PversionCode=203
```

### 3.4 Android Studio（可选）

- 用 Android Studio 打开仓库根目录，等待 Gradle Sync。
- Gradle JDK 选 17（Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK）。
- SDK 路径与 `local.properties` 保持一致。
- 不要提交 `.idea/`、`local.properties`、`app/build/`。

## 4. 构建产物与校验

| 产物 | 路径 | 说明 |
|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | debug 签名，不能与 release 互相覆盖 |
| Release APK | `app/build/outputs/apk/release/app-release.apk` | release keystore 签名，约 590 KB |
| Release AAB | `app/build/outputs/bundle/release/app-release.aab` | 仅附加产物，不能直接安装 |
| Mapping | `app/build/outputs/mapping/release/mapping.txt` | R8 混淆映射，崩溃定位用 |
| SHA256 | CI 生成 `SHA256SUMS.txt` | 校验下载完整性 |

本地校验 APK 元信息：

```bash
"$HOME/.local/share/erhema/android-sdk/cmdline-tools/latest/bin/apkanalyzer" \
  manifest application-id app/build/outputs/apk/release/app-release.apk

"$HOME/.local/share/erhema/android-sdk/cmdline-tools/latest/bin/apkanalyzer" \
  manifest version-name app/build/outputs/apk/release/app-release.apk
```

## 5. 常见构建失败排查

| 现象 | 原因 | 处理 |
|---|---|---|
| `Unable to locate a Java Runtime` / `JAVA_HOME is not set` | 未导出 JDK 17 | `export JAVA_HOME=.../Contents/Home`，再验证 `java -version` |
| `SDK location not found` | 没有 `local.properties` 或 `ANDROID_HOME` | 创建 `local.properties` 的 `sdk.dir`，或导出 `ANDROID_HOME` |
| `license not accepted` / `Failed to install ...` | SDK 许可未接受 | `yes \| sdkmanager --licenses` |
| `Unsupported class file major version` / AGP JDK 报错 | 用了 JDK 21/24 | 切到 JDK 17；`./gradlew --version` 确认 JVM |
| `Could not resolve com.android.tools.build:gradle` | 网络/代理/仓库不可达 | 检查网络；仓库只应使用 `google()`/`mavenCentral()`；不要加不明镜像 |
| `Plugin [id: 'com.android.application'] was not found` | 首次下载失败或缓存损坏 | 重试；必要时删除 `~/.gradle/caches` 后重来 |
| `versionCode` 相关错误 | `minor/patch > 99` 或超过 Android 上限 | 按 `X*10000+Y*100+Z` 生成，minor/patch ≤ 99 |
| `app-release-unsigned.apk` | 四个签名环境变量不齐 | 配齐 `ANDROID_KEYSTORE_PATH/PASSWORD`、`ANDROID_KEY_ALIAS/KEY_PASSWORD` |
| `apksigner: command not found` | 未把 build-tools 加入 PATH | 用绝对路径 `$ANDROID_HOME/build-tools/36.0.0/apksigner` |
| `INSTALL_FAILED_UPDATE_INCOMPATIBLE` | debug/release 或不同 keystore 签名冲突 | `adb uninstall io.github.iyaoyaoo.erhema` 后重装；不要卸载正式用户设备上的 release，除非确认 |
| `INSTALL_FAILED_VERSION_DOWNGRADE` | 新 APK `versionCode` 小于已安装版本 | 提高 `versionCode` |
| Gradle daemon OOM | `-Xmx2048m` 不够或机器内存紧张 | 关闭其他进程；必要时临时调大 `org.gradle.jvmargs`，不要提交 |
| `./gradlew: Permission denied` | 可执行位丢失 | `chmod +x gradlew` |
| WebView 白屏/无法调试 | release 关闭调试；或站点 429 | debug 包用 `chrome://inspect`；429 用浏览器出口 |
| `Unsupported class file` 但 JDK 正确 | Gradle daemon 用了旧 JVM | `./gradlew --stop` 后重试 |

## 6. 环境差异注意点

### macOS vs Windows

| 项目 | macOS | Windows |
|---|---|---|
| 构建命令 | `./gradlew` | `gradlew.bat` |
| JDK 路径 | `.../Contents/Home` | `C:\Program Files\Eclipse Adoptium\jdk-17...` |
| SDK 路径 | `~/Library/Android/sdk` 或自定义 | `%LOCALAPPDATA%\Android\Sdk` |
| 环境变量 | `export` | `set` / `setx` |
| 路径分隔 | `/` | `\`（`local.properties` 中需转义 `\\`） |
| 可执行位 | 需要 `chmod +x gradlew` | 不需要 |
| gh 路径 | `~/.local/bin/gh` | `where gh` |

Windows 的 `local.properties` 示例：

```properties
sdk.dir=C\:\\Users\\<用户名>\\AppData\\Local\\Android\\Sdk
```

### 其他

- CI 使用 Ubuntu + Temurin 17 + `platforms;android-36` + `build-tools;36.0.0`；本地版本应保持一致。
- 不要把 `local.properties`、keystore、密码文件放进仓库；提交前跑 `git status`。
- 若 `local.properties` 曾被误提交：`git rm --cached local.properties`，确认 `.gitignore` 生效后再提交。
