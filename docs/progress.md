# 进度与路线图

> 当前基线：`main`（`v0.2.4` 发版：项目日志、文档同步规范、`page-fix.js` 抽取 + 文档一致性），最后核对 2026-12-11
>
> 关联文档：[项目日志](./changelog.md) · [需求文档](./requirements.md) · [架构与实现](./architecture.md) · [发版与 CI](./release-ci.md) · [iOS 规划](./ios-plan.md)

## 1. 当前状态

| 项目 | 状态 |
|---|---|
| Android 版本 | `0.2.4`（versionCode `204`） |
| 最新 tag | `v0.2.4` → 本次发版提交（hash 发版后补记） |
| 最新 Release | `eRhema 0.2.4`，含 `app-release.apk`（约 590 KB）、`app-release.aab`（约 1.0 MB）、`SHA256SUMS.txt` |
| CI | `v0.2.4` 发版中，结果见 Actions；此前 `main` debug 与 tag release 均通过（2026-12-11） |
| 本地构建 | 2026-12-11 实测：v0.2.4 debug 14s、signed release 34s，`apksigner verify` 通过 |
| 已发布版本 | `v0.2.1`、`v0.2.2`、`v0.2.3`、`v0.2.4` |
| 代码规模 | `MainActivity.kt` 约 720 行；`assets/page-fix.js` 274 行；3 个 Kotlin 文件；无测试代码 |
| 分发 | GitHub Releases（私有），侧载；不上架商店 |

## 2. 已完成（按版本与提交）

### 2.1 时间线

| 版本/tag | 提交 | 内容 |
|---|---|---|
| 初始化 | `3daea87` | 初始化仓库与 README |
| v0.1.0（未单独打 tag） | `55cf402` | 最小 WebView 壳：单 Activity、WebView 配置、返回、外链、弹窗、下载、上传、错误页、主题桥、UA 设置、GitHub Actions debug/release |
| — | `aec4ee0` | 去掉原生 Toolbar；WebView 铺满；状态栏/导航栏透明；insets 安全区；站点 appbar 背景修复；主题桥 |
| — | `cbb629c` | 站点 appbar 贴顶；右侧边缘快捷菜单；注入 CSS；CSP 之前的 `<style>` 方案 |
| **v0.2.1** | `b9e8686` | appbar 修复增加内联样式兜底，降低 CSP 拦截 `<style>` 的影响 |
| **v0.2.2** | `8b35aeb` | 隐藏站点与关于页中的教会品牌字样；保留站内链接、邮箱与正文 |
| — | `15591b3` | 淡入淡出的回到顶部按钮；`ErhemaScroll` 桥；滚动监听 |
| — | `3fcf050` | OpenCC 字表繁转简；默认开启；开关；输入/代码/URL 跳过 |
| **v0.2.3** | `a64afee` | 移除按 `lang` 判断简体的前置条件，改为按实际字符转换，修复“声明简体但正文繁体”页面不转换 |
| — | `8bf3f7d` | 整理 v0.2.3 交接文档：重写 README，新增需求/架构/开发/发版/进度/交接/ADR/iOS 规划，补充 `.gitignore` |
| — | `5a02262` | 修复脚本外置为 `assets/page-fix.js`；文档一致性；字表计数统一为 2,971 对 |
| **v0.2.4** | 本次文档提交 | 新增项目日志与文档同步规范；README/进度/交接/发版文档一致性；tag 发版 |

> 逐提交明细、发版产物与验证证据见[项目日志](./changelog.md)。
> `v0.2.3` 包含 `15591b3`、`3fcf050`、`a64afee` 三个提交。`v0.2.1` 包含 `aec4ee0`、`cbb629c`、`b9e8686`。`v0.2.4` 包含 `8bf3f7d`、`5a02262` 与本次文档提交。

### 2.2 功能完成度

