# 架构与实现：eRhema 非官方 Android 封装

> 对应代码：`main` @ `a64afee`（tag `v0.2.3`）  
> 关联文档：[需求文档](./requirements.md) · [开发环境](./development.md) · [发版与 CI](./release-ci.md) · [进度与路线图](./progress.md)

## 1. 总览

一句话：**一个 `AppCompatActivity` + 一个主 `WebView` + 一段在页面加载完成后注入的修复脚本 + 两个 JS 桥。**

```text
┌─────────────────────────────────────────────────────────┐
│ MainActivity (AppCompatActivity)                        │
│                                                         │
│  root: FrameLayout  ← 系统栏/刘海 insets padding        │
│   ├── WebView (主)  ← 站点、Cookie、UA、下载、弹窗      │
│   ├── side_actions                                      │
│   │    ├── back_to_top (22×44dp, 淡入淡出)              │
│   │    └── quick_menu  (22×44dp, PopupMenu)             │
│   └── ProgressBar                                       │
│                                                         │
│  AppPrefs (SharedPreferences: ua_mode/ua_custom/...)    │
│  SettingsDialog (UA 单选 + 自定义输入 + 免责声明)       │
└─────────────────────────────────────────────────────────┘
        │ evaluateJavascript                ▲ @JavascriptInterface
        ▼                                   │
┌─────────────────────────────────────────────────────────┐
│ 页面（https://bible.tjc.org）                            │
│  pageFixScript: 顶部修复/品牌隐藏/滚动/繁转简/主题上报   │
│  window.ErhemaTheme / window.ErhemaScroll                │
└─────────────────────────────────────────────────────────┘
```

没有 ViewModel、Repository、数据库、网络库、DI、Compose。所有状态要么在 `AppPrefs`，要么在 WebView 自身。

## 2. 关键文件与职责

| 文件 | 职责 | 关键点 |
|---|---|---|
| [MainActivity.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt) | 唯一 Activity；WebView 配置、导航策略、弹窗、下载、上传、错误页、快捷菜单、回顶、主题、生命周期、注入脚本 | 990 行；`pageFixScript` 与桥是核心 |
| [AppPrefs.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/AppPrefs.kt) | UA 模式/自定义值/繁转简开关的持久化与校验 | `erhema_prefs`；`effectiveUa()`；`isValidUa()` |
| [SettingsDialog.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/SettingsDialog.kt) | UA 设置对话框 | 单选 + 自定义输入 + 当前 UA + 免责声明；空值回退 |
| [activity_main.xml](../app/src/main/res/layout/activity_main.xml) | 根布局、WebView、右侧按钮、进度条 | 按钮 22×44dp；`side_actions` 右中 |
| [dialog_settings.xml](../app/src/main/res/layout/dialog_settings.xml) | UA 设置布局 | `maxLength=512`；错误提示 |
| [menu_quick.xml](../app/src/main/res/menu/menu_quick.xml) | 快捷菜单项 | UA/浏览器/刷新/繁转简/分享/关于 |
| [shortcuts.xml](../app/src/main/res/xml/shortcuts.xml) | 静态桌面快捷方式 | 5 个 action，指向 MainActivity |
| [t2s.txt](../app/src/main/assets/t2s.txt) | 繁转简字表 | 两行等长；8913 对；17.8 KB |
| [error.html](../app/src/main/assets/error.html) | 本地错误页 | 中英双语；重试/浏览器；读 `?code=` |
| [AndroidManifest.xml](../app/src/main/AndroidManifest.xml) | 权限、Activity、主题、快捷方式 | INTERNET、POST_NOTIFICATIONS；`configChanges`；`singleTop` |
| [themes.xml](../app/src/main/res/values/themes.xml) | 无 ActionBar、透明系统栏 | `forceDarkAllowed=false` |
| [network_security_config.xml](../app/src/main/res/xml/network_security_config.xml) | 禁止明文 | `cleartextTrafficPermitted=false` |
| [app/build.gradle.kts](../app/build.gradle.kts) | SDK、版本注入、签名、R8、资源裁剪 | `versionName/versionCode` 来自 Gradle property |
| [android.yml](../.github/workflows/android.yml) | CI | debug job / tag release job |
| [proguard-rules.pro](../app/proguard-rules.pro) | R8 保留规则 | 保留行号、JS 接口、两个桥类 |

