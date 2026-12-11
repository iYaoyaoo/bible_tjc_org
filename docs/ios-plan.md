# eRhema（bible.tjc.org）iOS/iPadOS 全功能移植规划

> 文档版本：v0.1（规划稿）  
> 日期：2026-12-09（Asia/Shanghai）  
> 状态：**仅规划，不实现**。本文不创建 Xcode 工程、不写实现代码、不修改 Android 代码、不 commit、不 push。  
> 目标仓库：`https://github.com/iYaoyaoo/bible_tjc_org`（private）  
> 关联文档：[docs/plan.md](./plan.md)（Android 方案）、[README](../README.md)、[架构与实现](./architecture.md)、[进度与路线图](./progress.md)（当前 Android 实现基线）  
> 目标产物：GitHub Actions 在 macOS runner 上构建的 iOS 产物（默认为**未签名 IPA**），通过 GitHub Releases 发布；签名由用户本地完成，或由可选的 Secrets 签名流水线完成。

---

## 0. 结论先行

### 0.1 一句话结论

**用 Swift + UIKit 写一个单 `UIViewController` + 单 `WKWebView` 的最小原生壳；不引入 Flutter/Capacitor/React Native；v1 只做“能稳定打开站点 + 阅读/搜索/音频 + 系统集成”，先真机 Spike，再谈分发；分发默认走 GitHub Releases 的未签名 IPA + 用户自签（AltStore/Sideloadly），不把 App Store 作为目标。**

### 0.2 推荐路线

| 维度 | 推荐 |
|---|---|
| 技术栈 | Swift 5.x + UIKit（程序化 UI，不用 Storyboard）；单个 `WebViewController` + 单个主 `WKWebView`；设置页用一个轻量 `UIViewController` 或 `UIAlertController` |
| 跨端框架 | 不用。与 Android 方案一致：壳层只做 WebView 配置、系统集成、CI |
| 最低系统 | iOS/iPadOS 15.0+（`WKDownload` 需 14.5+；`UIMenu` 需 14+；`underPageBackgroundColor` 需 15+）；真机覆盖 iOS 17/18/26 |
| 设备 | iPhone + iPad（`TARGETED_DEVICE_FAMILY = 1,2`）；v1 不做多窗口 Scene，但保留 iPad 分屏/旋转适配 |
| 分发 | **首选：GitHub Releases 未签名 IPA + 用户自签**；次选：作者本人/小范围付费 ad-hoc；不建议 App Store/TestFlight |
| CI | GitHub Actions `macos-15`（固定 Xcode 版本）；tag 触发 Release；未签名 IPA 为默认产物；签名走本地或 Secrets |
| JS 复用 | 与 Android 共用同一份 `t2s.txt` 与 `page-fix.js`；iOS 只加一层 `window.ErhemaTheme/ErhemaScroll` → `webkit.messageHandlers` 适配层 |
| 站点改造 | 不改站点、不镜像、不绕过 Vercel、不把 UA 修改当绕过手段 |

### 0.3 三条最关键结论

1. **推荐分发路线：未签名 IPA + 用户自行签名（AltStore/Sideloadly），而不是 App Store。**  
   原因：本项目是非官方封装，站点有官方 Android 应用、品牌/内容属于第三方；纯 WebView 壳在 App Store 极可能触发 4.2（最低功能）与 5.2（知识产权）拒审；中国大陆区上架还涉及 ICP 备案。未签名 IPA 没有审核、没有证书入库、与 Android 的“私有/自用”定位一致。代价是免费签名 7 天过期、每设备最多 3 个免费签名 App、需要电脑上的 AltServer/Sideloadly 续签。

2. **最可能的阻碍 A：App Store 审核与知识产权。**  
   如果坚持上架，纯 WebView 包站点的形态会被 4.2 判定为“repackaged website”；加载第三方站点、使用其名称/内容/商标会触发 5.2.1/5.2.2；站点已有官方 Android 应用（iOS 官方应用待复核）会加重混淆风险。隐藏“真耶稣教会”字样只能改善壳内视觉，**不能替代授权**。中国大陆区还需 ICP 备案号。

3. **最可能的阻碍 B：Google 登录在 WKWebView 中基本不可用。**  
   Google 官方明确说明：在 WKWebView 中打开 OAuth 授权端点会出现 `disallowed_useragent`，应改用 Google Sign-In/AppAuth 或系统浏览器；而 `SFSafariViewController`/`ASWebAuthenticationSession` 的 Cookie 不与 WKWebView 共享。结果是：即使浏览器里登录成功，壳内页面仍可能未登录。**v1 不应把“登录后的笔记/书签同步”作为硬验收**。

> 另一个高不确定性但不是“必然阻碍”的点：**Vercel 429 人机校验在 WKWebView 中的表现**。WKWebView 的默认 UA 接近 Safari，理论上比 Android WebView 更容易通过，但挑战脚本会做指纹检查，必须在真机 Spike 中验证；失败时用 Safari 兜底，不伪装/轮换 UA。

### 0.4 v1 必须做（范围冻结）

- 冷启动加载 `https://bible.tjc.org/home?lang=zhs`（base URL 可配置）。
- 单 `WebViewController` + 单主 `WKWebView`；支持页面内前进/后退、刷新。
- 返回：左边缘滑动返回 + 可见的返回按钮（二选一或并存，按站点手势冲突实测决定）；不做“双击退出”。
- 外链：站内留在 WKWebView；站外用 `SFSafariViewController`（优先）或 `UIApplication.open`；`mailto:`/`tel:` 交给系统。
- `window.open` / `target="_blank"`：站内弹窗用第二个 `WKWebView` 模态承载；外域直接开 `SFSafariViewController`。
- 下载：`WKDownload` + “存储到文件/分享”；`blob:` 不支持时明确提示“用浏览器打开”，不假装成功。
- 文件选择器：`WKUIDelegate.runOpenPanelWith` + `UIDocumentPickerViewController`；不申请相册/存储权限，除非实测站点确实需要拍照上传。
- 错误页/无网/429/403：本地错误页 + “重试 / 用 Safari 打开”；不无限自动重试。
- 安全区、刘海、home indicator：全屏 WKWebView；覆盖按钮放在 `safeAreaLayoutGuide` 内；不重复计算 `env(safe-area-inset-top)`。
- 深色/浅色：跟随系统与站点 `prefers-color-scheme`；状态栏图标颜色随页面背景更新；不强制算法反色。
- 右侧半透明快捷菜单：UA 设置、浏览器、刷新、繁转简开关、分享、关于。
- 回到顶部按钮：复用 Android 的滚动监听与回顶脚本。
- 应用层繁转简：复用 `t2s.txt` 与转换脚本；默认开启；跳过输入框/代码块。
- 品牌隐藏与顶部工具条修复：复用 Android 注入脚本；**但 iOS 的 safe-area/backdrop-filter 处理要重新实测，不能照搬**。
- 设置持久化：UA 模式/自定义 UA/繁转简开关存 `UserDefaults`。
- 版本号：tag `vX.Y.Z` → `CFBundleShortVersionString=X.Y.Z`，`CFBundleVersion` 单调递增。
- GitHub Actions：PR/main 构建未签名 IPA artifact；tag 构建未签名 IPA 并创建 Release；签名可选。
- 关于页：非官方声明、站点地址、版本号、原作者说明。

### 0.5 v1 明确不做

- 不上架 App Store、不走 TestFlight 作为正式分发、不申请企业账号。
- 不实现原生账号体系、OAuth、笔记/书签同步、支付、推送、TTS。
- 不承诺后台播放/锁屏播放；不接 `MPNowPlayingInfoCenter`。
- 不承诺离线全量圣经；不把 Service Worker/离线作为 v1 硬验收。
- 不镜像/抓取/改写站点内容；不注入大段业务 JS；不绕过 Vercel 挑战。
- 不默认伪装/伪造 UA；不把 UA 修改作为绕过校验或登录的手段。
- 不引入 Flutter/Capacitor/Cordova/React Native；不引入第三方网络库/数据库/DI 框架。
- 不实现 Android 的 `DownloadManager` 通知、`POST_NOTIFICATIONS`、`CookieManager.flush`、`textZoom`、`WebViewAssetLoader` 等等价物（iOS 不需要或换实现）。
- 不做 https 深链/Universal Links（无站点 `apple-app-site-association` 控制权）。

### 0.6 v1 验收的最小闭环

1. 真机 iPhone（有刘海）+ iPad 各一台，能打开站点；若 429，能明确跳到 Safari 阅读。
2. 阅读、搜索、音频“聆听”可用；外链不把用户困在壳里；返回手势/按钮符合预期。
3. 繁转简、品牌隐藏、回顶、快捷菜单、UA 设置可用且重启后保持。
4. CI 能产出未签名 IPA；用 AltStore/Sideloadly 在至少两台设备上安装成功；版本号与 tag 一致。
5. 仓库无证书、描述文件、密码、Token；失败日志可下载、可定位。

---

## 1. 事实基线

### 1.1 Android 已实现功能盘点（移植基线）

| # | 功能 | Android 实现位置 | 关键行为 | iOS 移植关注点 |
|---|---|---|---|---|
| 1 | 加载站点 | `MainActivity.kt` `homeUrl` | `https://bible.tjc.org/home?lang=zhs` | 同一 URL；注意 429 挑战 |
| 2 | 单 Activity + 单 WebView | `MainActivity.kt` | 无 Compose/框架 | 单 VC + 单 WKWebView |
| 3 | 返回键 | `handleBack()` | 弹窗 → `canGoBack` → 双击退出 | iOS 无硬件返回；改边缘手势/按钮；不双击退出 |
| 4 | 外链 | `handleUrl()` / Custom Tabs | 站内保留；站外 Custom Tabs | `SFSafariViewController` 优先；`UIApplication.open` 备选 |
| 5 | `window.open` | `onCreateWindow` + 第二个 WebView | 模态承载 | `WKUIDelegate.createWebViewWith` |
| 6 | 下载 | `DownloadListener` + `DownloadManager` | http/https 下载；blob 不支持 | `WKDownload`；blob 需 JS 桥或 Safari 兜底 |
| 7 | 文件选择器 | `onShowFileChooser` + SAF | 多选、`*/*` | `runOpenPanelWith` + `UIDocumentPicker` |
| 8 | 错误页/429 | `onReceivedError` / `onReceivedHttpError` / `error.html` | 本地错误页 + Toast | 本地 `error.html` + 原生出口 |
| 9 | 边到边/安全区 | `WindowCompat` + insets + 注入归零 | 原生 inset + 站点 env 去重 | 全屏 WKWebView + `contentInsetAdjustmentBehavior` 实测 |
| 10 | 顶部工具条贴顶 | `page-fix.js` 归零 `env(safe-area-inset-top)` | 防 header 悬浮 | iOS 方案取决于是否加原生 inset；不要照搬 |
| 11 | header 不透明 | 注入 `background:var(--paper)`、关闭 backdrop-filter | 防透底 | iOS 支持 `-webkit-backdrop-filter`，可能不需要改 |
| 12 | 品牌隐藏 | `page-fix.js` 隐藏 tjc.org/truejesus 链接与文字 | 保留 bible.tjc.org 与联系邮箱 | 同一份 JS；法律风险不因隐藏而消失 |
| 13 | 右侧快捷菜单 | `PopupMenu` + 半透明把手 | UA/浏览器/刷新/分享/关于 | `UIMenu` + 浮动按钮；加繁转简开关 |
| 14 | 回到顶部 | `ErhemaScroll` JS 桥 + 淡入按钮 | 滚动 >280/400 显示 | `WKScriptMessageHandler` + 浮动按钮 |
| 15 | 繁转简 | `t2s.txt` + `page-fix.js` | 2,971 对字级映射（两行各 8,913 字节）；默认开；跳过输入/代码 | 同一份 `t2s.txt` + 同一份脚本；注入时机调整 |
| 16 | UA 设置 | `AppPrefs` / `SettingsDialog` | 默认/桌面 Chrome/自定义；1–512 ASCII；持久化 | `customUserAgent`；改后建议重建 WKWebView |
| 17 | 主题/状态栏 | `ErhemaTheme` JS 桥 | 读取 body 背景色切状态栏明暗 | `preferredStatusBarStyle` + 消息桥 |
| 18 | 分享 | `ACTION_SEND` | 分享当前 URL | `UIActivityViewController`；iPad 需 popover |
| 19 | 关于 | `AlertDialog` | 非官方声明/版本 | `UIAlertController` 或设置页 |
| 20 | 桌面快捷方式 | `shortcuts.xml` | 长按图标入口 | `UIApplicationShortcutItems` |
| 21 | 生命周期 | `onPause`/`onResume`/Cookie flush | 暂停定时器/刷 Cookie | iOS 无等价 flush；Scene 生命周期；WKWebView 自动持久化 |
| 22 | 下载通知权限 | `POST_NOTIFICATIONS` | Android 13+ | iOS 不需要；删掉 |
| 23 | WebView 调试 | `setWebContentsDebuggingEnabled` | debug 开 | Safari Web Inspector；`isInspectable`（16.4+）仅 debug |
| 24 | 306/深链 | 无 | 不做 | 不做 |

### 1.2 站点与运行环境复核（2026-12-09）

本次规划重新执行了只读探测：

```text
GET/HEAD https://bible.tjc.org/home?lang=zhs
HTTP/2 429
server: Vercel
x-vercel-mitigated: challenge
x-vercel-challenge-token: ...
date: Wed, 09 Dec 2026 09:26:07 GMT
```

用 iOS Safari 风格 UA 的 `curl` 仍然是 `429`；这只说明**非 JS 客户端**会被挑战，不代表真实 WKWebView 一定失败。真实 Safari/Chrome 可以执行挑战脚本并进入站点（Android 方案已记录：`/home?lang=zhs` 正常加载、标题 `eRhema`、存在 manifest 与 Service Worker）。应用真实响应头（CSP/HSTS/X-Frame-Options）仍**未确认**，因为 429 挑战页不代表性。

已知站点能力（来自 Android 方案的真实浏览器观察，仍需 iOS 逐项复核）：