| 能力 | 状态 | 备注 |
|---|---|---|
| 站点加载/单 WebView | 完成 | `home?lang=zhs` |
| 返回/导航 | 完成 | 弹窗 → 历史 → 双击退出 |
| 外链/Custom Tabs | 完成 | 站内 + Google 登录域名保留 |
| `window.open` 弹窗 | 完成 | 第二个 WebView + Dialog；不注入修复脚本 |
| 下载 | 完成 | http/https；blob 不支持 |
| 上传 | 完成 | SAF 多选 `*/*` |
| 错误页/429 | 完成 | 429/403 Toast；错误页浏览器出口 |
| edge-to-edge/安全区 | 完成 | 原生 insets + 站点顶部归零 |
| 工具条贴顶/header 不透明 | 完成 | 注入 CSS + 内联兜底 |
| 品牌隐藏 | 完成 | DOM 文本 + 链接；best-effort |
| 右侧快捷菜单 | 完成 | 6 项 |
| 回到顶部 | 完成 | 280/400 滞回 + 平滑滚动兜底 |
| 繁转简 | 完成 | 2,971 对（两行各 8,913 字节）；默认开；可关 |
| UA 设置 | 完成 | 默认/桌面 Chrome/自定义；持久化 |
| 主题/状态栏 | 完成 | 页面背景色驱动 |
| 分享/关于/桌面快捷方式 | 完成 | 5 个静态快捷方式 |
| CI/签名/Release | 完成 | tag 驱动；APK+AAB+SHA256 |
| iOS | 未开始 | 仅有规划 [ios-plan.md](./ios-plan.md) |
| 自动化测试 | 未开始 | 目前只有构建验证 |

## 3. 已知问题与限制

### 3.1 站点/运行时

- **Google 登录 best-effort**：WebView 可能被 Google 以 `disallowed_useragent` 拒绝；Custom Tabs 登录态不回传 WebView。登录不是硬验收；失败时用浏览器，App 内可能仍未登录。
- **Vercel 429**：`curl` 等非 JS 客户端访问 `/`、`/home`、`/read`、`/credits`、`/privacy`、`manifest.webmanifest` 等常返回 429 + `x-vercel-mitigated: challenge`。真实 WebView 是否通过需真机验证；当前只做提示与浏览器出口，不自动重试、不轮换 UA。
- **站点不受控**：路由、DOM、CSP、登录、资源域名随时可能变化；注入脚本可能因改版失效。
- **Service Worker/离线**：站点有 SW，但“离线语言套件/有声圣经”在 WebView 内能否完成未验证；不承诺离线。
- **CSP**：注入的 `<style>` 可能被 `style-src` 拦截；当前用元素内联样式兜底，但不保证所有样式生效。
- **WebView 差异**：不同厂商/版本对 `backdrop-filter`、`env(safe-area-inset-*)`、Service Worker 支持不同；未强制最低 WebView 版本。
- **音频**：只支持前台播放；切后台可能暂停；不做后台播放/锁屏控制。

### 3.2 实现层

- **繁转简词组特例覆盖有限**：`PRE`/`POST` 约 70 条，主要覆盖“著/着”“藉/借”“瞭解/了解”“鍊/链”“干/乾”等；上下文歧义、专有名词、人名仍可能误转。字表只覆盖 BMP，扩展区汉字不处理。
- **`zh-rTW` 回退英文**：`resourceConfigurations` 包含 `zh-rTW`，但仓库没有 `values-zh-rTW/strings.xml`；繁体中文系统会回退默认 `values`（英文）。简体中文有 `values-zh-rCN`。
- **blob 下载不支持**：`DownloadListener` 对 `blob:`/`data:` 只能提示并用浏览器打开；站点导出 Word/Google Docs/图片的某些路径可能依赖 blob。
- **品牌隐藏只覆盖 DOM 文本与链接**：不处理图片/Logo、`<title>`、meta、Shadow DOM、Canvas、伪元素、属性值；站点改版可能失效。隐藏不改变商标/版权归属。
- **弹窗页不注入修复脚本**：`onCreateWindow` 创建的 WebView 没有 `onPageFinished` 注入，因此在弹窗中繁转简、品牌隐藏、回顶、主题同步不生效。
- **UA 切换是重载而非重建**：`applyUserAgent()` 设置 UA 后 `loadUrl(currentSiteUrl())`；Service Worker/缓存可能让部分资源仍用旧 UA，极端情况下需杀进程重启。
- **本地 release 签名不快速失败**：四个签名环境变量缺失时，`assembleRelease` 会产出 `app-release-unsigned.apk`；只有 CI 的 `apksigner verify` 会拦住。本地发版需人工确认。
- **JS 桥为 host 级校验**：`addJavascriptInterface` 注入所有 frame，原生只检查顶层 `webView.url` 的 host；第三方 iframe 理论上可调用桥。当前桥只做主题/滚动，影响面小。
- **下载文件名**：`URLUtil.guessFileName` 是猜测；服务端 `Content-Disposition` 异常时可能文件名不理想。
- **无自动化测试**：没有单元测试/仪器测试，回归依赖构建 + 真机手工验收。
- **分享只分享 URL**：不复制站点导出/图片/笔记能力。

