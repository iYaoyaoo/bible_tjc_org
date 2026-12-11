# eRhema（非官方 Android 封装）

把 <https://bible.tjc.org/> 封装成最小可用的 Android WebView 壳，由 GitHub Actions 构建，通过 GitHub Releases 分发 APK。

> **非官方项目**：与真耶稣教会及其相关机构无隶属关系。站点内容、名称与商标归其权利人所有。本仓库默认私有，仅用于自用/内部验证；不要把它冒充官方应用分发或上架应用商店。

## 当前版本

| 项目 | 值 |
|---|---|
| 最新版本 | **0.2.4**（versionCode `204`，tag `v0.2.4`） |
| Release | <https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.4> |
| 产物 | `app-release.apk`（约 0.58 MB）、`app-release.aab`、`SHA256SUMS.txt` |
| 包名 | `io.github.iyaoyaoo.erhema` |
| 最低系统 | Android 8.0（API 26） |
| 编译/目标 SDK | 36 / 36 |

Release 页面需要仓库访问权限；没有权限时先按[交接清单](docs/handover.md)向维护者申请。

逐提交的完整变更、发版产物与验证记录见[项目日志](docs/changelog.md)。

## 功能清单

- **站点加载**：冷启动加载 `https://bible.tjc.org/home?lang=zhs`，单 Activity + 单主 WebView。
- **导航**：系统返回键优先关闭弹窗，其次 `canGoBack()`，最后双击退出；保留 WebView 前进/后退历史，不注入路由。
- **外链**：`bible.tjc.org` 与 Google 登录相关域名留在 WebView；其他 http/https 外链用 Custom Tabs 打开；`mailto:`/`tel:` 等交给系统。
- **弹窗**：支持 `window.open` / `target="_blank"`，站内弹窗用第二个 WebView 以全屏 Dialog 承载。
- **下载**：http/https 走系统 `DownloadManager`，携带 Cookie 与当前 UA；Android 13+ 申请下载通知权限。
- **上传**：`onShowFileChooser` + SAF 多选文件，不申请存储权限。
- **错误页与 429**：主框架加载失败显示本地错误页（重试 / 用浏览器打开）；429/403 给出明确浏览器出口；5xx 显示错误页。
- **edge-to-edge 与安全区**：WebView 铺满窗口，按系统栏与刘海 insets 留白；注入脚本把站点自身的顶部安全区偏移归零，避免重复计算。
- **站点工具条贴顶**：修正 `header.appbar` 悬浮/透底；header 改为不透明背景并关闭 `backdrop-filter`。
- **品牌字样隐藏**：隐藏站点内的 `tjc.org`/`truejesus` 链接与“真耶稣教会”等品牌文字；保留 `bible.tjc.org` 站内链接、联系邮箱（`mailto:`）和非品牌正文。
- **右侧快捷菜单**：页面右侧 22×44dp 半透明把手，含 UA 设置、浏览器、刷新、繁转简、分享、关于；颜色随页面明暗变化。
- **回到顶部**：页面滚动超过 400px 时淡入，回落到 280px 以下隐藏；点击平滑回顶，带 800ms 兜底逻辑。
- **繁转简**：默认开启，按 OpenCC 字表逐字转换（2,971 对；两行各 8,913 字节），跳过输入框、代码块、可编辑区域和 URL；可随时关闭。
- **UA 设置**：默认（WebView）/ 桌面版 Chrome 预设 / 自定义；持久化，应用后重载，非法输入拒绝，空值回退默认。
- **主题与状态栏**：读取页面 `body` 背景色亮度，切换状态栏/导航栏图标明暗；跟随站点主题变化。
- **分享 / 关于 / 桌面快捷方式**：分享当前 URL；关于页显示版本与非官方声明；长按桌面图标提供 UA、浏览器、刷新、分享、关于五个静态快捷方式。

更细的行为、原因与验收口径见[需求文档](docs/requirements.md)。

## 5 分钟快速开始

### 环境要求

- macOS（当前维护环境）或 Windows/Linux
- JDK 17（当前使用 Temurin 17.0.21.1）
- Android SDK Platform 36、Build-Tools 36.0.0
- Gradle 使用仓库自带 Wrapper 8.11.1，无需全局安装
- AGP 8.10.1、Kotlin 2.1.21（版本已锁定）

当前这台机器的路径：

```text
JDK:        ~/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home
Android SDK ~/.local/share/erhema/android-sdk
gh:         ~/.local/bin/gh
```

注意：`java`/`adb` 默认不在 `PATH` 中，需要显式导出。

### 构建 Debug APK