## 3. 启动与页面生命周期

### 3.1 冷启动

1. `onCreate`：`WindowCompat.setDecorFitsSystemWindows(false)`，系统栏透明。
2. `setContentView`，获取 `root`/`webView`/`progress`/`quickMenu`/`backToTop`。
3. 给 `root` 注册 `OnApplyWindowInsetsListener`：按 `systemBars() | displayCutout()` 设置四边 padding。
4. 按系统深色模式调用 `applyPageChrome(initialDark, null)`，先给一个兜底背景，避免首屏闪白/闪黑。
5. `AppPrefs(this)`；`setupWebView()`：应用 UA、JS、Cookie、桥、WebViewClient/WebChromeClient、DownloadListener。
6. `savedInstanceState` 有值则 `webView.restoreState()`；否则 `loadUrl(homeUrl)`。
7. 注册返回回调；冷启动时处理快捷方式 Intent。

实现：[onCreate](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L389)、[setupWebView](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L447)。

### 3.2 页面加载

- `onPageStarted`：重置回顶按钮（隐藏、alpha 0）。
- `onPageFinished`：
  - 仅当 URL 以 `https://bible.tjc.org` 或本地 `errorUrl` 开头时注入。
  - 若繁转简开启且不是错误页，先注入 `window.__erhemaT2S=true;` + 字表，再注入 `pageFixScript`；否则注入 `window.__erhemaT2S=false;` + `pageFixScript`。
  - 注意：错误页也执行 `pageFixScript`，但 `__erhemaT2S=false` 会跳过繁转简。
- `onReceivedError` / `onReceivedHttpError`：见需求 R8。
- `onProgressChanged`：进度条在 100% 时隐藏。

实现：[createWebViewClient](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L484)、[createWebChromeClient](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L552)。

### 3.3 前后台

- `onPause`：`webView.onPause()` + `pauseTimers()` + `CookieManager.flush()`。
- `onResume`：`resumeTimers()` + `webView.onResume()`。
- `onDestroy`：关闭弹窗、停止加载、`destroy()`。
- 旋转/分屏/键盘：Manifest `configChanges` 阻止重建；布局由 WebView 自身响应尺寸变化。

## 4. `pageFixScript` 分段说明

脚本是一个 IIFE，入口先检查 `document.body`，随后按顺序执行。它只在主框架注入（`evaluateJavascript` 作用于主 WebView），不注入弹窗 WebView。

### 4.1 顶部修复：`ensureCss()` / `fixBar()`

```js
html { padding-top: 0 !important; scroll-padding-top: 72px !important; }
header.appbar {
  top: 0 !important;
  background: var(--paper) !important;
  backdrop-filter: none !important;
  -webkit-backdrop-filter: none !important;
}
```

- `ensureCss` 创建 `<style id="erhema-page-fix">`，只创建一次。
- `fixBar` 额外对 `header.appbar` 直接设置内联样式，作为 CSP 拦截 `<style>` 时的兜底。
- `html` 直接设置 `padding-top:0` 与 `scroll-padding-top:72px`。
- 原因：原生已经按系统栏 insets 给 WebView 留白；站点再使用 `env(safe-area-inset-top)` 会重复计算，表现为 header 下移/悬浮。`72px` 是站点固定 header 的近似高度，用于锚点跳转。
- SPA 重渲染（典型如 React）会覆盖内联样式或重新生成 DOM，因此脚本同时安装 `MutationObserver`（4.5），在主题/结构变化后重新执行 `fixBar()` 与 `hideBrand()`。

实现：[pageFixScript 开头](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L91)、[ensureCss](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L94)、[fixBar](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L108)。

### 4.2 品牌隐藏：`brandPatterns` / `stripBrand` / `onlyBrand` / `hideBrand`

- 先隐藏链接：
  - CSS 选择器覆盖 `http://tjc.org`、`https://tjc.org`、`//tjc.org`、非 `bible.tjc.org` 的 `*.tjc.org`、含 `truejesus`。
  - JS 遍历 `a[href]`，用 `new URL(href, location.href)` 解析 hostname，再做一次判断；相对链接也能处理。