- PWA/SPA；根路径跳 `/home?lang=zhs`；路由 `/home`、`/read`、`/credits`、`/privacy`。
- `manifest.webmanifest` + Service Worker（scope `https://bible.tjc.org/`）。
- 设置中有“使用 Google 登录”，用于笔记、项目、标记、书签、读经计划。
- 阅读页有“聆听”音频播放器（上一节/暂停/下一节/进度/停止）。
- 分享可导出 Word/Google Docs、图片、笔记、试算表；设置中有离线语言套件/有声圣经下载。
- 外链包括 `tjc.org`、`Lockman.org` 等。
- 官方 Android 应用存在（包名 `org.tjc.erhema`）；iOS 是否有官方应用需在 App Store 复核。无论是否存在，站点内容/商标都属于第三方。

### 1.3 结论置信度分级

**已确认（文档/规范/本次探测）**

- App-Bound Domains 的机制、10 个域名上限、限制 API、`limitsNavigationsToAppBoundDomains` 的导航限制（WebKit 官方博客）。
- WKWebView 中 Service Worker 需要 App-Bound Domains 或默认浏览器 entitlement（WebKit bug/Apple 论坛/第三方文档）。
- ITP 默认在 WKWebView 开启；第三方 Cookie 全拦；脚本可写存储 7 天无交互删除（WebKit 官方）。
- Google 官方明确 `WKWebView` 会触发 `disallowed_useragent`（Google OAuth 文档）。
- `SFSafariViewController` 通常与 Safari 共享 Cookie（Apple WWDC/微软文档）。
- TestFlight 构建 90 天有效、外部 10,000/内部 100 测试员；开发者计划 $99/年、企业计划 $299/年（Apple）。
- 免费签名 7 天、每设备 3 个 App、每 7 天 10 个 App ID（Sideloadly/AltStore FAQ）。
- 中国大陆区 App Store 需要 ICP 备案号（Apple 帮助文档/媒体报道）。
- GitHub Actions macOS runner 分钟数按 10 倍计费；私有仓库免费额度 2,000 分钟/月（GitHub 文档/社区；具体价格以账单页为准）。
- `WKDownload` 对 `blob:` 支持有问题（WebKit bug 216918）；WKWebView HTML5 音频切后台/锁屏可能停止（WebKit bug/论坛）。

**必须真机实测（不要在文档里写死）**

- Vercel 429 挑战在 WKWebView 中是否通过、停留多久、是否可稳定复现。
- Google 登录在 WKWebView 中的实际表现（即使文档说会被拒，也要记录错误页/是否可回退）。
- Service Worker 注册、Cache API、离线语言套件在有/无 App-Bound Domains 下的差异。
- `customUserAgent` 修改后是否立即对 `navigator.userAgent`、Service Worker、下载请求生效。
- 安全区是否重复计算、header 是否透底、`backdrop-filter` 是否正常。
- 音频切后台/锁屏、静音开关、iPad 分屏/旋转、字体排版。
- `window.open`、文件上传、下载、分享在当前站点和当前 iOS 版本的具体表现。
- 中国大陆网络下 Apple 服务、Vercel、Google 资源的可达性。

---

## 2. WKWebView 与 Android WebView 逐项差异

### 2.1 总表

> 结论列：**1:1** = 行为可基本一致；**换实现** = 能力存在但 API/交互不同；**降级** = 只做 best-effort；**砍掉** = v1 不做；**需实测** = 关键行为不确定。

| # | 功能 | Android 做法 | iOS/WKWebView 做法 | 关键差异/限制 | 结论 |
|---|---|---|---|---|---|
| 1 | 自定义 UA | `WebSettings.userAgentString` | `WKWebView.customUserAgent`；`WKWebViewConfiguration.applicationNameForUserAgent` | custom 替换整串；applicationName 只追加；改后当前页可能不生效 | 换实现 + 需实测 |
| 2 | Service Worker/PWA | Chromium 原生支持 | 仅 App-Bound Domains 或默认浏览器 entitlement | 开了 App-Bound 会限制顶层导航；manifest 安装提示无 | 需实测/可降级 |
| 3 | IndexedDB/Cache | 支持 | 支持，但受 ITP 7 天清理与配额影响 | 离线内容可能被清 | 需实测 |
| 4 | 第三方 Cookie | `setAcceptThirdPartyCookies(true)` | ITP 默认全拦，无公开开关 | Google 登录/嵌入流程受影响 | 需实测 |
| 5 | Google 登录 | WebView 常被拒 | Google 明确拒绝 WKWebView；系统浏览器 Cookie 不回传 | 登录态无法同步 | 降级/不作为硬验收 |
| 6 | 下载 | `DownloadListener` + `DownloadManager` | `WKDownload`（14.5+）+ 文件/分享 | blob 不支持；无系统下载管理器 | 换实现 + 降级 |
| 7 | 文件上传 | `onShowFileChooser` + SAF | `WKUIDelegate.runOpenPanelWith` + `UIDocumentPicker` | 无存储权限概念；需安全作用域 URL | 换实现 |
| 8 | `window.open` | `setSupportMultipleWindows` + `onCreateWindow` | `WKUIDelegate.createWebViewWith` | 返回 nil 会取消导航；需自管弹窗生命周期 | 换实现 |
| 9 | 外链 | Custom Tabs | `SFSafariViewController` 或 `UIApplication.open` | SFSafari 共享 Safari Cookie；open 离开 App | 换实现 |
| 10 | 分享 | `ACTION_SEND` | `UIActivityViewController` | iPad 必须 popover | 1:1 |
| 11 | 返回 | 硬件返回键/手势 | 无硬件键；边缘滑动/按钮 | 与站点横向滑动冲突 | 换实现 |
| 12 | 音频后台/锁屏 | 前台播放，后台暂停 | 同样可能暂停；后台音频 entitlement 不一定够 | 无锁屏控制 | 降级/砍掉后台 |
| 13 | 安全区/刘海/home indicator | WindowInsets + 注入归零 | `safeAreaLayoutGuide` + `contentInsetAdjustmentBehavior` | 容易与站点 env 重复计算 | 需实测 |
| 14 | 深色模式 | 读取背景色切状态栏 | `overrideUserInterfaceStyle` + `preferredStatusBarStyle` + 消息桥 | 站点主题与状态栏可能不同步 | 换实现 |
| 15 | JS 注入 | `evaluateJavascript` + `@JavascriptInterface` | `WKUserScript` + `evaluateJavaScript` + `WKScriptMessageHandler` | App-Bound 开启时注入受域名限制 | 1:1（加适配层） |
| 16 | Cookie 生命周期 | `CookieManager.flush()` | 自动持久化；`WKHTTPCookieStore` 异步 | 无需 flush；ITP 仍会清理 | 1:1/差异小 |
| 17 | 错误页/429 | 本地 error.html + Toast | 本地 error.html + 原生/Safari 出口 | 429 挑战可能自行完成，不要过早 cancel | 换实现 + 需实测 |
| 18 | 字体/排版 | `textZoom=100` | 无 `textZoom`；`pageZoom` 可选 | 不覆盖站点样式 | 1:1/需实测 |
| 19 | iPad 分屏/旋转 | `configChanges` 避免重建 | Scene/VC 尺寸变化；WKWebView 自动 resize | 不要固定像素偏移 | 需实测 |
| 20 | Web 进程崩溃 | `onRenderProcessGone` | `webViewWebContentProcessDidTerminate` | 需自动 reload | 换实现 |
| 21 | 调试 | `WebContentsDebuggingEnabled` | Safari Web Inspector；`isInspectable` | release 关闭 | 1:1 |
| 22 | 下载通知 | `POST_NOTIFICATIONS` | 无系统下载通知 | 不需要 | 砍掉 |

### 2.2 自定义 UA（重点）

**Android**：`WebSettings.userAgentString = ...`，改完 `reload()`；必要时重建 WebView。

**iOS API 关系**：

- `WKWebViewConfiguration.applicationNameForUserAgent`：在**系统默认 UA** 后面追加一个 token（例如 `eRhema/0.1`），不能删除/替换系统 token；必须在创建 `WKWebView` 之前设置，创建后改配置不会影响已存在的 WebView。
- `WKWebView.customUserAgent`：**替换整串 UA**。可以在创建后设置，但只对后续导航/请求生效；当前页面里的 `navigator.userAgent` 不保证立即变化，Service Worker/缓存响应也不保证按新 UA 重新取。
- 两者同时设置时行为容易混淆，**不要混用**。默认模式就设 `customUserAgent = nil`；不要为了“标识 App”而默认追加 `applicationNameForUserAgent`，因为多一个非 Safari token 可能改变 Vercel/Google 的判定。

**修改后是否要重建 WKWebView？**

- 结论：**建议重建**。理由：`customUserAgent` 对当前页、Service Worker、已缓存资源的生效时机没有稳定保证；重建可以确保新 UA 从首个请求开始生效。
- 重建代价：丢失当前 WebView 的 back-forward 历史；需要保存当前 URL、Cookie（默认 `WKWebsiteDataStore` 会保留），然后重新 `load`。不要清 Cookie/Cache。
- 不建议使用 KVC 读取私有 `userAgent` 属性；用 `evaluateJavaScript("navigator.userAgent")` 读取实际值（异步）。

**校验规则**：与 Android 保持一致——1–512 字符、可打印 ASCII、拒绝 CR/LF/控制字符、空值回退默认；错误提示可见；免责声明必须展示。

**需实测的验证方法**：

1. 默认模式：启动后 `evaluateJavaScript("navigator.userAgent")` 记录；与 Safari 默认 UA 对比。
2. 桌面预设：设置后重建/重载，读取 `navigator.userAgent`，并抓包看首个请求的 `User-Agent` 头（用 Safari Web Inspector 或本地代理）。
3. 自定义：输入一个可识别 token（如 `Mozilla/5.0 (Test) eRhemaProbe/1.0`），确认页面 JS 与网络请求都带该 token。
4. 修改后不重建 vs 重建各测一次，记录当前页 `navigator.userAgent` 是否变化；把结果写回风险表。
5. 测试 Service Worker 页面（如离线语言套件）在 UA 修改后的行为；若出现旧缓存/旧 UA，采用重建 + `WKWebsiteDataStore` 保留 Cookie 的方案。

> 已知风险：有开发者在 iOS 26.4 报告 `customUserAgent` 被系统替换为 `NetworkingExtension/...` 标识；这是系统/WebKit 行为，必须在目标 iOS 版本上实测。若命中，降级为“仅提示用户重启 App/重建 WebView”，不要尝试私有 API 绕过。

### 2.3 Service Worker、PWA 与 App-Bound Domains（重点）

**事实**：

- WKWebView 的 `navigator.serviceWorker` **不是默认可用**。iOS 14+ 只有两条路：  
  1) 在 Info.plist 声明 `WKAppBoundDomains`，并在 `WKWebViewConfiguration` 设置 `limitsNavigationsToAppBoundDomains = true`；  
  2) App 申请“默认浏览器” entitlement（本项目不可能）。
- `WKAppBoundDomains` 最多 10 个域名；只对**顶层导航**做限制，子资源/iframe 可以来自其他域名。
- 一旦声明 `WKAppBoundDomains` 但没有设置 `limitsNavigationsToAppBoundDomains = true`，所有 WKWebView 的受限 API（`evaluateJavaScript`、`addUserScript`、`window.webkit.messageHandlers`、`WKHTTPCookieStore` 的写/读）都会被拒绝——包括我们自己的注入脚本。**不要只加 plist 不加 flag。**
- 设置 `limitsNavigationsToAppBoundDomains = true` 后，顶层导航到列表外域名会失败（`WKError.navigationAppBoundDomain`）。必须在 `WKNavigationDelegate` 里拦截并改用 Safari/外部打开。
- 本地文件、`data:`、`loadHTMLString` 内容始终视为 app-bound，不需要列入。
- PWA 的 `manifest.webmanifest` 在 WKWebView 中不会被当作可安装应用；没有“添加到主屏幕”提示；`display-mode` 通常是 `browser`。

**取舍**：

| 方案 | 注入脚本 | Service Worker/离线 | 顶层导航 | 建议 |
|---|---|---|---|---|
| A. 不声明 `WKAppBoundDomains` | 可用 | 不可用 | 不受限 | **v1 首选**：最简单、外链/Google 重定向不被域名限制；放弃离线承诺 |
| B. 声明 + `limits=true` | 仅 app-bound 域名可用 | 可用 | 只能去列表内域名；其他必须外部打开 | 仅当 Spike 证明站点核心功能依赖 SW 或必须离线时采用 |
| C. 声明但不设 `limits` | 全部被拒 | 不可用 | 不受限 | 不可用，禁止 |

**如果采用 B，建议列表**（最多 10 个，按实际抓包补）：

- `bible.tjc.org`
- `www.bible.tjc.org`
- 站点实际使用的 API/媒体域名（以真机网络日志为准）
- 不建议把 `accounts.google.com` 放进来“试登录”：Google 仍会拒绝 WKWebView；应直接拦截并提示用 Safari。

**需实测的验证方法**：

1. 不声明 app-bound：在 `didFinish` 执行 `evaluateJavaScript("typeof navigator.serviceWorker")`，记录 `undefined`/`object`；执行 `navigator.serviceWorker.getRegistrations()` 看是否报错。
2. 声明 + `limits=true`（仅测试分支）：同上看 `getRegistrations()` 是否返回站点 SW；再点击站内外部链接，确认 `WKNavigationDelegate` 收到 app-bound 失败并能转 Safari。
3. 记录站点在无 SW 时是否仍能阅读/搜索/音频；如果核心路由依赖 SW，才考虑 B。
4. 测试离线语言套件在有/无 SW 时是否可下载、刷新后是否还在；记录 ITP 7 天清理的影响。
5. 若 Vercel 挑战重定向到列表外域名，记录失败；这也是 v1 不启用 B 的理由之一。

### 2.4 IndexedDB、Cache 与 ITP

- WKWebView 支持 `localStorage`、`sessionStorage`、IndexedDB、Cache API（Cache API 通常与 SW 一起用）。
- **ITP 默认在 WKWebView 开启**：第三方 Cookie 全拦；所有“脚本可写存储”（IndexedDB、localStorage、sessionStorage、MediaKeys、Service Worker 注册与 Cache）在用户 7 天没有与站点交互后被删除。HTTP Cookie（服务器 Set-Cookie）不属于“脚本可写”，但第三方 Cookie 仍被拦。
- 影响：登录态、离线包、阅读进度等可能 7 天后丢失；如果用户经常打开 App，交互会重置计时，但不保证。
- `NSCrossWebsiteTrackingUsageDescription` 可以让系统设置里出现“允许跨站跟踪”开关，但 App **不能编程读取/修改**，不能作为产品方案。
- 不要为了“保留登录”而自行把 Cookie 写进 Keychain 再注回；这既复杂又可能违反站点/隐私预期。v1 接受 ITP 的默认行为。