```bash
cd /path/to/bible_tjc_org        # 当前机器：/Users/ctpro/Downloads/bible_tjc_org

export JAVA_HOME="$HOME/.local/share/erhema/jdk-17.0.21.1+2/Contents/Home"
export PATH="$JAVA_HOME/bin:$HOME/.local/share/erhema/android-sdk/platform-tools:$PATH"

./gradlew :app:assembleDebug \
  -PversionName="0.2.4-local" \
  -PversionCode=204
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。

不传 `-PversionName` / `-PversionCode` 时使用默认值 `0.1.0` / `1`；本地连续安装升级时请保证 `versionCode` 递增。

### 从 GitHub Actions 获取构建

推送到 `main` 或提 PR 会自动构建 debug APK，在对应 workflow run 的 Artifacts 中下载 `android-debug-<run_id>`。

## 协作与文档同步

所有维护者与自动化会话必须遵守[协作与文档同步规范](AGENTS.md)：

- 代码、配置、构建、CI 或行为改动，必须在同一次提交中同步更新相关文档与[项目日志](docs/changelog.md)。
- 文档以当前仓库事实为准；发现过时内容直接修正或覆盖，不在末尾追加造成新旧说法并存。
- 发版按[发版与 CI](docs/release-ci.md)执行，发版后在项目日志补记 CI、Release、SHA256 与验证结果。

## 文档索引

| 文档 | 内容 | 适合谁 |
|---|---|---|
| [协作与文档同步规范](AGENTS.md) | 改动即同步文档与日志；过时内容就地修正；发版与验证要求 | 所有人/所有会话 |
| [需求文档](docs/requirements.md) | 目标、场景、逐条功能需求与原因、不做清单、验收标准 | 产品/接手开发 |
| [架构与实现](docs/architecture.md) | 单 Activity + WebView 结构、类职责、注入脚本分段、JS 桥、持久化键、技术约束 | 开发 |
| [开发环境与构建](docs/development.md) | 当前环境、从零恢复、debug/release 构建、常见故障排查 | 新接手开发 |
| [发版与 CI](docs/release-ci.md) | workflow、版本映射、四个 Secrets、keystore 备份、tag 发版、回滚、签名冲突 | 维护者/发版人 |
| [进度与路线图](docs/progress.md) | 按版本/提交列出已完成、当前状态、已知问题、待修正、iOS 计划与待实测项 | 所有人 |
| [项目日志](docs/changelog.md) | 逐提交/逐版本记录全部变更、发版产物、验证结果与日志维护约定 | 所有人/维护者 |
| [交接清单](docs/handover.md) | 第一天动作、需要索取的凭据、自检步骤、环境差异 | 接手人 |
| [决策记录（ADR）](docs/adr.md) | 为什么不用 TWA/Capacitor/Flutter、为什么侧载、为什么隐藏品牌、UA 与繁转简的取舍 | 评审/后来者 |
| [Android 方案规划稿](docs/plan.md) | 2026-12-09 的 v0.2 规划；**历史文档**，与实现不一致处见进度文档 | 历史参考 |
| [iOS 移植规划](docs/ios-plan.md) | Swift + UIKit + WKWebView 路线、分发、CI、风险与 Spike 清单 | iOS 开发者 |

## 目录结构

```text
bible_tjc_org/
├── README.md                     # 入口页（本文件）
├── AGENTS.md                     # 协作与文档同步规范
├── docs/                         # 文档
│   ├── requirements.md
│   ├── architecture.md
│   ├── development.md
│   ├── release-ci.md
│   ├── progress.md
│   ├── changelog.md              # 项目日志：逐提交/逐版本变更与验证
│   ├── handover.md
│   ├── adr.md
│   ├── plan.md                   # Android 历史规划稿
│   └── ios-plan.md               # iOS 规划稿
├── app/
│   ├── build.gradle.kts          # 版本注入、签名、R8
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/io/github/iyaoyaoo/erhema/
│       │   ├── MainActivity.kt   # WebView、注入脚本、导航、下载、弹窗、桥
│       │   ├── AppPrefs.kt       # UA/繁转简持久化与校验
│       │   └── SettingsDialog.kt # UA 设置对话框
│       ├── assets/
│       │   ├── error.html        # 本地错误页
│       │   └── t2s.txt           # 繁转简字表（两行等长）
│       └── res/                  # 布局、菜单、快捷方式、主题、字符串
├── .github/workflows/android.yml # debug 与 tag release 流水线
├── gradle/wrapper/               # Gradle 8.11.1 Wrapper
├── build.gradle.kts              # AGP 8.10.1 / Kotlin 2.1.21
├── settings.gradle.kts
└── gradlew / gradlew.bat
```

## 许可与免责声明

- 本仓库**没有附带开源许可证**。未经维护者书面许可，不得复制、再分发或用于商业用途。
- 本项目只是第三方 WebView 壳，不拥有站点内容、圣经文本、音频、商标或图标；相关权利归原权利人。
- 不使用官方包名 `org.tjc.erhema`，不上架 Google Play 或国内应用商店，不公开分发。
- 站点由第三方托管（Vercel），可能启用人机校验、登录限制或随时改版；本项目不承诺永久兼容、登录可用或离线可用。
- 使用本应用产生的任何账号、数据、版权或合规风险由使用者自行承担。