- 再处理文本：
  - `TreeWalker(SHOW_TEXT)` 收集包含品牌模式的文本节点，跳过 `SCRIPT/STYLE/NOSCRIPT/TEXTAREA`。
  - 父元素文本“只有品牌” → 隐藏父元素；否则从节点文本删除品牌字样；删除后父元素为空 → 隐藏。
- 防重入：`window.__erhemaHiding`；结束后 `setTimeout(...,0)` 释放。
- 动态内容：`MutationObserver` 监听 `body` 的 `childList/subtree/characterData`，350ms 防抖重跑。
- 保留：`bible.tjc.org` 链接、`mailto:`、非品牌正文、关于页声明。

实现：[brandPatterns](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L118)、[hideBrand](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L143)、[品牌观察器](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L357)。

### 4.3 滚动与回顶：`setupScroll()`

- `window.__erhemaScrollWatch` 防止重复安装。
- `scrollEl(target)`：如果事件目标不是 document/body/html，则认为是内部滚动容器；否则用 `document.scrollingElement`。
- 捕获阶段监听 `scroll`，`requestAnimationFrame` 节流；只存最近一次滚动元素到 `window.__erhemaScrollEl`。
- `report(el)`：`top = max(el.scrollTop, window.pageYOffset)`；显示阈值 400，隐藏阈值 280（滞回）。
- 状态变化时调用 `window.ErhemaScroll.setScrollState(can)`。
- `window.__erhemaScrollTop()`：
  - 对检测到的内部容器和 window 都执行平滑滚动；
  - 800ms 后检查是否几乎没动，若没动则强制 `scrollTop=0` / `window.scrollTo(0,0)`。
- 原因：站点可能使用内部滚动容器，单纯 `window.scrollTo` 无效；原生按钮只负责显示，滚动逻辑必须在页面上下文执行。

实现：[setupScroll](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L195)、[__erhemaScrollTop](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L219)。

### 4.4 繁转简：`setupConvert()`

- 前置条件：`window.__erhemaT2S !== false`、未安装过、字表两行等长非空。
- 构建 `MAP`：字表第一行第 i 个字符 → 第二行第 i 个字符。
- `PRE`：词组级特例，先替换，解决单字映射无法处理的“著/着”“藉/借”“瞭解/了解”等。
- 单字替换范围：`/[\u3400-\u9FFF]/g`，超出 BMP 的字符不处理。
- `POST`：`干坤→乾坤`、`干隆→乾隆`、`干卦→乾卦`，修正单字映射的过度转换。
- URL 保护：`URL_RE` 按 `https?://`、`mailto:`、`tel:`、`www.` 切分，只转换非 URL 段。
- 跳过：输入框、可编辑区域、代码块、`translate="no"` 等（见需求 R15）。
- `WeakMap` 记录节点上次转换后的文本，避免 MutationObserver 反复处理；动态节点 250ms 合并；每批 250 个文本节点，`requestIdleCallback` 或 16ms 超时。
- 按实际字符转换，不看 `lang`：`a64afee` 移除了 `isHans()` 提前返回。

实现：[setupConvert](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L245)、[PRE](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L252)、[POST](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L272)、[skipText](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L288)、[MutationObserver](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L329)。

### 4.5 主题上报：`send()` 与观察器

- 读取 `getComputedStyle(document.body).backgroundColor`，正则解析 `rgb/rgba`。
- 亮度：`(0.299R + 0.587G + 0.114B) / 255 < 0.5` 判定深色。
- 解析不到 RGB 时用 `prefers-color-scheme`。
- 生成 `#rrggbb`，调用 `window.ErhemaTheme.setTheme(dark, hex)`。
- 监听 `html` 的 `data-reader-theme`/`class`/`style` 与 `body` 的 `class`/`style`；每次变化重新 `fixBar()` + `send()`。

实现：[send](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L339)、[主题观察器](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L352)。

## 5. JS ↔ 原生桥

| 桥对象 | 方法 | 方向 | 作用 | 原生校验 |
|---|---|---|---|---|
| `ErhemaTheme` | `setTheme(dark: Boolean, backgroundHex: String)` | JS → 原生 | 同步状态栏/导航栏图标与宿主背景 | 当前顶层 URL host 必须是 `bible.tjc.org` 或 `appassets.androidplatform.net` |
| `ErhemaScroll` | `setScrollState(canScrollTop: Boolean)` | JS → 原生 | 显示/隐藏回顶按钮 | 同上 |