**需实测**：

- 登录后杀进程/重启，记录登录态是否保留；隔 8 天不打开再试（可用改系统时间/模拟器，但真机更可信）。
- 离线包下载后杀进程/重启/隔天再开，记录是否还在。
- 用 Safari Web Inspector 的 Storage 面板查看 IndexedDB/Cache 大小与清理情况。

### 2.5 Google 登录（重点）

**事实**：Google OAuth 文档明确：iOS/macOS 开发者在 `WKWebView` 中打开授权请求会遇到 `disallowed_useragent`；应使用 Google Sign-In for iOS/AppAuth，或让链接在系统浏览器打开。`SFSafariViewController` 是 Google 支持的外部浏览器方案之一。

**iOS 的现实**：

- 在 WKWebView 内直接点“使用 Google 登录”：大概率被 Google 拒绝（错误页/空白/`403 disallowed_useragent`）。
- 改用 `SFSafariViewController` 或 `UIApplication.open`：登录可能成功，但 Cookie 留在 Safari 容器，**不会回传到 WKWebView**；App 内仍然是未登录。
- `ASWebAuthenticationSession` 可以拿到回调 URL，但站点没有为“原生 App OAuth 回调”设计；没有自定义 scheme/token 交换，无法把登录态注入站点。
- 结论：**v1 不把登录作为硬验收**；点击 Google 登录时给明确提示：“壳内不支持 Google 登录；可在 Safari 中登录阅读，但 App 内不会同步登录态”。不要注入脚本伪造登录、不要改 UA 试图绕过。

**需实测**：

- 在 WKWebView 点登录，记录 URL、HTTP 状态、页面文案、是否出现 `disallowed_useragent`。
- 用 `SFSafariViewController` 打开同一入口，记录是否能登录；返回 App 后看站点是否仍登录（预期否）。
- 记录“未登录也能阅读/搜索/音频”的完整路径；把登录列为 best-effort。

### 2.6 下载（WKDownload 与 blob）

**Android**：`DownloadListener` + `DownloadManager`；http/https 可下；blob/data 通常拿不到可用 URL。

**iOS**：

- `WKDownload`（iOS 14.5+）：在 `WKNavigationDelegate` 的 `decidePolicyFor navigationAction` 中，当 `navigationAction.shouldPerformDownload == true` 时返回 `.download`；或 `navigationResponse.canShowMIMEType == false` 时返回 `.download`。通过 `WKDownloadDelegate` 指定保存路径、监听完成/失败。
- 保存位置：iOS 没有 Android 的公共 Downloads 目录。用 `UIDocumentPickerViewController(forExporting:)` 让用户“存储到文件”，或用 `UIActivityViewController` 分享；也可以存到 App 的 Documents（配合 `UIFileSharingEnabled`/`LSSupportsOpeningDocumentsInPlace` 在“文件”App 中可见）。v1 建议“下载 → 分享/存储到文件”，不承诺后台下载。
- **blob:** WKWebView 对 `<a download href="blob:...">` 支持有问题（WebKit bug 216918；iOS 14.5 以下直接不支持）。站点若用 blob 导出（图片/笔记/试算表），`WKDownload` 可能报 `WebKitBlobResource` 错误。
  - 方案 A（推荐 v1）：检测到 blob 下载失败/不支持，提示“此下载类型请在 Safari 中打开”，并调用 `SFSafariViewController`/`UIApplication.open`。
  - 方案 B（后续）：注入 JS 把 blob 读成 base64，通过 `window.webkit.messageHandlers.erhemaDownload.postMessage` 传给原生，写临时文件再分享。大文件（有声圣经）会占内存，必须限制大小/分片；不建议 v1 做。
- **data:** URL 可能可用，但同样不作为 v1 硬承诺；实测。
- 站点的“离线下载语言套件/有声圣经”很可能是 Cache API/IndexedDB，不是文件下载；不要用 `WKDownload` 去猜。需实测其真实机制。

**需实测**：

1. 在站点找任意 http/https 下载链接，确认 `WKDownload` 回调、保存、分享全链路。
2. 找 blob 导出（分享图片/笔记/试算表），记录是否触发 `WKDownload`、是否报错；记录 Safari 中是否成功。
3. 找“离线语言套件/有声圣经”，用 Web Inspector 看是 Network 文件还是 Cache/IndexedDB；记录下载后离线可用性。
4. 切后台/锁屏时下载是否暂停；记录，不承诺后台下载。

### 2.7 文件上传

- iOS 用 `WKUIDelegate` 的 `webView(_:runOpenPanelWith:initiatedByFrame:completionHandler:)`；用 `UIDocumentPickerViewController(forOpeningContentTypes:asCopy:)` 选择文件；`allowsMultipleSelection` 来自 `WKOpenPanelParameters`；取消时 `completionHandler(nil)`。
- 没有 Android 的存储权限/SAF 概念；需要 `startAccessingSecurityScopedResource()`/`stopAccessing...`。用 `asCopy: true` 可减少作用域问题。
- 若站点 `accept="image/*"` 且用户期望拍照，需要额外 `UIImagePickerController`/`PHPickerViewController` 与 `NSCameraUsageDescription`/`NSPhotoLibraryUsageDescription`。站点当前没有可见上传入口，**v1 只做文件选择，不做拍照**；除非 Spike 证明需要。
- 不要申请无关权限；没有上传入口时，保留通用能力即可。

**需实测**：构造一个本地测试页或在站点找上传入口，确认 `runOpenPanelWith` 被调用、多选、取消、文件 MIME 正常。

### 2.8 `window.open` / `target="_blank"`

- iOS 用 `WKUIDelegate.createWebViewWith(configuration:for:windowFeatures:)`；返回一个新的 `WKWebView` 才能承载弹窗；返回 `nil` 表示取消。
- 需要 `configuration.preferences.javaScriptCanOpenWindowsAutomatically = true`（或在 `WKPreferences` 上设置）以及用户手势。
- 站内弹窗：创建一个模态 `UIViewController`，内嵌 WKWebView；设置同样的 `navigationDelegate`/`uiDelegate`；`window.close()` 会触发 `webViewDidClose`，此时 dismiss。
- 外域弹窗：在 `createWebViewWith` 里先判断 URL；如果是 `docs.google.com`、`tjc.org` 等，直接 `SFSafariViewController` 并返回 `nil`，避免先弹一个空白窗。
- 弹窗 WebView 也要注入同样的 `WKUserScript`（页面修复/繁转简），并复用 `WKProcessPool`/`WKWebsiteDataStore`；否则弹窗样式与登录态不一致。
- 注意：Google 登录弹窗大概率仍会被拒；不要为它做特殊绕过。

**需实测**：在站点触发分享/导出/预览等 `window.open` 场景，记录是站内还是外域、是否弹窗、关闭是否正常、返回键/手势是否先关弹窗。

### 2.9 外链：SFSafariViewController vs UIApplication.open

| 方式 | 行为 | Cookie | 适用 |
|---|---|---|---|
| `SFSafariViewController` | App 内弹出 Safari 视图，有地址栏/分享/完成按钮 | 通常与 Safari 共享 Cookie/登录态 | 阅读 `tjc.org`、`Lockman.org` 等外链；不想离开 App |
| `UIApplication.shared.open` | 离开 App，打开用户默认浏览器（可能是 Chrome/Edge） | 由默认浏览器管理 | `mailto:`/`tel:`；用户明确要“在浏览器打开”；SFSafari 无法处理的 scheme |
| `ASWebAuthenticationSession` | 系统认证会话，可回调自定义 scheme | 与 Safari 共享 Cookie | 只有站点支持原生 OAuth 回调时才用；本项目 v1 不用 |

**建议**：

- 站内 `bible.tjc.org` / `www.bible.tjc.org`：留在 WKWebView。
- 其他 http/https：优先 `SFSafariViewController`；如果用户需要自己的浏览器/扩展/登录，提供“在 Safari 打开”二级动作。
- `mailto:`/`tel:`：`UIApplication.open`；先 `canOpenURL`，失败提示。
- Google 登录：不要用 SFSafariViewController 假装能回传登录态；明确提示限制。
- `SFSafariViewController` 不能自定义请求头/UA；如果外链也需要特定 UA，只能 `UIApplication.open` 或接受默认。

### 2.10 分享

- App 菜单“分享当前链接”：`UIActivityViewController(activityItems: [url])`；iPad 必须设置 `popoverPresentationController.sourceView/sourceRect`，否则 iPad 会崩溃或无处弹出。
- 站点自身的分享/导出：优先用站点 UI；`navigator.share` 在 WKWebView 中可能可用（Safari 支持 Web Share API），但需要用户手势/安全上下文；若不可用，站点按钮可能无反应，App 菜单分享是兜底。
- 不要拦截站点分享并伪造成功；如果站点导出到 Google Docs，直接开 Safari（国内可能不可达）。

### 2.11 返回手势

- iOS 没有硬件返回键；`WKWebView.allowsBackForwardNavigationGestures = true` 提供左边缘滑动返回，但**可能与站点阅读页的左右滑动翻章冲突**。
- 建议：默认开启边缘滑动；同时在右侧快捷菜单/顶部提供可见的“返回”按钮；如果 Spike 发现阅读页冲突严重，提供设置项“关闭边缘滑动返回”，只保留按钮。
- `canGoBack == false` 时：不要程序化退出 App（Apple 不鼓励）；返回按钮可以隐藏，或执行“回到首页”；弹窗优先关闭弹窗。
- iPad 可加 `UIKeyCommand`（Cmd+[ / Cmd+]）作为键盘返回/前进。
- 不做 Android 的“双击返回退出”。

### 2.12 音频：前台/后台/锁屏

- Android v1 是前台播放、切后台暂停；iOS 同样建议**前台播放**，不承诺后台/锁屏。
- WKWebView 的 HTML5 音频在 App 进入后台/锁屏后可能停止；`UIBackgroundModes: audio` + `AVAudioSession` 不保证能覆盖 WKWebView WebContent 进程的 entitlement 限制（历史 bug/论坛报告）。必须在目标 iOS 版本实测。
- 锁屏控制（MPNowPlayingInfoCenter/Remote Command）WKWebView 不提供；要支持就得原生接管音频，超出“最小壳”范围。
- 静音开关：HTML 音频可能受静音开关影响；`AVAudioSession` 的 `.playback` 可能改变行为，但不能保证 WKWebView 内音频。实测后决定是否设置。
- `mediaTypesRequiringUserActionForPlayback`：保持需要用户手势（与 Android `mediaPlaybackRequiresUserGesture=true` 对齐），避免自动播放。
- v1 验收：前台点“聆听”能播放/暂停/切章/进度；切后台暂停可接受；不做锁屏控制。

### 2.13 安全区、刘海、home indicator

- 推荐：**全屏 WKWebView**（铺满 `view.bounds`），设置 `webView.scrollView.contentInsetAdjustmentBehavior = .never`，让站点的 `viewport-fit=cover` + `env(safe-area-inset-*)` 负责内容避让；覆盖按钮用 `view.safeAreaLayoutGuide`。
- 如果同时给 WKWebView 加原生 top inset，又让站点 `env(safe-area-inset-top)` 生效，就会像 Android 一样重复计算，导致 `header.appbar` 悬浮在页面中部。**二选一**：
  - A. 全屏 + `.never` + 站点 env（推荐；不注入归零）。
  - B. 原生 inset + 注入 `env(safe-area-inset-top)` 归零（与 Android 相同；但 header 背景不会延伸到状态栏下方）。
- Android 的 `html{padding-top:0}` 与 `scroll-padding-top:72px` 不能盲抄：iOS 的头部高度/安全区不同；`72px` 可能导致滚动定位偏移。建议把 `scroll-padding-top` 做成 CSS 变量或按实际 header 高度计算。
- home indicator：默认显示；不要在阅读页强制隐藏（除非全屏媒体）。底部音频播放器/快捷按钮要避开 home indicator。
- iPad 分屏/旋转：不要用固定 72px/状态栏高度；用 safe area + 动态布局；`viewWillTransition` 后重新计算覆盖按钮位置。

**需实测**：iPhone 刘海/灵动岛、iPhone SE（无刘海）、iPad 分屏/Slide Over/旋转；检查 header 是否贴顶、内容是否被状态栏遮挡、底部按钮是否被 home indicator 挡住。

### 2.14 深色模式

- `overrideUserInterfaceStyle = .unspecified` 跟随系统；WKWebView 的 `prefers-color-scheme` 跟随 trait collection，站点可自行适配。
- 状态栏：重写 `preferredStatusBarStyle`；当站点切换主题（`data-reader-theme`/class/style 变化）时，通过 JS 桥读取 `getComputedStyle(document.body).backgroundColor`，计算明暗并 `setNeedsStatusBarAppearanceUpdate()`。与 Android 的 `ErhemaTheme` 思路一致。
- `WKWebView.underPageBackgroundColor`（iOS 15+）设置页面底色，减少加载白闪；`isOpaque = false` + 背景色。
- 不要强制算法深色/反色；不要给站点注入全局 filter。
- Android 的“header 半透明背景改不透明、关闭 backdrop-filter”在 iOS 上**可能不需要**：Safari/WKWebView 对 `-webkit-backdrop-filter` 支持较好。先在真机看默认效果；只有确实透底/模糊异常时，才注入同样的最小覆盖，且不要改其它样式。

### 2.15 JS 注入与原生桥

- Android 用 `evaluateJavascript` + `@JavascriptInterface`；iOS 用 `WKUserScript`（页面加载时注入）+ `evaluateJavaScript`（运行时调用）+ `WKScriptMessageHandler`（JS → 原生）。
- 注入时机：`atDocumentEnd` 适合页面修复/繁转简（body 已存在）；SPA 路由变化不会触发新的 `WKUserScript`，所以仍需 Android 脚本里的 `MutationObserver`。
- App-Bound Domains 开启时，`addUserScript`/`evaluateJavaScript`/`messageHandlers` 只在 app-bound 域名可用；本地错误页始终 app-bound。v1 不开启 app-bound，则无此限制。
- `WKScriptMessageHandler` 会造成 `userContentController` 对 handler 的强引用；必须在 `deinit`/`viewDidDisappear` 移除，或用 weak proxy，避免循环引用/崩溃。
- 校验消息来源：`WKScriptMessage.frameInfo.securityOrigin.host` 必须是 `bible.tjc.org`/`www.bible.tjc.org` 或本地错误页；不要执行来自任意页面的消息。
- 不要用 `@JavascriptInterface` 的等价物暴露文件/网络能力；只暴露主题、滚动、下载（可选）三个最小消息。