### 3.3 文档与代码不一致（处理状态）

以下以代码与 git 历史为准；**不要为了迎合旧文档改功能代码**。

| # | 文档位置 | 原说法 | 代码事实 | 处理/状态 |
|---|---|---|---|---|
| 1 | [plan.md 3.1/3.3.7/3.3.8](./plan.md) | “不注入大段 JS”“不注入 CSS” | 注入 `assets/page-fix.js`（约 11.4KB）与最小 CSS；品牌隐藏/回顶/繁转简/主题 | **已解决（2026-12-11）**：脚本外置；plan 已标注历史规划 vs 实际 |
| 2 | [plan.md 3.3.8](./plan.md) | “不注册 `@JavascriptInterface`，用 `WebMessageListener`” | `addJavascriptInterface` + 顶层 host 校验（`ErhemaTheme`/`ErhemaScroll`） | **已标注**：plan 写明实际与 iframe 风险；后续敏感能力迁移 `addWebMessageListener` |
| 3 | [plan.md 3.4/4.4](./plan.md) | 签名缺失时 release 快速失败 | `signingConfigs.release` 条件创建；缺失时可能产出 unsigned APK | **已标注**：plan 写明实际；代码层 fail-fast 仍待办 |
| 4 | [plan.md 3.3.10](./plan.md) | UA 入口“主界面右上角菜单” | 右侧三点把手 + 桌面快捷方式；无原生 Toolbar | **已解决**：plan 已标注实际入口 |
| 5 | [plan.md 3.2](./plan.md) | 规划 `menu_main.xml` | 实际为 `menu_quick.xml`；`menu_main.xml` 未创建 | **已解决**：plan 结构说明已标注 |
| 6 | README / requirements / ios-plan / progress | “8,913 对” | `t2s.txt` 两行各 2,971 字符（2,971 对）；每行 8,913 **字节**，文件 17,828 字节 | **已解决（2026-12-11）**：全部改为 2,971 对，并注明 8,913 是每行字节数 |
| 7 | [ios-plan.md 5.4](./ios-plan.md) / progress | “`pageFixScript` 仍内联，未抽出” | 已抽为 `assets/page-fix.js`，运行时 `by lazy` 读取 | **已解决（2026-12-11）** |
| 8 | [plan.md 3.6](./plan.md) | 验收要求真机 429/登录 | 尚未附真机记录 | **待补**：不要写成已通过 |
| 9 | [plan.md 1.2](./plan.md) | 站点响应头/CSP/HSTS 未确认 | 仍未确认 | **待确认**：保持未确认 |

> 2026-12-11 更新：`page-fix.js` 已从 `MainActivity.kt` 外置到 `assets/`；plan.md 已标注历史规划与实际值；繁转简字表实际为 2,971 对（两行各 8,913 字节，文件 17,828 字节），此前“8,913 对/字符”的表述系混淆字节数与对数，已统一修正。

## 4. 待办与后续计划

### 4.1 Android 短期（建议 v0.3.x）

按优先级，不代表承诺：

1. **补 `values-zh-rTW/strings.xml`**：解决繁体系统回退英文；与 `resourceConfigurations` 对齐。
2. **签名 fail-fast**：在 `release` 构建时若签名环境变量缺失直接失败，避免本地误发 unsigned APK。
3. **弹窗注入**：给 `onCreateWindow` 的 WebView 加 `onPageFinished` 注入（繁转简/品牌/主题/回顶），并做 host 校验。
4. **JS 桥安全**：评估迁移到 `WebViewCompat.addWebMessageListener`，按 origin 白名单；至少对 iframe 做限制。
5. **繁转简质量**：补充高频词组特例；建立一组真实经文/页面回归样例；考虑按词/上下文而非纯字表。
6. **429/错误体验**：429 时提供更明确的“用浏览器打开”按钮/页面，而不只是 Toast；仍不自动绕过。
7. **下载增强**：blob 下载的 JS 桥方案（用户手势触发、大小限制、进度提示）；失败时明确提示。
8. **基础测试**：`AppPrefs.isValidUa` 单元测试；`page-fix.js` 关键函数的 JS 测试（可用 Node/JSDOM）；至少保证构建 + lint。
9. **品牌隐藏范围**：如确有需要，再处理 `<title>`/图片 alt/结构化数据；注意不要破坏正文。
10. **真机验证记录**：429、Google 登录、音频、下载、弹窗、安全区、主题矩阵，形成可复现记录。