实现：[ThemeBridge](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L954)、[ScrollBridge](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L968)、[注册桥](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L474)。

### 5.1 安全评估

- 使用 `addJavascriptInterface`，方法通过 `@JavascriptInterface` 暴露；`proguard-rules.pro` 保留这两个类与注解方法。
- 原生侧用 `webView.url` 的 host 做校验，而不是 `frame` origin。`addJavascriptInterface` 会注入到该 WebView 的所有 frame；如果顶层是 `bible.tjc.org`，其中的第三方 iframe 理论上也能调用桥。当前桥只做主题/滚动状态，影响面小；若以后增加敏感能力（文件、账号、下载 token），应改为 `WebViewCompat.addWebMessageListener` 并严格校验 `allowedOriginRules`。
- 这是与历史规划 `docs/plan.md` 的偏差之一（规划要求不注册 `@JavascriptInterface`），已在[进度文档](./progress.md)标注为待修正/风险。

## 6. 导航、弹窗、下载、上传

### 6.1 URL 策略

- `shouldOverrideUrlLoading` → `handleUrl`。
- 站内与 Google 登录域名返回 `false`（WebView 处理）。
- 外域 http/https → `openExternal`（Custom Tabs，失败回退 ACTION_VIEW）。
- `erhema://open-browser` → 打开当前站点到浏览器。
- 其他 scheme → 系统 Intent；失败提示。
- 没有域名白名单配置项；站点自身依赖的新域名如果既不在站内也不在 auth 列表，会被送去浏览器。这是有意的保守策略。

### 6.2 弹窗

- `setSupportMultipleWindows(true)` + `onCreateWindow`。
- 新 WebView 配置：JS、DOM Storage、禁止文件访问、混合内容禁止、媒体手势、多窗口、当前 UA。
- 放入全屏 `Dialog`，`setOnDismissListener` 中 `destroy()`。
- `WebViewTransport` 为空时关闭 Dialog 并返回 false。
- 弹窗不注入 `pageFixScript`；繁转简/品牌隐藏/主题/回顶在弹窗页不生效。

### 6.3 下载

- `DownloadListener` → `handleDownload`。
- 非 http/https：提示不支持，并打开站点到浏览器。
- Android 13+ 请求通知权限。
- `DownloadManager.Request`：标题为猜测文件名、描述 `eRhema`、完成时通知、公共 Downloads、允许计费网络/漫游、Cookie、UA。
- `enqueue` 异常时 Toast 失败。

### 6.4 上传

- `onShowFileChooser` 保存 `ValueCallback`，启动 `OpenMultipleDocuments("*/*")`。
- 回调返回 URI 数组或 null；取消时返回 null。
- 启动异常时清空回调并返回 false。

## 7. 数据结构与持久化

### 7.1 SharedPreferences

文件：`erhema_prefs`（`Context.MODE_PRIVATE`）。

| 键 | 类型 | 默认 | 含义 |
|---|---|---|---|
| `ua_mode` | String | `DEFAULT` | `DEFAULT` / `DESKTOP` / `CUSTOM` |
| `ua_custom` | String | `""` | 自定义 UA；仅 `CUSTOM` 使用 |
| `convert_traditional` | Boolean | `true` | 繁转简开关 |