### 2.16 Cookie 与生命周期

- `WKWebsiteDataStore.default()` 持久化 Cookie/Storage；App 重启后通常保留；不需要 `CookieManager.flush()`。
- `WKHTTPCookieStore` 是异步 API；v1 不需要手动读写 Cookie；如果未来要诊断，用 `getAllCookies` 只读。
- 切后台/前台：不需要 `pauseTimers`/`resumeTimers` 等价物；WKWebView 自行处理。后台音频不承诺。
- Web 内容进程崩溃：实现 `webViewWebContentProcessDidTerminate(_:)` → 重新加载当前 URL；不要无限循环（记录次数）。
- 状态恢复：保存当前 URL 到 `UserDefaults`/Scene state；启动时如果是 `bible.tjc.org` 则加载，否则加载首页；不恢复 JS 内部状态。

### 2.17 错误页、无网、429/403

- 主框架 `didFailProvisionalNavigation`/`didFail` → 本地 `error.html`；忽略 `NSURLErrorCancelled`。
- `decidePolicyFor navigationResponse` 可读取 `HTTPURLResponse.statusCode`；429/403 时：
  - **不要立刻 cancel**：Vercel 挑战可能需要页面 JS 执行并设置 Cookie；cancel 会让用户永远过不去。
  - 允许加载；`didFinish` 后检查页面特征/标题/文案；显示非阻塞提示“站点人机校验未通过，可点此用 Safari 打开”。
  - 若挑战页长期停留/空白，提供“重试 / 用 Safari 打开”。
- 5xx：显示本地错误页；提供重试。
- 无网：`didFailProvisionalNavigation` 的 `NSURLErrorNotConnectedToInternet` 可直接显示错误页；也可用 `NWPathMonitor` 做更早提示（可选，不引入第三方）。
- 错误页建议复用 Android 的 `error.html`，通过 `loadFileURL` 加载；页面里的按钮用自定义 scheme（如 `erhema://retry`、`erhema://browser`）或在错误页注入消息桥；`WKNavigationDelegate` 拦截并执行原生动作。
- 错误页要支持 `prefers-color-scheme`，避免深色模式下白底刺眼。

### 2.18 字体、排版、缩放

- 不覆盖站点字体/CSS；iOS 中文默认 PingFang，繁体/简体都能显示；站点若依赖 Google Fonts，在中国大陆可能加载失败，接受系统回退。
- WKWebView 没有 Android 的 `textZoom`；可用 `pageZoom`（iOS 14+）做整体缩放，但会改变布局；v1 不默认改。
- 站点的 `user-scalable`/viewport 决定双指缩放；WKWebView 默认允许滚动视图缩放，但页面可能禁用；实测长经文、系统字体放大、繁简混排。
- 不注入字体替换；如果排版异常，优先反馈站点，不在壳里硬改。

### 2.19 iPad 分屏、旋转、多窗口