### 4.2 iOS 移植（按 [ios-plan.md](./ios-plan.md)）

结论：**Swift + UIKit + 单 `UIViewController` + 单 `WKWebView`，iOS/iPadOS 15+；默认分发未签名 IPA + 用户自签（AltStore/Sideloadly），不上架 App Store。**

需要先做 Gate 0 真机 Spike，未通过不进入实现。必测项（摘自 iOS 规划附录 B）：

- [ ] iPhone（刘海/灵动岛）+ iPad 各一台，记录系统版本、设备型号。
- [ ] 冷启动加载 `/home?lang=zhs`：是否 Vercel 挑战、停留时长、最终是否进入；记录默认 UA。
- [ ] 429 时记录 UA、网络出口、Cookie，用 Safari 对照；不以改 UA 作为绕过。
- [ ] `navigator.userAgent` 默认值；`applicationNameForUserAgent` / `customUserAgent` 在默认/桌面/自定义下的效果。
- [ ] `navigator.serviceWorker` / `getRegistrations()`：无 App-Bound 与有 App-Bound 的差异。
- [ ] Google 登录：是否 `disallowed_useragent`、是否弹窗、Safari 登录后 App 内是否仍登录。
- [ ] 音频“聆听”：播放/暂停/切章/进度；切后台/锁屏/静音开关。
- [ ] 下载：http/https、blob、离线语言套件/有声圣经的真实机制；切后台是否暂停。
- [ ] 文件上传：是否有入口；`runOpenPanelWith` 是否触发；多选/取消。
- [ ] `window.open` / `target="_blank"`：站内弹窗、外域弹窗、Google Docs 导出。
- [ ] 外链：`tjc.org`、`Lockman.org`；`SFSafariViewController` 与 `UIApplication.open` 的差异；返回 App。
- [ ] 分享：App 菜单分享；站点 `navigator.share`/导出。
- [ ] 安全区：header 是否贴顶/悬浮/被状态栏遮挡；底部是否被 home indicator 挡住；iPad 分屏/旋转。
- [ ] 深色模式：站点主题、状态栏图标、`underPageBackgroundColor`；header/backdrop-filter。
- [ ] 字体排版：简体/繁体、长经文、系统字体放大、Google Fonts 不可达时回退。
- [ ] Web 进程崩溃/内存警告：是否自动恢复。
- [ ] 中国大陆网络：Vercel、Google 登录/Docs/Fonts、Apple 服务可达性。

实施顺序建议：

1. 真机 Spike（Gate 0）→ 记录结果，更新风险表。
2. Xcode 工程骨架：单 VC + WKWebView + 设置页 + `Prefs`。
3. 复用 `t2s.txt` 与 `page-fix.js`（用开关控制 top-fix/header-fix）。
4. `WKScriptMessageHandler` 适配 `ErhemaTheme`/`ErhemaScroll`；host 校验。
5. GitHub Actions `macos-15` 构建未签名 IPA；tag 发 Release；签名可选。
6. 两台真机侧载验收；再评估是否值得做签名流水线。

### 4.3 长期不做

- App Store/TestFlight 正式分发、企业签名、ICP 备案。
- 原生账号/OAuth、笔记同步、支付、推送、TTS、后台播放、离线全量圣经。
- 镜像/抓取站点内容、绕过 Vercel、伪造/轮换 UA。
- 与官方包名/图标/名称合并或冒充官方。

## 5. 版本记录模板

下次发版时复制：

```text
版本：vX.Y.Z（versionCode XXX）
提交：<commit>
日期：YYYY-MM-DD
变更：
- 
已知问题：
- 
验证：
- [ ] 本地 debug
- [ ] 本地 signed release + apksigner
- [ ] CI debug
- [ ] CI release
- [ ] 真机安装/核心路径
```

发版后同步：更新 README“当前版本”、本文件当前状态，并把[项目日志](./changelog.md)的“未发布”条目移入对应版本段。