实现：[AppPrefs.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/AppPrefs.kt#L12)。

读取容错：`ua_mode` 无法解析时回退 `DEFAULT`；`CUSTOM` 但自定义值非法/为空时，`effectiveUa()` 回退系统默认 UA。

### 7.2 字表

`assets/t2s.txt`：

- 第 1 行：繁体字符序列。
- 第 2 行：对应简体字符序列。
- 两行长度必须相等；当前各 8913 字符，文件 17,828 字节。
- 来源：OpenCC `TSCharacters.txt`（Apache-2.0），只保留 BMP 字符对。
- 加载失败/长度不一致时注入空表，脚本会跳过转换而不是崩溃。

### 7.3 版本与构建信息

- `versionName`/`versionCode` 来自 Gradle property，构建时写入 `BuildConfig`。
- `BuildConfig.DEBUG` 控制 WebView 调试开关。
- 关于页读取 `BuildConfig.VERSION_NAME` / `VERSION_CODE`。

## 8. 版本号与签名策略

- 版本映射：`X.Y.Z` → `X*10000 + Y*100 + Z`；`minor/patch <= 99`；上限 2,100,000,000。
- tag 是版本唯一来源；同一 tag 不允许重复发版。
- 签名配置只在四个环境变量齐全时创建：
  - `ANDROID_KEYSTORE_PATH`
  - `ANDROID_KEYSTORE_PASSWORD`
  - `ANDROID_KEY_ALIAS`
  - `ANDROID_KEY_PASSWORD`
- CI 从 Secrets 解码 keystore 到 `$RUNNER_TEMP`，构建后 `apksigner verify`。
- **本地注意**：环境变量缺失时，`assembleRelease` 仍会执行，但产物是未签名的 `app-release-unsigned.apk`，不是快速失败。CI 的签名校验步骤会失败；本地发版前必须确认 APK 已签名。
- 签名证书必须长期保持一致；换证书会导致已安装用户无法覆盖升级（需卸载重装）。

详见[发版与 CI](./release-ci.md)。

## 9. 已知技术约束

| 约束 | 影响 | 当前处理 |
|---|---|---|
| 站点不受控 | DOM、CSP、路由、登录方式随时可能变化；注入脚本可能失效 | 只做通用 WebView 能力与少量 CSS/文本修复；错误页 + 浏览器出口；不做业务 DOM 硬编码 |
| Vercel 人机校验 | 非浏览器客户端常返回 429；WebView 可能被挑战 | 真机验证；429 Toast + 浏览器出口；不自动重试/轮换 UA |
| CSP | 注入的 `<style>` 可能被 `style-src` 拦截 | 同时对目标元素设置内联样式兜底；不尝试关闭 CSP |
| WebView 差异 | 不同厂商/版本对 `backdrop-filter`、`env(safe-area-inset-*)`、Service Worker 支持不同 | 顶部归零 + header 不透明；不依赖高级 CSS；WebView 过旧时用户需更新 |
| WKWebView 差异 | iOS 没有 `textZoom`、`DownloadManager`、`CookieManager.flush`；Service Worker 受 App-Bound Domains 限制；ITP 默认拦第三方 Cookie | iOS 需换实现，不能照搬 Android 配置；见 [ios-plan.md](./ios-plan.md) |
| 第三方 Cookie / ITP | Android WebView 可 `setAcceptThirdPartyCookies(true)`；iOS WKWebView 受 ITP（Intelligent Tracking Prevention，常被写作 ITL）限制 | Android 已开启；iOS 规划中记录为限制，不承诺登录 |
| Google 登录 | WebView 可能返回 `disallowed_useragent`；Custom Tabs 登录态不回传 | best-effort；失败用浏览器；不作为硬验收 |
| `blob:` 下载 | `DownloadListener` 拿不到可用 URL | 提示不支持并打开浏览器 |
| Service Worker/离线 | 站点有 SW，但离线套件机制未验证；WebView 行为受版本影响 | 不承诺离线；不把离线作为验收 |
| 后台音频 | WebView 切后台可能暂停；后台播放需前台服务/MediaSession | v1 不做后台播放 |
| 弹出窗口 | 弹窗 WebView 不注入修复脚本 | 记录为已知限制；弹窗外域直接浏览器 |
| 字体/排版 | 站点外部字体在国内可能不可达；不内置字体 | 接受系统字体回退；不覆盖站点 CSS |
| 动态内容 | SPA 渲染/主题切换/品牌文本异步出现 | MutationObserver + 防抖；仍可能漏掉 Shadow DOM/Canvas |

## 10. 与历史规划的偏差（摘要）

完整“待修正”清单见[进度文档](./progress.md)。架构层面最重要的三点：

1. 规划要求“不注入大段 JS”，实现为约 275 行 `pageFixScript`（顶部修复/品牌隐藏/回顶/繁转简/主题）。
2. 规划要求“不注册 `@JavascriptInterface`，用 `WebMessageListener`”，实现使用 `addJavascriptInterface` + host 校验。
3. 规划要求“签名缺失时快速失败”，实现的 `signingConfigs.release` 是条件创建，本地可能产出未签名 APK。