- v1 建议 `UIApplicationSupportsMultipleScenes = false`（单窗口），但 `UIRequiresFullScreen = false` 允许 iPad 分屏/Slide Over；这样复杂度最低。
- `TARGETED_DEVICE_FAMILY = "1,2"`；iPad 支持全部方向；iPhone 支持竖屏 + 左右横屏（按需）。
- `WKWebView` 会自动随 VC 尺寸变化；覆盖按钮用 Auto Layout/safe area，不用固定坐标。
- Stage Manager/外接键盘：测试窗口缩放、Cmd+[ 返回、指针 hover；不承诺多窗口。
- 如果未来要支持多窗口，每个 Scene 需要独立 WKWebView/状态；v1 不做。

### 2.20 调试与可观测性

- Debug 构建：`WKWebView.isInspectable = true`（iOS 16.4+），用 Safari“开发”菜单连接真机；Release 设为 false。
- 记录导航失败 URL/错误码/HTTP 状态（不含 Cookie/Token）；错误页显示可读信息。
- CI 上传 `xcresult`、构建日志；真机 Spike 用录屏/截图/控制台摘要记录。
- 不要在生产日志打印 Cookie、Authorization、完整 UA 中的个人信息。

---

## 3. 分发路线对比

### 3.1 对比表

> 价格/额度以 Apple 当前页面为准；中国大陆区还受 ICP 备案、支付/身份验证影响。

| 路线 | 账号/费用 | 审核 | 证书/描述文件有效期 | 设备数量 | 更新方式 | 适用性 |
|---|---|---|---|---|---|---|
| App Store 上架 | Apple Developer Program $99/年 | 严格审核；4.2/5.2 高风险 | 分发证书/描述文件通常 1 年 | 无限制 | App Store 更新 | **不推荐**：纯 WebView 壳 + 非官方品牌 |
| TestFlight | 同上 $99/年 | 外部测试需 Beta 审核；比正式审核轻但仍受 4.2/5.2 影响 | 构建 90 天有效 | 外部 10,000 / 内部 100 | TestFlight 更新 | 仅适合有授权的小范围内测；不适合长期分发 |
| 免费签名侧载（AltStore/Sideloadly） | $0（免费 Apple ID） | 无 | 7 天 | 每设备最多 3 个免费签名 App；每 7 天 10 个 App ID | 重新签名/AltServer 自动续签 | **推荐给自用**：成本最低，但需电脑/每周续签 |
| 付费 ad-hoc | $99/年 | 无 App Store 审核 | 证书/描述文件通常 1 年 | 每设备类型 100 台/会员年 | 重新导出 IPA/OTA/AltStore | 适合作者 + 小范围亲友；需收集 UDID |
| 企业开发者账号 | Enterprise $299/年 | Apple 严格审核资格 | 1 年 | 不限（仅内部员工） | MDM/内部 OTA | **不适用**：需 D-U-N-S、500+ 员工、内部使用；滥用会被吊销 |
| 只出未签名 IPA，用户自签 | $0 | 无 | 取决于用户证书（7 天免费 / 1 年付费） | 取决于用户证书 | GitHub Releases 下载新 IPA，重新签名 | **推荐作为默认发布物**：与私有/自用定位一致 |

### 3.2 App Store 审核风险详解

> 下表的“风险”是经验判断，不是 Apple 公布的拒审概率；4.2/5.2 的判定高度依赖审核员、App 描述、截图、授权材料与站点条款。纯 WebView 壳的拒审风险按经验判断为**高**，但只有实际提交才能确认。

| 条款 | 风险 | 说明 |
|---|---|---|
| 4.2 Minimum Functionality | **高** | “repackaged website”/纯 WebView 壳缺少原生功能、内容或 UI，容易被拒；加一个分享/设置页通常不足以构成“app-like” |
| 5.2.1 一般性知识产权 | **高** | 未经授权使用第三方商标、版权内容、名称/图标；隐藏“真耶稣教会”字样不等于获得授权；站点已有官方 Android 应用（iOS 官方应用待复核）会加重混淆 |
| 5.2.2 第三方站点/服务 | **高** | 访问第三方服务/内容需确保获得其条款允许；站点条款可能禁止封装/再分发 |
| 5.1.1(v) 账户删除 | 中 | 如果 App 提供账号登录，必须在 App 内提供账号删除；Google 登录即使不可用也可能被审核问及 |
| 2.5.1 公开 API | 低 | WKWebView 是公开 API；不要用私有 API 改 UA/绕过 |
| 2.5.2 自包含 | 中 | 不应下载可执行代码；WKWebView 加载网页通常可接受，但结合 4.2 仍可能被拒 |
| 隐私清单/ATT | 中 | 若上架，需要 `PrivacyInfo.xcprivacy`；使用 `UserDefaults` 等 required-reason API 要声明；WKWebView 的 Cookie/存储可能涉及隐私说明 |
| 中国大陆 ICP | **高（如在中国区上架）** | 中国区 App Store 要求有效 ICP 备案号；个人/非官方项目很难满足 |
| 出口合规 | 低 | HTTPS 属于豁免加密；`ITSAppUsesNonExemptEncryption=false`，但需按 Apple 问卷如实填写 |

**结论**：如果目标是“自用/私有分发”，不要走 App Store。若未来要上架，需要：站点方书面授权、去掉/替换品牌、增加明显原生功能（离线管理、原生阅读器、笔记等）、处理账号删除/隐私/ICP；这已经是另一个项目，不属于本移植范围。

### 3.3 推荐分发组合

1. **主发布物**：GitHub Releases 附 `eRhema-unsigned.ipa` + `SHA256SUMS.txt` + 安装说明。
   - 用户用 AltStore/Sideloadly 以自己的 Apple ID 签名安装；免费账号 7 天有效，AltServer 可自动续签；付费账号 1 年。
   - 优点：无审核、无证书入库、无 Apple Developer 账号门槛；与 Android 的 GitHub Releases 流程一致。
   - 缺点：用户需要电脑/Apple ID；免费签名每 7 天续签；每设备最多 3 个免费 App。
2. **作者自用备选**：付费 ad-hoc（$99/年），收集自己的设备 UDID，导出 ad-hoc IPA；1 年有效，免每周续签。若只有 1–2 台设备，也可以直接用 Xcode 免费 provisioning 安装（7 天，需 Mac + 线）。
3. **TestFlight**：仅在有站点授权、愿意做差异化功能、且能接受 Beta 审核时使用；不作为默认。
4. **App Store**：不建议；除非获得书面授权并准备把项目升级为“有原生差异化的正式 App”。

### 3.4 签名到期与更新机制

- 免费签名：7 天到期；AltStore 通过 AltServer 在同一 Wi-Fi/电脑上自动刷新；Sideloadly 可手动重新签名。到期后 App 打不开，需要重签，数据通常保留（取决于重签是否同 Bundle ID/团队）。
- 付费 ad-hoc：描述文件/证书 1 年；新增设备要更新 UDID 并重新导出；到期前重新签名/分发。
- 版本更新：GitHub Releases 新 IPA；用户重新签名覆盖安装；`CFBundleVersion` 必须递增，否则可能无法覆盖。
- 证书撤销/账号封禁：无法本地修复；保留上一版 IPA 与说明；不要使用来源不明的共享证书。
- 仓库只存构建脚本和文档，不存 `.p12`、`.mobileprovision`、Apple ID 密码、App Store Connect API Key。

---

## 4. CI 方案（GitHub Actions macOS）

### 4.1 触发与 job 结构

| 事件 | 行为 |
|---|---|
| `push` 到 `main` | 构建未签名 IPA，上传 artifact；不签名、不发 Release |
| `pull_request` | 构建未签名 IPA；不接触 Secrets；不发 Release |
| `push` tag `v*` | 构建未签名 IPA；创建 GitHub Release，附 IPA + SHA256；可选签名 job |
| `workflow_dispatch` | 手动构建；可输入版本号/是否签名（按需） |

- 建议拆成 `build-unsigned` 与 `release` 两个 job；`release` 才需要 `contents: write`。
- `concurrency`：同一 ref 只保留一个构建，`cancel-in-progress: true`。
- 不要使用 `pull_request_target`；PR 不接触 Secrets。
- 私有仓库注意 macOS 分钟数：GitHub 托管 macOS runner 按 Linux 的 **10 倍**计费；Free 私有仓库 2,000 分钟/月 ≈ 200 分钟 macOS。一次 iOS 构建通常 5–10 分钟，够用但要避免无意义矩阵/模拟器启动。具体价格与额度以 GitHub 账单页为准。

### 4.2 Runner、Xcode 与缓存

- `runs-on: macos-15`（或当前可用的 `macos-26`，**固定版本**，不要 `macos-latest` 漂移）。
- 固定 Xcode：`sudo xcode-select -s /Applications/Xcode_16.x.app`；先 `xcodebuild -version` 打印。不同 runner 镜像的 Xcode 版本不同，升级单独 PR 验证。
- 缓存：`~/Library/Caches/org.swift.swiftpm`、`~/.derivedData`（可选）；不要缓存证书/描述文件/Secrets。
- 不需要启动 iOS Simulator；用 `-destination 'generic/platform=iOS'` 构建真机产物。
- 如果仓库没有 macOS 分钟数，备选：本地 Mac 构建 + 手动上传 Release；或只在 tag 跑 macOS job。

### 4.3 版本号注入

- `CFBundleShortVersionString`：来自 tag `vX.Y.Z` → `X.Y.Z`；与 Android 的 `versionName` 对齐。
- `CFBundleVersion`：单调递增。建议 `major*10000 + minor*100 + patch`（与 Android `versionCode` 同规则，如 `1.2.3` → `10203`）；非 tag 构建用 `GITHUB_RUN_NUMBER`，但 release 必须用 tag 映射，避免回退。
- 通过 `xcodebuild ... MARKETING_VERSION="$VERSION" CURRENT_PROJECT_VERSION="$BUILD"` 注入；不要让 CI 修改 `.pbxproj` 后提交。
- tag 格式校验：`^[0-9]+\.[0-9]+\.[0-9]+$`；minor/patch <= 99；重复 tag/Release 直接失败。

### 4.4 未签名 IPA 构建命令

```bash
set -euo pipefail

VERSION_NAME="1.2.3"
BUILD_NUMBER="10203"

xcodebuild \
  -project ios/eRhema.xcodeproj \
  -scheme eRhema \
  -configuration Release \
  -sdk iphoneos \
  -destination 'generic/platform=iOS' \
  -archivePath "$RUNNER_TEMP/eRhema.xcarchive" \
  MARKETING_VERSION="$VERSION_NAME" \
  CURRENT_PROJECT_VERSION="$BUILD_NUMBER" \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  ONLY_ACTIVE_ARCH=NO \
  -resultBundlePath "$RUNNER_TEMP/eRhema.xcresult" \
  archive
```

打包：

```bash
APP="$RUNNER_TEMP/eRhema.xcarchive/Products/Applications/eRhema.app"
test -d "$APP"

mkdir -p "$RUNNER_TEMP/ipa/Payload"
cp -R "$APP" "$RUNNER_TEMP/ipa/Payload/"
cd "$RUNNER_TEMP/ipa"
zip -qry eRhema-unsigned.ipa Payload
shasum -a 256 eRhema-unsigned.ipa > SHA256SUMS.txt

# 结构校验
unzip -l eRhema-unsigned.ipa | head
plutil -p "$RUNNER_TEMP/ipa/Payload/eRhema.app/Info.plist" | grep -E 'CFBundle(ShortVersionString|Version|Identifier)'
```

说明：

- `CODE_SIGNING_ALLOWED=NO` 才能在没有证书的 runner 上产出可归档的 `.app`；不要回退到“模拟器构建”，那不是 IPA。
- 未签名 IPA 在 stock 设备上**不能直接安装**；必须由用户用 AltStore/Sideloadly/Xcode 重签。`codesign -dv` 报“not signed”是预期。
- 如果项目含 App Extension/动态框架，`CODE_SIGNING_ALLOWED=NO` 可能需要额外处理；本项目单 App，无扩展。
- `zip` 要保留符号链接；`zip -qry` 即可；也可用 `ditto -c -k --sequesterRsrc --keepParent Payload/App.app` 之类，但目录结构必须是 `Payload/App.app`。
- 归档 `.xcarchive` 可选上传（体积大）；至少上传 `.dSYM`（压缩）便于崩溃符号化。

### 4.5 xcarchive 归档

- `-archivePath` 产出 `eRhema.xcarchive`；内部结构 `Products/Applications/eRhema.app`、`dSYMs/`。
- CI 可上传 `eRhema.xcarchive`（retention 短）或只上传 `dSYMs.zip`。
- 若需要“未签名 xcarchive + 本地 Xcode 签名”，可以只上传 xcarchive，用户在本地打开 Xcode Organizer 重新签名/导出；但这要求用户有 Xcode，门槛较高。默认给未签名 IPA 更直接。

### 4.6 签名方案（不把证书和 Apple ID 密码放进仓库）

| 方案 | 做法 | 优点 | 缺点 | 建议 |
|---|---|---|---|---|
| A. 只出未签名 IPA | CI 不签名；用户本地 AltStore/Sideloadly 重签 | 无 Secrets、无审核、最简单 | 用户需电脑/Apple ID；7 天免费签名 | **默认** |
| B. 本地签名 | 作者在 Mac 上用 Xcode/`xcodebuild -exportArchive` 签名；手动上传 Release | 证书不出本机；可 ad-hoc/App Store | 需要 Mac + 证书；不能完全自动化 | 作者自用/ad-hoc 首选 |
| C. p12 + provisioning profile Secrets | CI 从 Secrets 导入证书/描述文件到临时 keychain，`xcodebuild archive/exportArchive` | 可自动产出签名 IPA | Secrets 管理复杂；证书过期需更新；免费账号不可用 | 仅在有付费账号 + 小范围 ad-hoc 时启用 |
| D. App Store Connect API Key + `-allowProvisioningUpdates` | 用 ASC API Key 让 Xcode 自动管理签名 | 少手工 profile | 仍需要证书/团队权限；行为随 Xcode 变化，**需实测** | 备选，不作为 v1 |

**方案 C 的关键步骤（骨架）**：

```yaml
- name: Import signing assets
  env:
    P12_BASE64: ${{ secrets.IOS_CERT_P12_BASE64 }}
    P12_PASSWORD: ${{ secrets.IOS_CERT_PASSWORD }}
    PROFILE_BASE64: ${{ secrets.IOS_PROVISIONING_PROFILE_BASE64 }}
  run: |
    set -euo pipefail
    KEYCHAIN_PASSWORD="$(uuidgen)"
    echo "KEYCHAIN_PASSWORD=$KEYCHAIN_PASSWORD" >> "$GITHUB_ENV"

    security create-keychain -p "$KEYCHAIN_PASSWORD" build.keychain
    security default-keychain -s build.keychain
    security unlock-keychain -p "$KEYCHAIN_PASSWORD" build.keychain

    printf '%s' "$P12_BASE64" | python3 -c 'import base64,sys; sys.stdout.buffer.write(base64.b64decode(sys.stdin.read()))' > "$RUNNER_TEMP/cert.p12"
    security import "$RUNNER_TEMP/cert.p12" -k build.keychain -P "$P12_PASSWORD" -T /usr/bin/codesign
    security set-key-partition-list -S apple-tool:,apple: -s -k "$KEYCHAIN_PASSWORD" build.keychain

    mkdir -p "$HOME/Library/MobileDevice/Provisioning Profiles"
    printf '%s' "$PROFILE_BASE64" | python3 -c 'import base64,sys; sys.stdout.buffer.write(base64.b64decode(sys.stdin.read()))' > "$HOME/Library/MobileDevice/Provisioning Profiles/eRhema.mobileprovision"
```

```bash
xcodebuild archive \
  -project ios/eRhema.xcodeproj \
  -scheme eRhema \
  -configuration Release \
  -destination 'generic/platform=iOS' \
  -archivePath "$RUNNER_TEMP/eRhema.xcarchive" \
  DEVELOPMENT_TEAM="$TEAM_ID" \
  CODE_SIGN_STYLE=Manual \
  PROVISIONING_PROFILE_SPECIFIER="$PROFILE_NAME" \
  CODE_SIGN_IDENTITY="Apple Distribution" \
  MARKETING_VERSION="$VERSION_NAME" \
  CURRENT_PROJECT_VERSION="$BUILD_NUMBER"

xcodebuild -exportArchive \
  -archivePath "$RUNNER_TEMP/eRhema.xcarchive" \
  -exportPath "$RUNNER_TEMP/export" \
  -exportOptionsPlist ios/ExportOptions.plist
```

清理：

```yaml
- name: Cleanup keychain
  if: always()
  run: |
    security delete-keychain build.keychain || true
    rm -f "$RUNNER_TEMP/cert.p12" "$HOME/Library/MobileDevice/Provisioning Profiles/eRhema.mobileprovision" || true
```

注意：

- 不要把 `P12_BASE64`/密码打印到日志；不要在命令行参数里直接写密码；GitHub Secrets 会自动掩码，但仍要避免 `echo`。
- macOS 的 `base64` 是 BSD 版本，`-d`/`--decode` 不一定可用；用 `python3` 解码最稳。
- 免费 Apple ID 不能自动产出可分发的签名 IPA；方案 C 需要付费开发者账号。
- ad-hoc/App Store 的导出方法不同：`ExportOptions.plist` 的 `method` 用 `ad-hoc` 或 `app-store-connect`（Xcode 版本不同可能用 `app-store`，以 `xcodebuild -help`/当前 Xcode 为准）。
- 如果证书过期/被撤销，CI 会失败；在 Release notes 标注有效期，提前更新 Secrets。

### 4.7 关键 YAML 骨架（未签名默认）

```yaml
name: ios-ci

on:
  push:
    branches: [main]
    tags: ["v*"]
  pull_request:
  workflow_dispatch:

permissions:
  contents: read

concurrency:
  group: ios-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build-unsigned:
    if: ${{ !startsWith(github.ref, 'refs/tags/v') }}
    runs-on: macos-15
    timeout-minutes: 30
    steps:
      - uses: actions/checkout@v4

      - name: Show Xcode version
        run: xcodebuild -version

      - name: Build unsigned archive
        run: |
          set -euo pipefail
          xcodebuild \
            -project ios/eRhema.xcodeproj \
            -scheme eRhema \
            -configuration Release \
            -sdk iphoneos \
            -destination 'generic/platform=iOS' \
            -archivePath "$RUNNER_TEMP/eRhema.xcarchive" \
            MARKETING_VERSION="0.0.${GITHUB_RUN_NUMBER}" \
            CURRENT_PROJECT_VERSION="${GITHUB_RUN_NUMBER}" \
            CODE_SIGNING_ALLOWED=NO \
            CODE_SIGNING_REQUIRED=NO \
            CODE_SIGN_IDENTITY="" \
            ONLY_ACTIVE_ARCH=NO \
            -resultBundlePath "$RUNNER_TEMP/eRhema.xcresult" \
            archive

      - name: Package unsigned IPA
        run: |
          set -euo pipefail
          APP="$RUNNER_TEMP/eRhema.xcarchive/Products/Applications/eRhema.app"
          test -d "$APP"
          mkdir -p "$RUNNER_TEMP/ipa/Payload"
          cp -R "$APP" "$RUNNER_TEMP/ipa/Payload/"
          cd "$RUNNER_TEMP/ipa"
          zip -qry eRhema-unsigned.ipa Payload
          shasum -a 256 eRhema-unsigned.ipa > SHA256SUMS.txt

      - uses: actions/upload-artifact@v4
        with:
          name: ios-unsigned-${{ github.run_id }}
          path: |
            ${{ runner.temp }}/ipa/eRhema-unsigned.ipa
            ${{ runner.temp }}/ipa/SHA256SUMS.txt
            ${{ runner.temp }}/eRhema.xcresult
          if-no-files-found: error
          retention-days: 14

  release:
    if: startsWith(github.ref, 'refs/tags/v')
    runs-on: macos-15
    timeout-minutes: 30
    permissions:
      contents: write
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0

      - name: Resolve version
        id: ver
        shell: bash
        run: |
          set -euo pipefail
          VERSION_NAME="${GITHUB_REF_NAME#v}"
          CORE="${VERSION_NAME%%-*}"
          if [[ ! "${CORE}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
            echo "version must be X.Y.Z: ${VERSION_NAME}" >&2
            exit 1
          fi
          IFS=. read -r MAJOR MINOR PATCH <<< "$CORE"
          MAJOR=$((10#${MAJOR})); MINOR=$((10#${MINOR})); PATCH=$((10#${PATCH}))
          if (( MINOR > 99 || PATCH > 99 )); then
            echo "minor/patch must be <= 99" >&2
            exit 1
          fi
          BUILD=$((MAJOR * 10000 + MINOR * 100 + PATCH))
          echo "name=${VERSION_NAME}" >> "$GITHUB_OUTPUT"
          echo "build=${BUILD}" >> "$GITHUB_OUTPUT"

      - name: Verify tag is new
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          if gh release view "${GITHUB_REF_NAME}" >/dev/null 2>&1; then
            echo "Release ${GITHUB_REF_NAME} already exists" >&2
            exit 1
          fi

      - name: Build unsigned archive
        run: |
          set -euo pipefail
          xcodebuild \
            -project ios/eRhema.xcodeproj \
            -scheme eRhema \
            -configuration Release \
            -sdk iphoneos \
            -destination 'generic/platform=iOS' \
            -archivePath "$RUNNER_TEMP/eRhema.xcarchive" \
            MARKETING_VERSION="${{ steps.ver.outputs.name }}" \
            CURRENT_PROJECT_VERSION="${{ steps.ver.outputs.build }}" \
            CODE_SIGNING_ALLOWED=NO \
            CODE_SIGNING_REQUIRED=NO \
            CODE_SIGN_IDENTITY="" \
            ONLY_ACTIVE_ARCH=NO \
            -resultBundlePath "$RUNNER_TEMP/eRhema.xcresult" \
            archive

      - name: Package unsigned IPA
        run: |
          set -euo pipefail
          APP="$RUNNER_TEMP/eRhema.xcarchive/Products/Applications/eRhema.app"
          test -d "$APP"
          mkdir -p "$RUNNER_TEMP/ipa/Payload"
          cp -R "$APP" "$RUNNER_TEMP/ipa/Payload/"
          cd "$RUNNER_TEMP/ipa"
          zip -qry "eRhema-${{ steps.ver.outputs.name }}-unsigned.ipa" Payload
          shasum -a 256 "eRhema-${{ steps.ver.outputs.name }}-unsigned.ipa" > SHA256SUMS.txt

      - uses: actions/upload-artifact@v4
        with:
          name: ios-release-${{ steps.ver.outputs.name }}-${{ github.run_id }}
          path: |
            ${{ runner.temp }}/ipa/*.ipa
            ${{ runner.temp }}/ipa/SHA256SUMS.txt
            ${{ runner.temp }}/eRhema.xcresult
          if-no-files-found: error
          retention-days: 14

      - name: Create GitHub Release
        uses: softprops/action-gh-release@v2
        with:
          tag_name: ${{ github.ref_name }}
          name: eRhema iOS ${{ steps.ver.outputs.name }} (unsigned)
          generate_release_notes: true
          fail_on_unmatched_files: true
          files: |
            ${{ runner.temp }}/ipa/*.ipa
            ${{ runner.temp }}/ipa/SHA256SUMS.txt

      - name: Upload diagnostics on failure
        if: failure()
        uses: actions/upload-artifact@v4
        with:
          name: ios-diagnostics-${{ github.run_id }}
          path: |
            ${{ runner.temp }}/eRhema.xcresult
          if-no-files-found: ignore
          retention-days: 7
```

> 这是骨架，不是最终实现。实际落地时：把 action 固定到 SHA；`release` job 只保留必要权限；macOS runner 版本与 Xcode 路径按仓库实际可用版本固定；未签名/签名拆分到不同 workflow 或 job。

### 4.8 ExportOptions.plist（签名时）

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
  <key>method</key>
  <string>ad-hoc</string>
  <key>teamID</key>
  <string>YOUR_TEAM_ID</string>
  <key>signingStyle</key>
  <string>manual</string>
  <key>compileBitcode</key>
  <false/>
  <key>provisioningProfiles</key>
  <dict>
    <key>io.github.iyaoyaoo.erhema.ios</key>
    <string>eRhema Ad Hoc Profile</string>
  </dict>
</dict>
</plist>
```

- App Store 导出把 `method` 改为 `app-store-connect`（或当前 Xcode 支持的值）；上传 App Store Connect 用 `xcrun altool`/`notarytool`？iOS 用 `xcrun altool --upload-app` 或 Transporter；v1 不做 App Store，不展开。
- `compileBitcode` 已弃用，可去掉；保留仅为兼容旧 Xcode。

### 4.9 Secrets 清单（仅签名时需要）

| Secret | 用途 | 备注 |
|---|---|---|
| `IOS_CERT_P12_BASE64` | 签名证书 `.p12` 的 Base64 | 本地导出，勿提交 |
| `IOS_CERT_PASSWORD` | `.p12` 密码 | 高敏感 |
| `IOS_PROVISIONING_PROFILE_BASE64` | `.mobileprovision` 的 Base64 | 与 Bundle ID 匹配 |
| `IOS_TEAM_ID` | Apple Team ID | 通常非敏感 |
| `IOS_PROFILE_NAME` | 描述文件名称 | 与 Xcode 中一致 |
| `APPSTORE_ISSUER_ID` / `APPSTORE_KEY_ID` / `APPSTORE_PRIVATE_KEY` | App Store Connect API Key（可选） | 仅自动签名/上传时需要 |

本地导出证书示例（不记录真实密码）：

```bash
# 从钥匙串导出 .p12（在 Keychain Access 中导出也可以）
security export -k login.keychain -t identities -f pkcs12 -o cert.p12
base64 -i cert.p12 | tr -d '\n' > cert.b64
gh secret set IOS_CERT_P12_BASE64 --repo iYaoyaoo/bible_tjc_org < cert.b64
```

### 4.10 tag 触发 Release 的流程

1. 合并到 `main`，确认未签名构建通过。
2. 更新版本/变更说明；创建 tag：`git tag v1.0.0 && git push origin v1.0.0`（**本次规划不执行**）。
3. tag workflow：校验版本、校验 Release 不存在、构建未签名 IPA、生成 SHA256、创建 GitHub Release。
4. 下载 IPA，用 AltStore/Sideloadly 在至少两台真机安装；校验版本号与 SHA256。
5. 如需回滚：保留上一版 Release；不要删除 tag；发新 patch 版本。
6. 如启用签名 job：确认证书有效期；到期前更新 Secrets；Release notes 标注签名方式与有效期。

### 4.11 失败诊断与产物

- 使用 `-resultBundlePath` 产出 `.xcresult`；失败时上传。
- 上传 `xcodebuild` 完整日志（不要 `-quiet` 到没有任何信息）；`xcodebuild -showBuildSettings` 可帮助定位签名/版本。
- 未签名失败常见原因：scheme 不存在、Xcode 版本不匹配、Swift 版本、`CODE_SIGNING_ALLOWED` 未传、`Payload` 路径错误、`Info.plist` 缺字段。
- 签名失败常见原因：p12 密码错、profile 与 Bundle ID 不匹配、证书过期、keychain 未解锁、`set-key-partition-list` 缺失、`ExportOptions.plist` 的 method/teamID 错。
- 产物命名包含版本与 run id；`SHA256SUMS.txt` 一起上传。

### 4.12 与 Android CI 的差异

| 维度 | Android | iOS |
|---|---|---|
| Runner | `ubuntu-latest` | `macos-15`（分钟数 10x） |
| 构建工具 | Gradle | `xcodebuild` |
| 未签名产物 | 可直接安装的 debug APK | 不能直接安装的未签名 IPA，需要重签 |
| 签名材料 | keystore + 4 个 Secrets | p12 + mobileprovision + Secrets（可选） |
| 发版 | tag → Release APK | tag → Release 未签名 IPA |
| 失败诊断 | Gradle reports | `.xcresult` + 构建日志 |

### 4.13 本地签名 vs CI 签名的取舍

- **本地签名**更适合本项目：证书不出本机、不需要把 p12 放 GitHub Secrets、可以随时改 Bundle ID/设备；缺点是每次发版要手动导出/上传。
- **CI 签名**适合有付费账号、设备列表稳定、需要自动化的场景；必须接受 Secrets 管理和证书过期维护。
- **只出未签名 IPA** 是成本最低、最符合“非官方/自用”的默认方案；文档要把“如何自签”写清楚，否则用户拿到 IPA 装不上。

---

## 5. 工程方案

### 5.1 技术选型

**推荐：Swift + UIKit，单个 `WebViewController` + 单个主 `WKWebView`，程序化 UI。**

理由：

1. WKWebView 的 `navigationDelegate`/`uiDelegate`/`WKScriptMessageHandler`/safe area/状态栏控制都是 UIKit 原生能力；UIKit 最直接。
2. SwiftUI 的 `UIViewRepresentable` 也能包 WKWebView，但会增加 Coordinator/状态同步/手势冲突的间接层；对本项目没有收益。
3. 不引入跨端框架：与 Android 方案一致，壳层只做 WebView 配置、系统集成、CI；跨端框架会引入运行时、插件、升级负担，且不解决 WKWebView 的固有限制。
4. 单 VC + 单 WKWebView 可以用“一个文件 + 一个设置页 + 一个桥”解释清楚，符合范围控制。

### 5.2 目录结构（规划）

```text
bible_tjc_org/
├── app/...、build.gradle.kts、settings.gradle.kts（现有 Android，不动）
├── docs/
│   ├── plan.md
│   └── ios-plan.md
├── ios/
│   ├── eRhema.xcodeproj
│   └── eRhema/
│       ├── AppDelegate.swift
│       ├── SceneDelegate.swift
│       ├── WebViewController.swift
│       ├── WebViewFactory.swift        # 配置、UA、App-Bound Domains 开关
│       ├── PageBridge.swift            # WKScriptMessageHandler：theme/scroll/download
│       ├── SettingsViewController.swift
│       ├── Prefs.swift                 # UserDefaults
│       ├── Resources/
│       │   ├── error.html
│       │   ├── t2s.txt                 # 与 Android 同一份
│       │   └── page-fix.js             # 与 Android assets/page-fix.js 共用
│       ├── Assets.xcassets
│       └── Info.plist
├── ios/ExportOptions.plist
├── .github/workflows/ios.yml
└── README.md（补充 iOS 构建/自签说明）
```

原则：**单 target、单 VC、单主 WKWebView**；不拆 feature 模块，不引入 DI/数据库/网络库。

### 5.3 功能对照清单：1:1 / 换实现 / 砍掉

| 功能 | 移植结论 | iOS 实现要点 |
|---|---|---|
| 加载站点 | 1:1 | `WKWebView.load(URLRequest)`；同 URL |
| 单 WebView | 1:1 | 单 VC + 单 WKWebView |
| 返回 | 换实现 | `allowsBackForwardNavigationGestures` + 可见返回按钮；弹窗优先关闭 |
| 外链 | 换实现 | `SFSafariViewController` 优先；`UIApplication.open` 备选 |
| `window.open` | 换实现 | `WKUIDelegate.createWebViewWith`；外域直接 Safari |
| 下载 | 换实现 + 降级 | `WKDownload`；blob 兜底 Safari；无 DownloadManager |
| 文件上传 | 换实现 | `runOpenPanelWith` + `UIDocumentPicker` |
| 错误页/429 | 换实现 + 需实测 | 本地 error.html；允许挑战页执行；Safari 出口 |
| 边到边/安全区 | 换实现 + 需实测 | 全屏 WKWebView + `.never` + safeAreaLayoutGuide |
| 顶部工具条贴顶 | 1:1（需调整） | 复用 JS，但 iOS 不要盲抄 `72px`/env 归零 |
| header 不透明 | 可能不需要 | iOS 支持 backdrop-filter；先不注入，实测再决定 |
| 品牌隐藏 | 1:1 | 复用同一份 JS；法律风险不因隐藏消失 |
| 快捷菜单 | 换实现 | 浮动 `UIButton` + `UIMenu` |
| 回到顶部 | 1:1 | 同一份滚动脚本 + 消息桥 + 浮动按钮 |
| 繁转简 | 1:1 | 同一份 `t2s.txt` + 转换脚本；默认开 |
| UA 设置 | 换实现 + 需实测 | `customUserAgent`；重建 WebView；校验/持久化/免责声明 |
| 主题/状态栏 | 换实现 | 消息桥 + `preferredStatusBarStyle` |
| 分享 | 1:1 | `UIActivityViewController`；iPad popover |
| 关于 | 1:1 | `UIAlertController`/设置页 |
| 桌面快捷方式 | 1:1 | `UIApplicationShortcutItems` |
| 生命周期 | 差异小 | Scene 生命周期；WKWebView 自持久化；无 flush |
| 下载通知权限 | 砍掉 | iOS 不需要 |
| WebView 调试 | 1:1 | Safari Web Inspector；`isInspectable` 仅 debug |
| 后台音频/锁屏 | 砍掉/降级 | 前台播放；不承诺后台/锁屏；不做 MediaSession |
| 离线全量圣经 | 降级/不做 | 不承诺；SW 仅在 app-bound 方案下可能 |
| Google 登录 | 降级 | WKWebView 被 Google 拒绝；不做硬验收 |
| blob 下载 | 降级/后续 | v1 兜底 Safari；后续 JS 桥（大文件谨慎） |
| 原生账号/笔记同步 | 砍掉 | 超出最小壳 |
| PWA 安装提示 | 砍掉 | WKWebView 不支持 |

### 5.4 JS 资源复用（关键）

**目标**：Android 与 iOS 共用同一份 `page-fix.js`（Android 侧位于 `app/src/main/assets/page-fix.js`）和 `t2s.txt`，避免两套逻辑漂移。

**复用方式**：

1. 把 Android `app/src/main/assets/page-fix.js` 复制到 `ios/eRhema/Resources/page-fix.js`；Android 已从 assets 读取同一份逻辑。
2. `t2s.txt` 直接复制一份到 iOS bundle；保持两行格式：第一行繁体字表、第二行简体字表，长度一致。
3. iOS 在 `WKUserScript` 的 `atDocumentEnd` 注入一个**很薄的适配层**，把 Android 的 `window.ErhemaTheme/ErhemaScroll` 映射到 `window.webkit.messageHandlers`；`page-fix.js` 本身不改。
4. 繁转简开关：开启时注入 `window.__erhemaT2S=true;` + `window.__erhemaT2SMap=[...]` + `page-fix.js`；关闭时只注入 `window.__erhemaT2S=false;` + `page-fix.js`。与 Android 的 `onPageFinished` 逻辑一致。
5. 错误页不注入繁转简/页面修复；错误页是本地 HTML，保持简单。
6. SPA 路由变化：`page-fix.js` 已用 `MutationObserver` 处理品牌隐藏/转换/主题；iOS 不需要额外路由钩子。
7. 注入范围：`forMainFrameOnly: true`；弹窗 WebView 若加载站内页面，也注入同一份；外域弹窗不注入。
8. 安全：`WKScriptMessageHandler` 校验 `frameInfo.securityOrigin.host`；只接受 `bible.tjc.org`/`www.bible.tjc.org`/本地错误页；不执行任意消息。

**安全区差异（必须参数化）**：

- Android 的脚本把 `html` 的 `padding-top` 归零、`scroll-padding-top:72px`，前提是原生已经加了 top inset。
- iOS 如果采用“全屏 WKWebView + 站点 env”方案，**不要**执行 top 归零；否则站点会以为没有安全区，header 可能顶到状态栏下。
- 建议把脚本中的 `72px` 改成可配置值/由 Swift 注入的 CSS 变量；或者 iOS 复用脚本时只启用“品牌隐藏/繁转简/回顶/主题”，把“顶部归零/header 不透明”拆成可选片段。
- 结论：**同一份资源，但用开关控制 top-fix/header-fix 片段**；不要为了复用而强行让 iOS 接受 Android 的布局假设。

**header/backdrop-filter**：

- iOS 对 `-webkit-backdrop-filter` 支持较好；先不注入 Android 的“header 不透明、关闭 backdrop-filter”修复。
- 真机看默认效果；只有确实出现透底/模糊异常，才开启该片段；并记录是站点样式问题还是 WKWebView 合成问题。

### 5.5 设置项与入口

**入口**：

- 右侧半透明浮动把手（三点/省略号），点击弹 `UIMenu`：UA 设置、浏览器、刷新、繁转简开关、分享、关于。
- iPhone 长按桌面图标：`UIApplicationShortcutItems` 提供 UA 设置/浏览器/刷新/分享/关于；在 `SceneDelegate` 处理 `UIApplicationShortcutItem`。
- 关于页/设置页显示版本号、非官方声明、站点地址、原作者说明。

**UA 设置页**：

- 模式：默认（WKWebView）/ 桌面版（Safari 预设）/ 自定义。
- 桌面预设建议用桌面 Safari UA，而不是桌面 Chrome UA：在 iOS 上声称 Chrome 但实际是 WebKit，可能触发站点的浏览器分支/Google 误判。若要与 Android 完全对齐，可额外提供“桌面 Chrome（兼容预设）”，但默认桌面预设用 Safari。
- 显示当前实际 UA（只读、可复制）；应用/恢复默认；错误提示；免责声明（与 Android 同文案）。
- 应用后重建 WKWebView 并重载当前 URL；提示“未提交输入可能丢失、登录可能中断”。
- 持久化：`UserDefaults` 存 `ua_mode`/`ua_custom`/`convert_t2s`；启动首屏前应用，避免二次重载。

**繁转简开关**：

- 放在快捷菜单第一层，默认开；切换后 `reload()`；Toast/提示“已开启/关闭”。
- 与 Android 一致：仅作用于页面文本，跳过输入框/代码块；不转换 URL。

### 5.6 版本号与签名管理

- Bundle ID：建议 `io.github.iyaoyaoo.erhema.ios`（避免与 Android/官方冲突）；上架前需在 App Store Connect 唯一。
- Display Name：`eRhema (Unofficial)` 或 `eRhema 非官方`（注意 iOS 桌面名称长度）。
- `CFBundleShortVersionString`：tag `v1.2.3` → `1.2.3`。
- `CFBundleVersion`：`major*10000 + minor*100 + patch`，必须单调递增；debug 可用 `GITHUB_RUN_NUMBER`，但 release 用 tag 映射。
- 签名材料：本地 `~/.local/share/erhema/ios/`（p12/profile），加入 `.gitignore`；CI 只用 Secrets；仓库不存证书/密码/Apple ID。
- `.gitignore` 增加：`ios/build/`、`DerivedData/`、`*.xcarchive`、`*.ipa`、`*.p12`、`*.mobileprovision`、`*.cer`、`ExportOptions.local.plist`。

### 5.7 Info.plist / Entitlements / 隐私

**Info.plist（建议）**：

- `CFBundleDisplayName`、`CFBundleIdentifier`、`CFBundleShortVersionString`、`CFBundleVersion`。
- `UILaunchScreen`（iOS 14+）或 LaunchScreen storyboard；不要空白。
- `UISupportedInterfaceOrientations` / `~ipad`。
- `UIRequiresFullScreen = false`（允许 iPad 分屏）；`UIApplicationSupportsMultipleScenes = false`（v1 单窗口）。
- `ITSAppUsesNonExemptEncryption = false`（HTTPS 豁免；按 Apple 问卷如实填写）。
- `WKAppBoundDomains`：**v1 不添加**；若走离线方案再加，最多 10 个。
- `NSCameraUsageDescription`/`NSPhotoLibraryUsageDescription`：只有实现拍照/相册上传时才加；否则不加。
- `UIBackgroundModes`：v1 不加 `audio`；不承诺后台播放。
- `UIApplicationShortcutItems`：快捷入口。
- `UIFileSharingEnabled` / `LSSupportsOpeningDocumentsInPlace`：如果希望下载文件在“文件”App 可见，可加；否则用分享/存储到文件。
- `NSAppTransportSecurity`：不要 `NSAllowsArbitraryLoads`；站点是 HTTPS。
- `NSPrivacyTracking = false`（如做 Privacy Manifest）。

**Entitlements**：

- v1 不需要特殊 entitlement（无 push、无 associated domains、无 background audio、无 App Groups）。
- 如果未来做 ad-hoc/App Store，签名时用对应 profile 的 entitlements；不要手写不匹配的 entitlement，否则安装失败。

**Privacy Manifest（仅上架需要）**：

- `PrivacyInfo.xcprivacy`：`NSPrivacyTracking=false`；`NSPrivacyCollectedDataTypes` 按实际；`NSPrivacyAccessedAPITypes` 至少覆盖 `UserDefaults`（CA92.1）等 required-reason API。
- 侧载不强制，但加上不会有害；如果使用 `UserDefaults`，上架时必须声明。

### 5.8 最低系统与设备

- 建议 `IPHONEOS_DEPLOYMENT_TARGET = 15.0`；`TARGETED_DEVICE_FAMILY = "1,2"`。
- 真机覆盖：iPhone 刘海/灵动岛、iPhone SE（无刘海）、iPad（分屏/旋转）。
- 模拟器只用于 UI 快速检查，不作为通过标准；WKWebView/证书/音频/下载必须真机。

### 5.9 v1 验收标准

- `xcodebuild` 未签名 archive 成功；CI 产出未签名 IPA，`Payload/eRhema.app` 结构正确。
- AltStore/Sideloadly 在至少两台真机安装成功；启动不崩溃；版本号与 tag 一致。
- 默认 UA/桌面预设/自定义可切换；重启后保持；非法输入被拒绝；空值回退默认；恢复默认可用；切换后重载/重建生效；免责声明可见。
- 站点能加载；若 429，能明确跳 Safari；阅读/搜索/音频可用；外链在 SFSafariViewController 打开；返回手势/按钮符合预期。
- 繁转简默认开、可关；品牌隐藏生效；回顶按钮在滚动后出现并可回顶；快捷菜单可用。
- 错误页/无网可用；429/403 有出口；下载/分享/文件选择器在可用场景不崩溃。
- 深色/浅色、安全区、刘海、iPad 分屏/旋转无明显遮挡；状态栏图标颜色随页面明暗变化。
- 仓库无证书/密码/Token；CI 日志无 Secrets；失败可下载 `.xcresult`/日志。

---

## 6. 风险与阻碍

### 6.1 分发/审核

| 风险 | 触发信号 | 影响 | 应对/降级 |
|---|---|---|---|
| 4.2 最低功能拒审 | App Review 说“repackaged website”/“not app-like” | 无法上架 | 不走 App Store；若必须，增加原生差异化功能并做授权 |
| 5.2.1 知识产权 | 要求提供站点/品牌授权 | 拒审/下架 | 非官方声明不够；需书面授权；否则只私自分发 |
| 5.2.2 第三方服务条款 | 站点条款禁止封装 | 拒审 | 取得许可；否则不公开分发 |
| 中国区 ICP | App Store Connect 缺少 ICP | 中国区不可上架 | 只做侧载；或完成备案（个人难） |
| 账号删除/隐私 | 有登录入口但无删除账号 | 拒审 | v1 不做登录；或提供删除说明 |
| TestFlight Beta 审核 | 外部测试被拒 | 无法外部测试 | 仅内部测试；或走 ad-hoc/自签 |
| 企业账号资格 | 无 D-U-N-S/500 员工 | 无法申请 | 不使用企业账号 |

### 6.2 运行时/站点

| 风险 | 触发信号 | 影响 | 应对/降级 |
|---|---|---|---|
| Vercel 429 拦截 WKWebView | 页面停留挑战页/429 | 应用不可用 | 真机 Spike 优先；失败用 SFSafariViewController 兜底；不伪装 UA、不破解 |
| Google 登录被拒 | `disallowed_useragent`/空白 | 账户功能不可用 | v1 不做硬验收；提示用 Safari；不注入/不改 UA 绕过 |
| OAuth Cookie 不共享 | Safari 登录成功，App 仍未登录 | 笔记/书签不可用 | 明确提示；不承诺同步；未来需站点原生 OAuth |
| Service Worker 不可用 | `navigator.serviceWorker` undefined | 离线/缓存差异 | v1 接受；若必须离线，评估 App-Bound Domains 并接受导航限制 |
| App-Bound Domains 导航失败 | `navigationAppBoundDomain` | 外链/挑战重定向失败 | 拦截并外部打开；列表最多 10 个；不确定的挑战域名不要硬加 |
| ITP 7 天清理 | 登录/离线包消失 | 体验下降 | 接受；提示重新登录/下载；不写私有 Cookie |
| 下载 blob 失败 | `WebKitBlobResource` | 导出失败 | 兜底 Safari；后续 JS 桥（限制大小） |
| 文件上传不弹 | `runOpenPanelWith` 未触发 | 无法上传 | 检查站点是否有 input file；实现 delegate；不申请无关权限 |
| `window.open` 无反应 | 未实现 `createWebViewWith` | 分享/导出失败 | 实现 delegate；外域直接 Safari |
| 音频后台停止 | 切后台/锁屏无声 | 体验差异 | 前台播放；不承诺后台；如需后台另立项目 |
| 静音开关 | 打开静音后无音频 | 用户误判 | 提示检查静音开关；实测 `AVAudioSession` 行为 |
| 安全区重复计算 | header 悬浮/内容被挡 | 排版错误 | 全屏 + `.never` + 站点 env；或原生 inset + 归零；二选一，真机验证 |
| header 透底 | 半透明/模糊异常 | 视觉问题 | 先不注入；实测后再用最小 CSS 覆盖 |
| 深色模式不同步 | 状态栏图标看不清 | 可读性 | 消息桥读取背景色；`preferredStatusBarStyle`；`underPageBackgroundColor` |
| 字体缺失/排版 | 字体回退/行高异常 | 阅读体验 | 不覆盖站点 CSS；反馈站点；接受系统字体 |
| iPad 分屏/旋转 | 布局错位/按钮遮挡 | 体验差 | safe area + Auto Layout；真机测试；禁用固定像素 |
| Web 进程崩溃 | 白屏/`didTerminate` | 页面丢失 | 自动 reload；记录次数；不要无限循环 |
| 站点改版 | 路由/登录/样式变化 | 壳功能失效 | 只做通用 WebView 配置；不硬编码 DOM；错误页可诊断 |
| 与官方 App/IP 冲突 | 名称/图标/内容相似 | 法律/商店风险 | 自有 Bundle ID；非官方声明；不公开分发；使用 logo 前取得授权 |

### 6.3 构建/签名

| 风险 | 触发信号 | 影响 | 应对 |
|---|---|---|---|
| macOS runner 分钟数不足 | 构建排队/额度耗尽 | 无法发版 | 只在 tag 跑 macOS；减少矩阵；本地 Mac 备选 |
| Xcode 版本漂移 | `xcodebuild` 失败/不识别 API | 构建失败 | 固定 `macos-15` + Xcode 路径；升级单独 PR |
| 未签名 IPA 装不上 | 用户直接安装失败 | 投诉 | Release 说明写清“需自签”；提供 AltStore/Sideloadly 步骤 |
| 免费签名 7 天过期 | App 打不开 | 无法使用 | AltServer 自动续签；或付费 ad-hoc；文档提前说明 |
| 证书/描述文件过期 | CI 签名失败/安装失败 | 发版失败 | 记录到期日；提前更新 Secrets；Release notes 标注 |
| profile/Bundle ID 不匹配 | 签名/安装失败 | 无法安装 | 校验 Bundle ID、Team ID、profile 名称；`xcodebuild -showBuildSettings` |
| p12 密码/keychain 错误 | `security import` 失败 | 签名失败 | 本地先验证 p12；`set-key-partition-list`；不要 `echo` 密码 |
| Secrets 泄漏 | 日志出现密码/证书 | 严重安全风险 | GitHub Secrets 掩码；不打印；PR 不接触 Secrets；清理临时文件 |
| 私有仓库 Actions 额度 | 构建停止 | 无法发版 | 只在 tag 跑 macOS；缓存；本地构建备选 |
| 中国网络访问 Apple 服务 | 登录/下载失败 | 无法签名/安装 | 需可访问 Apple ID/开发者服务；侧载本身也需要 Apple 服务器签发证书；无代理方案 |

### 6.4 中国大陆网络与合规

- Apple ID/开发者门户/TestFlight 在中国大陆通常可访问，但可能慢/需要验证；免费签名仍需 Apple 服务器签发证书。
- App Store 中国区需要 ICP 备案；侧载不受此限制（但用户仍需 Apple ID 签名）。
- Google 登录/Google Docs/Google Fonts 在中国大陆可能不可达；站点若依赖这些资源，部分功能会缺失；壳不内置代理。
- `bible.tjc.org` 由 Vercel 边缘托管，国内可达性/速度需实测；失败时用 Safari/系统浏览器。
- 不要把“绕过网络限制”作为产品功能；不内置 VPN/代理。

---

## 7. 自省机制与阶段门禁

### 7.1 范围冻结

**v1 只允许**：

- 一个 iOS target、一个 `WebViewController`、一个主 `WKWebView`、一个设置页/弹窗、一个消息桥。
- 复用 Android 的 `t2s.txt` 与 `page-fix.js`；不重写站点。
- 系统集成：外链、弹窗、下载、文件选择、分享、错误页、安全区、深色模式。
- CI：未签名 IPA + Release；签名可选。
- 文档：构建/自签/已知限制。

**v1 不允许**：

- App Store 上架/TestFlight 正式分发（除非另行授权/评审）。
- 原生账号/OAuth/笔记同步/支付/推送/TTS/后台音频/离线全量内容。
- 跨端框架/第三方网络库/数据库/DI。
- 修改站点、抓取/镜像、注入大段业务 JS、绕过 Vercel、默认伪造 UA。
- 把“隐藏品牌”当作“获得授权”。

### 7.2 每个阶段结束必须回答的固定问题

1. 当前工作是否仍在“最小 WKWebView 壳 + CI 未签名 IPA”范围内？
2. 是否引入了不必要的框架/依赖/权限/服务（Flutter/Capacitor/React Native/数据库/推送/统计 SDK 等）？
3. 是否擅自扩大了需求（App Store、原生账号、离线全量、后台播放、深链、多窗口）？
4. 新增代码是否仍能用“一个 VC + 一个主 WKWebView + 少量系统集成”解释？
5. 是否在**真机 iPhone + iPad**上验证了站点加载、返回、外链、音频、下载/弹窗中的关键路径？
6. 是否没有提交证书、描述文件、密码、Token、Apple ID？
7. 未签名 IPA 是否可复现、版本号单调、可回滚、可校验 SHA256？
8. 构建失败时，是否能从 `.xcresult`/日志定位到具体步骤？
9. UA 设置是否仍只是用户可控的兼容性开关？是否验证了默认/桌面/自定义、空值/非法输入、持久化、恢复默认、重建/重载，以及下载/弹窗继承？是否没有把它宣传为绕过 Vercel/登录限制的手段？
10. 如果启用了 App-Bound Domains，是否验证了导航限制、外链兜底、注入权限，以及它是否真的必要？

### 7.3 阶段门禁

| 阶段 | 门禁（必须通过才进入下一阶段） |
|---|---|
| Gate 0：Spike | 真机 iPhone + iPad 能打开站点；记录 429 是否发生、停留时长；记录默认 UA/桌面 UA 下表现；确认 Google 登录结果；确认音频可播；确认下载/弹窗/文件选择/分享/安全区/深色模式；记录 Service Worker 有无。**不写壳代码，只做验证与记录。** |
| Gate 1：最小壳 | 阅读/搜索/音频可用；返回/外链/错误页/429 出口正常；无崩溃；繁转简/品牌隐藏/回顶/快捷菜单可用；UA 设置持久化/校验/恢复默认/重建生效；iPhone + iPad 通过。 |
| Gate 2：打包 | CI 产出未签名 IPA；AltStore/Sideloadly 在至少两台真机安装成功；版本号与 tag 一致；SHA256 校验；失败可诊断。 |
| Gate 3：分发（可选） | 如走 ad-hoc：收集 UDID、profile 匹配、100 台上限、1 年有效期、无 Secrets 泄漏；如只出未签名 IPA：自签文档完整、7 天续签说明清楚。 |

### 7.4 叫停判据

出现以下任一情况，**停止继续加功能**，回到方案评审：

- 两台以上真机/两个以上 iOS 版本在 WKWebView 中始终被 Vercel 429 拦截，且 Safari 兜底也不可接受。
- Google 登录是硬需求，但 WKWebView 被 `disallowed_useragent` 拒绝，且没有站点/后端配合的原生 OAuth 方案。
- 离线/Service Worker 是硬需求，但 App-Bound Domains 的导航限制/挑战重定向/ITP 清理无法接受。
- 后台/锁屏音频是硬需求，而 WKWebView 无法稳定支持。
- 需要修改站点、抓取/镜像内容、注入大段 JS、默认伪造 UA、绕过安全挑战才能继续。
- 需要引入 Flutter/Capacitor/React Native 等框架，或把项目扩大为 App Store 正式产品。
- 未签名 IPA 无法在目标设备自签安装，且用户不接受付费 ad-hoc/本地 Xcode。
- CI 连续两次无法完成未签名构建/Release，且原因未定位。
- 需求扩展到支付、账号体系、推送、离线全量内容，但没有书面授权与独立评审。

### 7.5 变更控制

- 新增依赖：必须说明“不用它会缺什么”，且不能是框架级依赖；默认拒绝。
- 新增权限：必须说明用户可见收益与降级方案；默认不申请。
- 新增页面/功能：先写入“v1 范围外”清单，等壳稳定后再评审。
- 站点适配：只做通用 WebView 配置与系统集成；不为某个 DOM 结构写死逻辑；不把品牌隐藏脚本扩展成内容抓取。
- 每次提交前跑自检清单；不通过则不提交。

---

## 8. 实现阶段任务提示词（可直接复用）

```text
目标
在 /Users/ctpro/Downloads/bible_tjc_org/ios 实现一个“最小可用”的 iOS/iPadOS WKWebView 壳，并用 GitHub Actions 构建未签名 IPA、通过 GitHub Releases 发布。只做封装与发版，不改站点、不抓取内容、不上架 App Store。

范围（必须做）
1. Swift + UIKit，单 UIViewController + 单主 WKWebView；不引入 SwiftUI 包 WKWebView、不引入 Flutter/Capacitor/Cordova/React Native。
2. 最低 iOS 15.0；iPhone + iPad（TARGETED_DEVICE_FAMILY=1,2）；v1 单 Scene，允许 iPad 分屏/旋转，不做多窗口。
3. 启动加载 https://bible.tjc.org/home?lang=zhs（base URL 可配置）。
4. WKWebView 配置：JavaScript、DOM Storage、默认持久化 WKWebsiteDataStore、允许 inline media playback、需要用户手势播放、禁止任意明文/ATS 放宽；release 关闭 Web Inspector（isInspectable=false）。
5. 系统集成：
   - 返回：allowsBackForwardNavigationGestures + 可见返回按钮；弹窗优先关闭；不做双击退出。
   - 外链：bible.tjc.org 留在 WebView；其他 http/https 用 SFSafariViewController；mailto/tel 用 UIApplication.open；失败提示。
   - window.open/target=_blank：WKUIDelegate.createWebViewWith；站内用模态 WKWebView；外域直接 SFSafariViewController。
   - 下载：WKDownload + UIActivityViewController/UIDocumentPicker 存储或分享；blob 不支持时提示用 Safari；不假装成功。
   - 文件选择器：runOpenPanelWith + UIDocumentPickerViewController；不申请相册/相机权限，除非实测需要。
   - 错误页：本地 error.html；主框架失败/无网/5xx 显示；429/403 允许挑战页执行，给出“用 Safari 打开”出口；不无限自动重试。
   - 安全区：全屏 WKWebView + scrollView.contentInsetAdjustmentBehavior=.never；覆盖按钮用 safeAreaLayoutGuide；不重复计算 env(safe-area-inset-top)。
   - 深色/浅色：overrideUserInterfaceStyle 跟随系统；preferredStatusBarStyle 随页面背景；underPageBackgroundColor 减少白闪；不强制反色。
6. 复用 Android 资源：
   - 将 Android 的 `assets/page-fix.js` 复制到 `ios/eRhema/Resources/page-fix.js`；`t2s.txt` 原样复制。
   - 在 WKUserScript 的 atDocumentEnd 注入薄适配层，把 window.ErhemaTheme/ErhemaScroll 映射到 window.webkit.messageHandlers；page-fix.js 本身不改。
   - 繁转简默认开启；关闭时注入 window.__erhemaT2S=false；错误页不注入。
   - 顶部工具条/header 修复做成开关：iOS 默认不执行 Android 的 env 归零/不透明覆盖，真机确认有问题再启用；不要盲抄 72px。
   - 品牌隐藏保留；但不得据此宣称获得授权。
7. 快捷菜单：右侧半透明浮动按钮 + UIMenu，包含 UA 设置、浏览器、刷新、繁转简、分享、关于；iPhone 长按图标提供 UIApplicationShortcutItems。
8. 设置：UserDefaults 持久化 ua_mode/ua_custom/convert_t2s；UA 默认/桌面 Safari 预设/自定义；1–512 可打印 ASCII；拒绝空值/CR/LF/控制字符；空值回退默认；恢复默认；应用后重建 WKWebView 并重载；免责声明可见；不承诺通过 Vercel/Google 登录。
9. 关于：非官方声明、站点地址、版本号、原作者说明；不出现官方品牌误导。
10. 版本号：tag vX.Y.Z → CFBundleShortVersionString=X.Y.Z；CFBundleVersion=major*10000+minor*100+patch，单调递增；tag 不可重复发版。
11. CI：GitHub Actions macos-15（固定 Xcode）；push main/PR 构建未签名 IPA artifact；tag v* 构建未签名 IPA 并创建 GitHub Release，附 IPA + SHA256SUMS.txt + .xcresult；可选 p12/profile Secrets 签名 job，默认不启用；不使用 pull_request_target；release job 才给 contents: write。
12. 文档：README 补 iOS 构建、未签名 IPA、AltStore/Sideloadly 自签、7 天过期说明、已知限制。

禁止项
- 不修改、镜像、抓取、批量下载 bible.tjc.org 的内容；不绕过 Vercel 安全挑战；不默认自动伪装/伪造 UA；不把 UA 修改作为绕过 Vercel/登录限制的手段，不承诺改 UA 能通过校验/登录。
- 不注入大段业务 JS、不硬编码站点 DOM、不为单个页面写死逻辑。
- 不实现原生账号/OAuth/笔记同步/支付/推送/TTS/后台音频/离线全量圣经；不承诺登录/离线/后台播放一定可用。
- 不上架 App Store/TestFlight；不使用官方 Bundle ID/图标/名称对外分发；不公开分发。
- 不提交证书、描述文件、密码、Token、Apple ID；不 commit/push 除非用户明确要求。
- 不引入框架级依赖；不申请无关权限。

验收标准
- xcodebuild 未签名 archive 成功；CI 产出结构正确的未签名 IPA；tag Release 含 IPA + SHA256。
- AltStore/Sideloadly 在至少两台真机安装成功；启动不崩溃；版本号与 tag 一致。
- 默认 UA 下能进入站点；若 429，能明确用 Safari 打开；阅读/搜索/音频可用。
- 外链/返回/错误页/429 出口正常；下载/分享/文件选择器在可用场景不崩溃。
- 繁转简默认开、可关；品牌隐藏、回顶、快捷菜单、UA 设置持久化/校验/恢复默认/重建生效。
- 深色/浅色、安全区、刘海、iPad 分屏/旋转无明显遮挡。
- 仓库无证书/密码/Token；CI 日志无 Secrets；失败可下载 .xcresult/日志。

执行顺序
1. 先做真机 Spike（Gate 0）：iPhone + iPad；站点加载/429、Google 登录、音频、Service Worker、下载、文件选择、window.open、分享、安全区、深色模式；记录结果，不写壳代码。
2. Spike 通过后再搭 Xcode 工程骨架与主 WKWebView。
3. 完成系统集成、错误页、快捷菜单、繁转简/品牌隐藏/回顶、UA 设置。
4. 接入 CI：先未签名 IPA artifact，再 tag Release；签名可选。
5. 两台真机自签安装验收；输出简短报告；遇到 Gate 0/1/2/3 失败按自省清单暂停并回报。

遇到以下情况立即停止并回报
- 两台以上真机/两个以上 iOS 版本仍被 429 拦截，且 Safari 兜底不可接受。
- Google 登录是硬需求且 WKWebView 被 disallowed_useragent 拒绝。
- 离线/后台音频是硬需求，但 WKWebView 无法稳定支持。
- 需要默认自动伪装 UA、把 UA 修改作为绕过手段、绕开安全挑战或修改站点才能继续。
- 需要引入框架、上架 App Store 或扩大需求范围。
```

---

## 附录 A：当前证据摘要

```text
2026-12-09 本次只读探测
GET/HEAD https://bible.tjc.org/home?lang=zhs
HTTP/2 429
cache-control: private, no-store, max-age=0
content-type: text/html; charset=utf-8
server: Vercel
vary: Accept-Encoding
x-vercel-challenge-token: ...
x-vercel-id: sfo1::...
x-vercel-mitigated: challenge
date: Wed, 09 Dec 2026 09:26:07 GMT

用 iOS Safari 风格 UA 的 curl 仍返回 429：
Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15
(KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1
→ HTTP 429

说明：curl 不执行 JS/WASM，不能据此判断真实 WKWebView/Safari；真实 Safari
（Android 方案记录）可进入 /home?lang=zhs。应用真实响应头仍未知。
```

Android 基线（详见 [docs/plan.md](./plan.md) 与仓库源码）：

- `app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt`：WebView 配置、脚本注入调度、外链、弹窗、下载、错误页、返回、快捷菜单、主题/滚动桥、生命周期；页面脚本位于 `app/src/main/assets/page-fix.js`。
- `app/src/main/java/io/github/iyaoyaoo/erhema/AppPrefs.kt`：UA 模式/自定义值/繁转简开关、UA 校验。
- `app/src/main/java/io/github/iyaoyaoo/erhema/SettingsDialog.kt`：UA 设置 UI。
- `app/src/main/assets/t2s.txt`：繁转简字表（约 17.8 KB，两行等长）。
- `app/src/main/assets/error.html`：本地错误页。
- `.github/workflows/android.yml`：debug/tag release 流程。

---

## 附录 B：iOS Spike 清单（Gate 0，真机）

- [ ] iPhone（刘海/灵动岛）+ iPad 各至少一台；记录 iOS/iPadOS 版本、设备型号。
- [ ] 冷启动加载 `/home?lang=zhs`：是否出现 Vercel 挑战、停留时长、是否最终进入；记录默认 UA。
- [ ] 若 429：记录 UA、网络出口、Cookie；用 Safari 对照；不把改 UA 作为绕过手段。
- [ ] `navigator.userAgent` 默认值；`applicationNameForUserAgent`/`customUserAgent` 的影响（默认/桌面/自定义各测一次）。
- [ ] `typeof navigator.serviceWorker`、`getRegistrations()`；记录无 App-Bound 与有 App-Bound 的差异。
- [ ] 点击“使用 Google 登录”：记录是否 `disallowed_useragent`、是否弹窗、Safari 中是否可登录、App 内是否仍登录。
- [ ] 音频“聆听”：播放/暂停/切章/进度；切后台/锁屏/静音开关行为。
- [ ] 下载：http/https 文件；blob 导出；离线语言套件/有声圣经的真实机制；切后台是否暂停。
- [ ] 文件上传：是否有入口；`runOpenPanelWith` 是否触发；多选/取消。
- [ ] `window.open`/`target=_blank`：站内弹窗、外域弹窗、Google Docs 导出。
- [ ] 外链：tjc.org、Lockman.org；SFSafariViewController 与 UIApplication.open 的差异；返回 App 是否正常。
- [ ] 分享：App 菜单分享；站点 `navigator.share`/导出。
- [ ] 安全区：header 是否贴顶/悬浮/被状态栏遮挡；底部按钮是否被 home indicator 挡住；iPad 分屏/旋转。
- [ ] 深色模式：站点主题切换、状态栏图标、`underPageBackgroundColor`；header 半透明/backdrop-filter 是否正常。
- [ ] 字体/排版：简体/繁体、长经文、系统字体放大、Google Fonts 不可达时回退。
- [ ] Web 进程崩溃/内存警告：是否能自动恢复。
- [ ] 中国大陆网络（如适用）：Vercel、Google 登录/Docs/Fonts、Apple 服务可达性。
- [ ] 记录以上结果，更新本计划风险表；未通过 Gate 0 不进入实现。

---

## 附录 C：参考来源

**Android 基线**

- [docs/plan.md](./plan.md)
- 仓库源码：`app/src/main/java/io/github/iyaoyaoo/erhema/`、`app/src/main/assets/`、`.github/workflows/android.yml`

**WebKit / Apple**

- [App-Bound Domains | WebKit](https://webkit.org/blog/10882/app-bound-domains/)
- [Tracking Prevention in WebKit](https://webkit.org/tracking-prevention/)
- [WKWebView support for Service Workers（WebKit Bug 206741）](https://bugs.webkit.org/show_bug.cgi?id=206741)
- [WKWebView does not support blob: URLs in anchors with download（WebKit Bug 216918）](https://bugs.webkit.org/show_bug.cgi?id=216918)
- [WKWebView audio stops when app goes to background（WebKit Bug 203293）](https://bugs.webkit.org/show_bug.cgi?id=203293)
- [Introducing Safari View Controller（WWDC15，SFSafariViewController 共享 Safari Cookie）](https://developer.apple.com/videos/play/wwdc2015/504/)
- [WKError.navigationAppBoundDomain](https://developer.apple.com/documentation/webkit/wkerror/navigationappbounddomain)

**Google OAuth**

- [OAuth 2.0 for Desktop Apps（disallowed_useragent / WKWebView）](https://developers.google.com/identity/protocols/oauth2/native-app)

**Apple 分发**

- [Apple Developer Program（$99/年）](https://developer.apple.com/programs/)
- [Apple Developer Enterprise Program（$299/年）](https://developer.apple.com/programs/whats-included/)
- [TestFlight Overview（90 天、10,000 外部/100 内部）](https://developer.apple.com/help/app-store-connect/test-a-beta-version/testflight-overview)
- [App Review Guidelines（4.2 Minimum Functionality / 5.2 Intellectual Property）](https://developer.apple.com/app-store/review/guidelines/)
- [App Store Connect：ICP Filing Number Missing](https://developer.apple.com/help/app-store-connect/reference/app-and-submission-statuses)

**GitHub Actions**

- [GitHub Actions pricing update（2025-12-16 公告）](https://github.blog/changelog/2025-12-16-coming-soon-simpler-pricing-and-a-better-experience-for-github-actions/)
- [GitHub Actions minutes and billing（macOS 10x 说明）](https://dev.to/kalemi/github-actions-minutes-and-billing-explained-309n)
- [Are GitHub Actions free for private repositories?](https://www.warpbuild.com/answers/are-github-actions-free-for-private-repositories)

**侧载/签名**

- [Sideloadly FAQ（免费账号 7 天、3 个 App）](https://sideloadly.io/faq)
- [AltStore FAQ: App IDs（每 7 天 10 个 App ID）](https://faq.altstore.io/how-to-use-altstore/app-ids)

---

## 附录 D：本规划的明确边界

- 本文**没有**创建 Xcode 工程、没有写实现代码、没有修改 Android 代码、没有修改 README、没有 commit/push。
- 本文的“当前站点”结论以 2026-12-09 的只读探测与 Android 方案记录为准；429 导致未能获取应用真实 headers/HTML，实施前必须真机复核。
- 本文的 API 可用版本、分发价格/额度、GitHub Actions 计费为方案级信息；上线前以 Apple/GitHub 当前文档与账单页为准。
- 本文的“隐藏品牌”仅描述现有 Android 行为，不构成授权建议；公开分发/上架前必须取得站点方书面许可。
- 本文默认“非官方、私有、自用”；是否公开分发、是否上架、是否使用官方名称/图标，需独立评审与授权。
