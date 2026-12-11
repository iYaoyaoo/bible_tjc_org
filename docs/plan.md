# eRhema（bible.tjc.org）Android 封装与 CI 发版规划

> 文档版本：v0.2（规划稿）  
> 日期：2026-12-09（Asia/Shanghai）  
> 状态：**仅规划，不实现**。本文不创建 Android 工程、不写实现代码、不 commit、不 push。  
> 目标仓库：`https://github.com/iYaoyaoo/bible_tjc_org`（private）  
> 目标产物：GitHub Actions 构建的 APK（必要时 AAB），通过 GitHub Releases 发布。
>
> **实施后说明（2026-12-11）：本文是历史规划稿，实际实现已超出/偏离部分规划。** 当前行为以代码、[README](../README.md)、[需求文档](./requirements.md)、[架构与实现](./architecture.md)、[进度与路线图](./progress.md) 为准。已知偏差包括：
> - 页面修复脚本已抽成 `app/src/main/assets/page-fix.js`（约 275 行 / 11.4KB；顶部修复、header 不透明、品牌隐藏、回顶、繁转简、主题上报），运行时与 `assets/t2s.txt`（2,971 对；两行各 8,913 字节 / 17.8KB）一起注入；不再内联在 `MainActivity.kt`。
> - 使用 `addJavascriptInterface`（`ErhemaTheme`/`ErhemaScroll`）而非 `WebMessageListener`，原生按顶层 host 校验。
> - 本地签名缺失时不会 fail-fast，`assembleRelease` 可能产出 unsigned APK；CI 的 `apksigner verify` 会拦截。
> - UA/繁转简入口为右侧三点把手菜单 + 桌面图标长按快捷方式，无原生 Toolbar；规划中的 `menu_main.xml` 未使用，实际为 `menu_quick.xml`。
> - 繁转简默认开启；页面声明为简体但实际含繁体时也按字符转换。
>
> 完整“待修正/已解决”清单见[进度文档 3.3](./progress.md#33-文档与代码不一致待修正)。
>
> **变更记录：**
> - **v0.2（2026-12-09）**：新增“用户可控 User-Agent 设置”作为 v1 功能（3.3.10）；把原先的“不伪造 UA”修订为“默认不自动伪装 UA、不把 UA 修改作为绕过 Vercel/登录限制的手段”；补充 2026-12-09 站点复核；同步更新范围、关键技术点、风险表、自省清单、门禁与第 7 节提示词。
> - **v0.1（2026-12-09）**：初版规划。

---

## 0. 决策摘要

1. **推荐路线：纯 Kotlin + AndroidX + 单 Activity + WebView 原生壳，无框架、无 Compose、无 Capacitor/Cordova/Flutter。** APK 为主，AAB 仅在确有 Play 需求时附加。
2. **最大风险 A：Vercel Security Checkpoint。** 当前站点对 `curl` 等非浏览器客户端返回 `HTTP 429` 和 `x-vercel-mitigated: challenge`；真实 Chrome 可以正常进入。Android WebView 是否稳定通过必须在真机 Spike 中验证；**默认不自动伪装 UA，也不得把 UA 修改作为绕过挑战的手段**；v1 的用户可控 UA 设置仅用于桌面版/兼容性，不承诺通过校验。
3. **最大风险 B：Google 登录在 WebView 中被拒绝或登录态无法回传。** 站点提供“使用 Google 登录”，Google 对嵌入式 WebView 的 OAuth 常返回 `disallowed_useragent`；Custom Tabs 与 WebView 的 Cookie 又不共享。因此 **v1 不把“登录后的笔记/书签同步”作为硬验收**，失败时用系统浏览器/Custom Tabs 兜底并显式提示。
4. **v1 新增“用户可控 User-Agent”设置，但只用于桌面版网站/兼容性。** 默认仍是 WebView UA；用户可切换“桌面版 Chrome”预设或输入自定义 UA。该开关**不是**绕过 Vercel 或登录限制的手段，也不承诺能通过校验/登录；详见 3.3.10。

> 重要前置：站点已有官方 Android 应用（包名 `org.tjc.erhema`，Google Play 开发者 IA True Jesus Church，第三方页面显示版本 1.5、约 81 MB）。本项目应定位为**非官方、私有分发/自用**；不要使用官方包名、图标、名称对外发布，不要上架 Google Play，除非获得书面授权。

---

## 1. 事实调研

### 1.1 调研方法

- `curl -I` / `curl` 获取响应头与 HTML；站点返回 Vercel 挑战页（429）。
- Wayback Machine 历史快照（2025-12-07）用于了解旧版结构；**旧版与当前线上版本不同**，仅作历史参考。
- 真实浏览器自动化访问当前线上站点，确认路由、页面、登录、音频、分享、离线下载等可见能力。
- WebSearch 查询官方应用与第三方分发信息。
- 调研时间：2026-12-09。

### 1.2 关键结论表

| 项目 | 当前结论 | 证据/说明 |
|---|---|---|
| 站点形态 | PWA + SPA；路由包括 `/home`、`/read`、`/credits`、`/privacy`；访问根路径会跳到 `/home?lang=zhs` | 真实浏览器访问 |
| Manifest | HTML 中存在 `<link rel="manifest" href="https://bible.tjc.org/manifest.webmanifest">`；浏览器访问 `/manifest.json` 返回站点自定义 404 | 浏览器 DOM 观察；curl 访问 `/manifest.json` 仍被 429 挑战页拦截 |
| Service Worker | 已注册，scope 为 `https://bible.tjc.org/`；active script 为 `https://bible.tjc.org/service-worker.js` | 浏览器 `navigator.serviceWorker.getRegistrations()` 观察 |
| PWA 安装 | 具备 PWA 能力；自动化会话未弹出安装提示 | 浏览器策略影响，不能据此判断一定可安装 |
| 移动适配 | `width=device-width, initial-scale=1, viewport-fit=cover`；CSS 有媒体查询；960×632 视口布局正常 | 浏览器观察；尚未做真实手机逐页测试 |
| 登录 | 设置中有“使用 Google 登录”；账户用于保存笔记、项目、标记、书签、读经计划 | 浏览器观察 |
| 音频/朗读 | 阅读页有“聆听”按钮；底部音频播放器支持上一节/暂停/下一节、1× 速度、进度、停止 | 浏览器观察；示例为“诗篇 第23篇 华语 · 和合本朗讀” |
| 下载/PDF/打印/上传 | 无直接 PDF/打印/上传按钮；有“投影到屏幕”全屏模式；分享支持导出 Word/Google Docs、图片、笔记、试算表；设置中有“离线下载语言套件/有声圣经” | 浏览器观察；离线下载的具体实现未验证 |
| 外链 | `http://tjc.org/zh`、`https://www.Lockman.org` 等 | 浏览器观察 |
| HTTPS | `http://bible.tjc.org/` 返回 `308` 跳转到 `https://bible.tjc.org/` | `curl -I` |
| 边缘防护 | `server: Vercel`；`x-vercel-mitigated: challenge`；`HTTP/2 429`；`/`、`/home`、`/read`、`/credits`、`/privacy`、`/manifest.json`、`/manifest.webmanifest`、`/sw.js` 用 curl 均 429 | `curl`；真实浏览器可进入 `/home?lang=zhs` |
| 应用真实响应头 | **未能确认**：429 挑战页不代表应用真实响应；HSTS/CSP/X-Frame-Options 未取得 | 需真机/DevTools 复核，不能写死 |
| 旧版（历史） | 2025-12-07 快照为 jQuery/Bootstrap 的“eRhema Bible App”，使用 OneAll 登录、外部 CDN、HTML5 音频等 | Wayback；仅历史参考，不作为当前实现依据 |
| 官方 Android 应用 | `org.tjc.erhema`，开发者 IA True Jesus Church；Google Play 可见，第三方页面显示版本 1.5（2022）、约 81 MB | WebSearch；需进一步核实当前状态 |

### 1.3 对“壳”的直接含义

- **不需要 iframe**：站点是顶层 PWA；X-Frame-Options / CSP `frame-ancestors` 对顶层加载通常不构成阻碍，但 CSP 仍可能影响站内资源，需实测。
- **Service Worker 可用**：Android WebView（Chromium）支持 Service Worker、Cache API、IndexedDB；但“离线下载语言套件/有声圣经”能否在 WebView 内完成，必须实测，不能承诺。
- **SPA 返回键**：优先 `WebView.canGoBack()`，其次双击退出；不要自行注入路由或改写站点历史。
- **系统集成重点**：外链、Google 登录、Google Docs 导出、`window.open` 弹窗、音频播放、下载。
- **Vercel 挑战是最大不确定性**：挑战页会执行 JS/WASM 并检查浏览器特征；WebView 的 UA 含 `; wv`，可能被判定为自动化环境。必须在真机上先验证。v1 允许用户切换 UA，但这只是兼容性尝试，结果不确定，不能作为绕过手段。
- **站点不归我们控制**：页面结构、CSP、API、登录方式、资源域名都可能变化；壳必须“可降级、可诊断”，不能假设站点永远可用。

### 1.4 调研限制

- 由于 429 挑战，无法用 `curl` 获取当前应用的 HTML、headers、`manifest.webmanifest` 内容、CSP；所有“应用真实响应头”均为未知。
- 浏览器自动化确认了“能进入 + 主要功能”，但没有完成真实 Android WebView、Google OAuth、下载、离线、弹窗的全链路验证。
- 因此实施阶段第 0 步必须是**真机 WebView Spike**，通过后再写业务壳代码。

### 1.5 2026-12-09 复核记录

- **curl 复核**：`/`、`/home`、`/home?lang=zhs`、`/read`、`/credits`、`/privacy`、`/manifest.json`、`/manifest.webmanifest`、`/sw.js` 均返回 `HTTP 429`（Vercel 挑战页），**与 v0.1 一致**。
- **真实浏览器复核**：`https://bible.tjc.org/home?lang=zhs` 正常加载，标题 `eRhema`；`link[rel=manifest]` 指向 `https://bible.tjc.org/manifest.webmanifest`；`navigator.serviceWorker.getRegistrations()` 返回 1 个注册，scope 为 `https://bible.tjc.org/`，active script 为 `https://bible.tjc.org/service-worker.js`。
- **结论**：当前仍是 PWA/SPA；`/home` 复核正常，manifest 链接与 Service Worker 未变化；其他路由未逐页复核。本次复核中 Vercel 429 主要影响非浏览器客户端。应用真实响应头（HSTS/CSP/X-Frame-Options）仍**未确认**。
- **对 v0.2 的影响**：无需修改路线判断；UA 设置作为用户可控兼容性开关加入，但不改变“Vercel 风险未解除”的结论。

---

## 2. 封装路线对比与推荐

### 2.1 候选路线

- **A. 纯 Kotlin + WebView 原生壳（无框架）**
- **B. TWA + Bubblewrap**
- **C. Capacitor（或 Cordova）**
- **D. Flutter（webview_flutter 壳，或用 Flutter 重写 UI）**

### 2.2 对比表

> APK 体积为估算，取决于依赖、R8、资源与是否包含原生库；实际以构建结果为准。

| 维度 | A. Kotlin + WebView | B. TWA + Bubblewrap | C. Capacitor / Cordova | D. Flutter |
|---|---|---|---|---|
| APK 体积 | 约 2–5 MB | 约 1–2 MB，但依赖系统 Chrome，无内置 WebView 引擎 | 约 5–10 MB（运行时 + 插件） | 约 15–25 MB（Flutter 引擎）；分 ABI 可降至约 7–10 MB |
| 启动与滚动 | 直接使用系统 WebView，冷启动短；滚动由 Chromium 合成器处理，受站点影响 | 使用 Chrome，渲染通常最稳；未验证的 TWA 会显示 URL 栏 | 同一 WebView，多一层 bridge，启动略慢 | 仍是 WebView，另有 Flutter 引擎启动开销；若重写 UI 则工作量完全不同 |
| 离线能力 | 依赖站点 SW/Cache；可加本地错误页；不能承诺全量离线 | 由 Chrome 的 SW/Cache 管理；行为受 Chrome 版本与策略影响 | 同 WebView；可打包本地资源，但站点是远程的，收益有限 | 同 WebView；无额外优势 |
| 系统返回键 | 完全可控：`canGoBack`、弹窗栈、双击退出 | Chrome 处理，定制空间小 | 需插件/自定义 | 需插件/自定义 |
| 外链 | 完全可控：Custom Tabs、Intent、域名白名单 | Chrome 处理 | 需插件/自定义 | 需插件/自定义 |
| 文件下载 | `DownloadListener` + `DownloadManager`；可处理 Cookie/UA；blob/data 需额外方案 | 下载进入 Chrome，不在应用内管理 | 插件逐个接，行为受插件质量影响 | 插件逐个接，工作量大 |
| 上传 | `onShowFileChooser` + `ACTION_OPEN_DOCUMENT` | 由 Chrome 处理 | 插件 | 插件 |
| 分享 | 可接 `ACTION_SEND`；站点自身分享也可用 | 由 Chrome 处理 | 插件 | 插件 |
| 打印 | 可用 `PrintManager`（站点当前无打印入口，非 v1 必做） | 由 Chrome 处理 | 插件 | 插件 |
| 维护成本 | 低：1 Activity + 1 WebView + Gradle | 低（若 assetlinks 可验证）；否则高 | 中高：框架/插件升级、桥接问题 | 高：Flutter/引擎/插件升级 |
| Play 政策风险 | 高：纯 WebView 壳易被判“最低功能/垃圾应用” | 较低（TWA 是官方支持的 PWA 封装），但仍需 assetlinks 与 IP 授权 | 高：本质仍是 WebView 壳，且更重 | 若只是 WebView 壳，风险同上；重写 UI 才有差异 |
| 关键前置 | 无 | 必须能控制站点 `/.well-known/assetlinks.json`，加入我们的包名与签名指纹 | 无 | 无 |
| 结论 | **推荐** | **当前不可行/不完整** | **过度工程** | **过度工程** |

### 2.3 推荐结论

**选 A：纯 Kotlin + WebView 原生壳。**

理由：

1. 站点是远程 PWA，封装层的核心工作是 WebView 配置、系统集成和 CI，不需要跨端框架。
2. 体积、启动、维护成本最低；下载、上传、外链、返回键等系统能力全部可控，便于逐项验收。
3. TWA 的完整体验依赖 Digital Asset Links；我们无法在 `bible.tjc.org` 放置 `assetlinks.json`。未验证 TWA 会显示 URL 栏，且依赖 Chrome；部分国内 ROM 可能没有 Chrome。
4. Capacitor/Cordova/Flutter 会引入不必要的运行时、插件和升级负担，违反“最小可用壳”的范围。
5. 站点已有官方 App；本项目应保持“非官方、私有分发、自用”，避免与官方包名/品牌混淆。

### 2.4 为什么 TWA 不作为当前方案

- 站点确实有 `manifest.webmanifest` 和 Service Worker，表面上满足 PWA；但 TWA 的“无地址栏全屏”需要站点方在 `/.well-known/assetlinks.json` 中声明我们的 `applicationId` 与签名 SHA-256。
- 跳过验证构建 TWA 会出现 URL 栏，体验退化；Play 上架也会要求验证。
- Chrome 不存在/被禁用时无法运行；WebView 壳则在系统 WebView 存在时可用。
- 结论：TWA 只能作为“站点方愿意加 assetlinks”后的备选，不作为当前方案。

---

## 3. 实现路径规划

### 3.1 v1 范围边界

**必须做：**

- 启动加载 `https://bible.tjc.org/home?lang=zhs`（base URL 可配置）。
- 单 Activity + 单主 WebView；支持返回键、前进/后退、刷新。
- 外链用 Custom Tabs/系统浏览器打开；站内链接留在 WebView。
- 下载走系统 `DownloadManager`；文件选择器可用；处理 `window.open` 弹窗。
- 无网/加载失败/429 时显示本地错误页与“重试 / 用浏览器打开”。
- 用户可控 User-Agent 设置：默认 WebView / 桌面版 Chrome 预设 / 自定义输入；持久化；应用后重载当前 URL；恢复默认；输入校验（详见 3.3.10）。
- 适配深色/浅色、状态栏、刘海屏 safe area；中文排版不覆盖站点样式。
- 版本号、签名、R8、图标、启动图。
- GitHub Actions：debug artifact + tag release APK；失败日志/产物可下载。

**明确不做（v1）：**

- 历史规划：不镜像/抓取/改写站点内容；不注入大段 JS；不绕过 Vercel 挑战；不默认自动伪装/伪造 UA；不把 UA 修改作为绕过 Vercel 或登录限制的手段，不承诺改 UA 能通过校验/登录。
- **实际（v0.2.3+）**：注入 `assets/page-fix.js`（约 11.4KB）与 `assets/t2s.txt`（17.8KB 字表）用于显示层修复（顶部工具条、header 不透明、品牌隐藏、回顶、繁转简、主题上报）；不修改站点数据、Cookie、服务端内容，不注入站点业务逻辑，也不绕过 Vercel 挑战。
- 不实现原生账号体系、笔记同步、支付、推送、后台播放、TTS、离线全量圣经。
- 不引入 Capacitor/Cordova/Flutter/React Native/Compose。
- 不发布到 Google Play/国内应用商店；不使用官方包名/图标对外分发。
- 不做 deep link 验证（没有站点 assetlinks 控制权）；可选自定义 scheme 留待后续。
- 不承诺“登录一定可用”“离线一定可用”“站点永久兼容”。

### 3.2 工程结构（规划）

```text
bible_tjc_org/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── gradle/wrapper/gradle-wrapper.properties
├── gradlew / gradlew.bat
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/.../MainActivity.kt
│       ├── java/.../WebViewHost.kt（可选，若 Activity 过长再拆）
│       ├── java/.../AppPrefs.kt（UA 模式/自定义值持久化）
│       ├── java/.../SettingsDialog.kt（UA 设置 UI，不新增 Activity）
│       ├── res/layout/activity_main.xml
│       ├── res/values/{strings,colors,themes}.xml
│       ├── res/values-zh-rCN/strings.xml
│       ├── res/xml/network_security_config.xml
│       ├── res/menu/menu_quick.xml（实际；规划中的 menu_main.xml 未使用）
│       ├── res/mipmap-*/ic_launcher...
│       ├── assets/error.html
│       ├── assets/page-fix.js（v0.2.3 之后；此前内联在 MainActivity.kt）
│       └── assets/t2s.txt（繁转简字表；2,971 对）
├── .github/workflows/android.yml
├── docs/plan.md
├── .gitignore
└── README.md
```

原则：**单模块、单 Activity、单主 WebView**。不拆 feature 模块，不引入 DI 框架、数据库、网络库。

> 实际结构差异（v0.2.3 之后）：未拆 `WebViewHost.kt`；`MainActivity.kt` 仍是唯一 Activity；菜单为 `menu_quick.xml`（规划中的 `menu_main.xml` 未创建）；修复脚本已外置到 `assets/page-fix.js`，繁转简字表为 `assets/t2s.txt`。

### 3.3 关键技术点

#### 3.3.1 WebView 基础配置

| 配置 | 建议值 | 说明 |
|---|---|---|
| JavaScript | `true` | 站点是 JS 应用，必须开启 |
| DOM Storage | `true` | 站点使用 localStorage/sessionStorage |
| Database | `true`（按需） | 旧 WebView 兼容；现代 WebView 主要用 DOM Storage/IndexedDB |
| Cookies | 接受；第三方 Cookie 按登录实测 | 登录/挑战依赖 Cookie；`CookieManager.flush()` 在 `onPause` 调用 |
| 混合内容 | `MIXED_CONTENT_NEVER_ALLOW` | 站点为 HTTPS；不要全局放宽；若站点存在 http 子资源，先报告，不做“兼容性放行” |
| 文件访问 | `allowFileAccess=false`、`allowContentAccess=false`、`allowFileAccessFromFileURLs=false`、`allowUniversalAccessFromFileURLs=false` | 降低本地文件暴露面 |
| Safe Browsing | `true` | 系统 WebView 安全浏览 |
| 多窗口 | `setSupportMultipleWindows(true)` + 实现 `onCreateWindow` | 站点存在 `window.open`/弹窗/导出场景 |
| 媒体播放 | 先保持默认 `mediaPlaybackRequiresUserGesture=true` | “聆听”是用户点击触发；只有实测点击后仍无法播放，再评估改为 `false`，避免允许任意自动播放 |
| 文本缩放 | `textZoom=100` 起步 | 不覆盖站点排版；系统字体放大需单独测试 |
| 调试 | 仅 debug 开启 `WebContentsDebuggingEnabled` | release 关闭 |
| 版本检查 | `WebViewCompat.getCurrentWebViewPackage` | WebView 过旧时提示更新；minSdk 26 起步 |
| User-Agent | 默认 WebView UA；用户可在设置中切换 | 详见 3.3.10；不自动伪装，不作为绕过校验/登录的手段 |

#### 3.3.2 导航、外链与返回键

- `WebViewClient.shouldOverrideUrlLoading`：
  - `https://bible.tjc.org/**` 以及站点实际依赖的 API 域名（以抓包结果为准）留在 WebView；`tjc.org` 主站等其他域名不在 WebView 内泛化放行。
  - Google 登录必需域名（`accounts.google.com`、`accounts.googleusercontent.com`、`*.gstatic.com` 等）先尝试 WebView 内完成；`docs.google.com` 等导出外链走 Custom Tabs；若被 Google 拒绝，再切 Custom Tabs/系统浏览器。
  - `tjc.org`、`Lockman.org`、`youtube.com`、`docs.google.com` 等外链 → Custom Tabs（优先）或 `ACTION_VIEW`。
  - `mailto:`、`tel:`、`intent:` → 外部 Intent；对 `intent:` 做白名单/异常捕获，避免任意跳转。
- `target="_blank"` / `window.open`：
  - 同源弹窗（如导出/预览）用第二个 WebView（Dialog 或独立 Activity）承载，关闭时清理。
  - 外域弹窗 → Custom Tabs。
  - 若无法安全承载，提示“用浏览器打开”，不要静默失败。
- 返回键：
  - 有弹窗 → 先关弹窗。
  - `webView.canGoBack()` → `goBack()`。
  - 否则双击返回退出（Toast 提示）。
  - 站点是 SPA，`canGoBack` 取决于站点是否使用 History API；不要注入路由补丁。

#### 3.3.3 下载、上传、分享、打印

- **下载**：
  - `setDownloadListener` 处理 `http/https`；用 `DownloadManager`，传入 Cookie 与 UA。
  - Android 13+ 请求 `POST_NOTIFICATIONS`（下载通知）；拒绝通知不影响下载本身，但需提示。
  - `blob:` / `data:` URL：`DownloadListener` 通常拿不到可用 URL；v1 采用“用浏览器打开/提示不支持”，或后续用 `WebMessageListener` 在用户手势下传 blob（不做大段 JS 注入）。
  - 站点的“离线下载语言套件/有声圣经”若是 Cache API/IndexedDB，不需要 `DownloadManager`；但必须实测，不能假设。
- **上传**：
  - `WebChromeClient.onShowFileChooser` + `ACTION_OPEN_DOCUMENT`/`ACTION_GET_CONTENT`；使用 `ActivityResultLauncher`，授予临时 URI 权限。
  - 不申请存储权限；使用 SAF。
  - 当前站点没有可见上传入口；作为通用能力实现即可，不额外扩展。
- **分享**：
  - 站点自身有“分享经文/导出”；优先使用站点 UI。
  - App 菜单可加“分享当前链接”（`ACTION_SEND`），但这不是站点导出的替代品。
  - 若站点调用 `navigator.share`，WebView 不支持时需有降级提示；不要假装成功。
- **打印**：
  - 站点当前无打印入口；v1 不做。若后续需要，使用 `PrintManager` + `createPrintDocumentAdapter`，不要自建 PDF 生成器。

#### 3.3.4 登录与 Cookie

- 开启 Cookie；按实测决定 `setAcceptThirdPartyCookies(webView, true)`。
- 登录流程可能涉及重定向、弹窗、第三方域名；保留在 WebView 内优先，确保 Cookie 落在同一 CookieJar。
- **Google 登录风险**：Google 可能返回 `disallowed_useragent`；如果发生：
  - 不要默认自动伪装 UA、不要注入脚本绕过；用户自定义 UA 可能改变 Google 的判断，但不保证解决 `disallowed_useragent`。
  - 降级为 Custom Tabs/系统浏览器完成登录，并在 App 内明确提示“浏览器登录后，App 内可能仍无法同步登录态”。
  - v1 验收只要求“未登录也能阅读/搜索/音频”；登录作为 best-effort。
- 若后续必须实现账户同步：需要站点/后端配合（OAuth 回调到 App、Token 交换），超出“最小 WebView 壳”范围。

#### 3.3.5 生命周期、后台与音频

- `onPause`：`webView.onPause()`、`pauseTimers()`、`CookieManager.flush()`。
- `onResume`：`resumeTimers()`、`webView.onResume()`。
- 配置变化：优先避免 Activity 重建导致 WebView 重载；可用 `configChanges` 或保留 WebView 的 ViewModel/Holder，并在 `onConfigurationChanged` 更新主题与 Insets。
- 音频：站点“聆听”是 HTML5 音频；前台播放即可。v1 **不做**后台播放/前台服务/MediaSession；切后台暂停是可接受行为。
- TTS：站点提供的是录制音频，不是系统 TTS；v1 不接 Android TTS。若未来需要“朗读任意文本”，另立需求。
- 进程死亡：保存当前 URL；恢复时重新加载；不要尝试恢复 JS 内部状态。

#### 3.3.6 错误页与无网

- 主框架加载失败（`onReceivedError`）→ 本地 `error.html`；提供“重试”“用浏览器打开”。
- `onReceivedHttpError`：只对主框架的 4xx/5xx 处理；子资源错误不打断页面。
- 429/403 且页面特征为 Vercel 挑战 → 显示专门文案：“站点人机校验未通过，请点此用浏览器打开”；不要无限自动重试。
- 无网：`ConnectivityManager` 检测；提示检查网络；恢复后允许重试。
- 本地错误页通过 `WebViewAssetLoader` 或 `loadDataWithBaseURL` 加载，避免开启文件访问。

#### 3.3.7 多语言、深色模式、中文排版

- **多语言**：站点自带 `lang` 参数与语言设置；App 不覆盖站点语言。App 自身字符串提供 `en`、`zh-rCN`（可选 `zh-rTW`），跟随系统。
- **深色模式**：优先让站点通过 `prefers-color-scheme` 自行适配；WebView 不强制算法深色（避免“双重变暗”）；状态栏/导航栏颜色随主题切换。若站点不支持深色，保持浅色，不强行反色。
- **中文排版**：历史规划为不注入 CSS、不替换字体。**实际（v0.2.3+）**：仅注入最小样式（`html` 顶部 padding 归零/`scroll-padding-top`、`header.appbar` 贴顶与不透明、品牌外链隐藏），不替换字体，不改站点其它排版；`textZoom=100`。测试简体/繁体、系统字体放大 1.3×、长经文人名/原文混排；发现问题优先反馈站点，不在壳里大面积改样式。
- **字体**：站点若使用 Google Fonts 或外部字体，在国内网络可能加载失败；壳不内置受版权保护字体；失败时接受系统字体回退。

#### 3.3.8 安全

- 历史规划：不注册 `@JavascriptInterface`；如确需 JS ↔ 原生通信，使用 `WebViewCompat.addWebMessageListener`，严格限制 origin 为 `https://bible.tjc.org`。
- **实际（v0.2.3+）**：使用 `addJavascriptInterface` 暴露 `ErhemaTheme`（主题上报）与 `ErhemaScroll`（回顶状态），原生侧按顶层 `webView.url` 的 host 校验（`bible.tjc.org` / `appassets.androidplatform.net`）。已知风险：接口会注入该 WebView 的所有 frame，第三方 iframe 理论上可调用；当前桥只做主题/滚动状态，影响面小。后续若增加文件、账号、下载 token 等敏感能力，应改用 `addWebMessageListener` 并严格配置 `allowedOriginRules`。
- `android:usesCleartextTraffic="false"` + `network_security_config` 禁止明文。
- 只有 Launcher Activity `exported=true`；其他组件不导出。
- 校验外部 Intent；捕获 `ActivityNotFoundException`；不把任意 URL 交给 `intent:`。
- v1 不做证书锁定（站点证书/边缘可能变化，锁死会导致不可用）。
- 不在 release 开启 WebView 调试；不记录 Cookie/Token/登录信息。

#### 3.3.9 深链（v1 结论：不做）

- 无站点 `assetlinks.json` 控制权，`autoVerify=true` 的 App Links 无法验证。
- 加 `autoVerify=false` 的 https Intent Filter 会弹应用选择器，体验差，且可能与官方 App 冲突。
- v1 不注册 https 深链；如后续需要，使用自定义 scheme（例如 `erhema-wrapper://`）并从 App 内跳转，另行评审。

#### 3.3.10 User-Agent 设置（v1 新增）

**定位**：这是一个面向“桌面版网站/兼容性”的**用户可控开关**，不是绕过 Vercel 人机校验、Google 登录限制或其他访问控制的功能。应用默认仍使用系统 WebView 的默认 UA；只有用户主动切换后才改变，并且不承诺任何“通过校验/登录”的结果。产品文案、README、Release notes 与设置页说明均**不得**把该开关宣传为绕过 Vercel 或登录限制的手段，也不得承诺“改 UA 就能通过”。

**入口与 UI**

- 历史规划：主界面右上角菜单 → “设置” → “User-Agent”。
- **实际（v0.2.3+）**：无原生 Toolbar；右侧边缘三点把手 → 快捷菜单 → “UA 设置”，另有桌面图标长按静态快捷方式。繁转简开关也在同一快捷菜单中。
- 三个单选：
  1. **默认（WebView）**：不覆盖，使用 `WebSettings.getDefaultUserAgent(context)`（或保留 WebView 初始值）。
  2. **桌面版 Chrome（预设）**：使用一个固定、可维护的桌面 Chrome UA 常量（示例：`Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36`；版本号随发版维护，不动态抓取）。
  3. **自定义**：用户输入完整 UA 字符串。
- 显示“当前生效的 UA”（只读，可复制），便于用户和排障人员确认。
- 按钮：“应用并重新加载”“恢复默认”。
- 固定免责声明（必须展示）：“仅用于桌面版网站/兼容性。修改 UA 可能影响站点的人机校验、Google 登录、页面布局、音频与下载；不保证能通过 Vercel 校验或登录。”

**取值与校验**

- 自定义输入先 `trim`；去除首尾空白。
- **空值/纯空白**：不保存为自定义；按“默认（WebView）”处理，并提示“已回退默认 UA”。
- **长度**：1–512 字符；超过 512 拒绝并显示错误。
- **禁止字符**：拒绝 `\r`、`\n`、`\u0000`–`\u001F`、`\u007F` 等控制字符，防止 Header 注入。
- **字符集**：v1 建议只允许可打印 ASCII（`0x20`–`0x7E`）；非 ASCII 输入拒绝并提示“请使用英文/ASCII UA”。（UA 规范通常是 ASCII，限制可验证性最好。）
- 不解析 UA 的语义；不要求包含 `Mozilla/5.0`；不强制包含平台/浏览器字段。
- 校验失败时：不保存、不应用、不重载；保留用户输入以便修改，并显示具体原因。
- 自定义输入长度接近上限时显示字符计数。

**持久化**

- 使用 `SharedPreferences` 保存 `ua_mode`（`default` / `desktop` / `custom`）与 `ua_custom`（仅 custom 模式使用）；不引入数据库/DataStore 依赖。
- App 冷启动时，在首次 `loadUrl` 之前读取并应用；保证首屏而不是二次重载才生效。
- 读取时再次校验：若 `ua_mode=custom` 但 `ua_custom` 非法/为空，回退 `default`，不要崩溃；可在设置页提示“已回退默认”。
- 恢复默认：`ua_mode=default`，清空 `ua_custom`，应用默认 UA 并重载。
- 不把 UA 写入日志、崩溃上报或统计；UA 不是秘密，但也不应被滥用。

**应用方式**

1. 计算 effective UA：
   - `default`：`WebSettings.getDefaultUserAgent(context)`；
   - `desktop`：预设常量；
   - `custom`：校验通过的自定义字符串。
2. 设置 `webView.settings.userAgentString = effectiveUa`。
3. 重载当前 URL：`webView.reload()`；若页面仍显示旧 UA/旧布局（Service Worker 缓存或页面未重新请求），则销毁并重建主 WebView（保留当前 URL 与 Cookie；不主动清 Cookie/Cache；WebView 历史可能丢失）。
4. 应用到所有 WebView：主 WebView、`window.open` 子 WebView；后续 `DownloadManager.Request` 也使用当前 UA。
5. 应用前确认：提示“将重新加载页面，未提交的输入可能丢失”；若当前处于 Google 登录/OAuth 流程，提示“可能导致登录中断”，由用户决定。
6. 不自动轮换 UA、不按域名切换 UA、不在页面加载过程中偷偷改 UA。

**对站点行为的影响（如实评估）**

| 影响面 | 可能结果 | 处理 |
|---|---|---|
| Vercel 校验 | 可能仍 429，也可能因 UA 不同而改变挑战结果；**不保证通过** | 仅记录结果；不宣传为绕过手段；失败时用浏览器兜底/联系站点；不自动重试或轮换 UA |
| Google 登录 | 桌面 UA 可能改变 Google 的浏览器判定；`disallowed_useragent` 可能仍出现，也可能出现新的风控 | 不承诺修复；失败时“恢复默认”或用 Custom Tabs/系统浏览器；不注入脚本绕过 |
| Cookie/登录态 | 站点可能因 UA 变化要求重新登录、切换会话或使已有登录态失效 | 不自动清 Cookie；提示用户重新登录或恢复默认 |
| 页面布局 | 桌面 UA 可能触发桌面布局；响应式站点也可能仍按宽度适配；不保证更适合手机 | 由用户自行选择；提供“恢复默认”；不注入 CSS 强行改布局 |
| 音频/下载 | 站点可能按 UA 返回不同媒体/下载策略 | 重载后测试；失败则恢复默认；下载请求使用当前 UA |
| 安全/隐私 | 自定义 UA 会发送给站点 | 提示不要填写个人信息/密钥；App 不记录完整 UA |

**验收**

- 默认模式：启动后 UA 与系统 WebView 默认值一致，首屏不因 UA 设置额外重载。
- 桌面 Chrome/自定义：应用后当前 URL 重载，`window.open` 子 WebView 与下载请求继承新 UA。
- 持久化：杀进程/重启后仍保持所选模式与自定义值。
- 校验：空值回退默认；超长、CR/LF、控制字符、非 ASCII 被拒绝；错误提示可理解。
- 恢复默认：一键回到默认 UA 并重载；自定义值清除。
- 免责声明可见；不把“通过 Vercel/Google 登录”作为验收条件。

### 3.4 版本号与签名管理

- `versionName`：来自 Git tag（`v1.2.3` → `1.2.3`）；本地默认 `0.1.0`。
- `versionCode`：tag/手动版本使用 `major * 10000 + minor * 100 + patch`（如 `1.2.3` → `10203`），并校验 `minor/patch <= 99`、`versionCode <= 2,100,000,000`；非 tag 的 debug 构建直接使用 `GITHUB_RUN_NUMBER`。
- 预发布：`v1.2.3-rc1` 不直接用于 GitHub Release；如需预发布，使用 `workflow_dispatch` 显式传入 `versionCode`，避免与稳定版冲突。
- 同一 tag 不允许重复发版；发版前检查 `gh release view <tag>`，存在则失败。
- 签名：
  - 本地：`keystore.properties`（**加入 .gitignore，不提交**）。
  - CI：`ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` 四个 Secrets；解码到 `$RUNNER_TEMP`。
  - 历史规划：`signingConfigs.release` 仅在环境变量齐全时创建；缺失时让 release 构建**快速失败**，不要回退 debug 签名。
  - **实际（v0.2.3+）**：`signingConfig = signingConfigs.findByName("release")`；四个环境变量缺失时该配置为 `null`，本地 `assembleRelease` 可能产出 `app-release-unsigned.apk`。CI 的 `apksigner verify` 会拦截；本地发版需人工确认 APK 已签名。
  - 构建后 `apksigner verify --print-certs` 校验；`mapping.txt` 作为 artifact 留存。
- 包名：不要使用 `org.tjc.erhema`；建议 `io.github.iyaoyaoo.erhema` 或类似自有命名空间，并在应用名标注“非官方”。

### 3.5 R8、资源压缩、图标与启动图

- Release：`minifyEnabled=true`、`shrinkResources=true`；debug 不混淆。
- `proguard-rules.pro` 保持最小：保留 `SourceFile/LineNumberTable` 便于崩溃定位；只有引入 JS 接口时才加 `@JavascriptInterface` keep 规则。不要整包 keep `android.webkit.**`。
- `mapping.txt` 上传 artifact；release 保留。
- `resConfigs` 仅保留 `en`、`zh-rCN`、`zh-rTW`（按实际），减少资源体积；站点内容不受影响。
- 无 native libs，使用 universal APK；不需要 ABI splits。
- 图标：
  - 优先从站点 `manifest.webmanifest` 的 icons 或站点 logo 获取；**使用前确认商标/版权授权**。
  - 生成 adaptive icon（foreground/background）与 monochrome；提供 512×512 商店图标（即使暂不上架）。
  - 若未获授权，使用中性文字/图形标识，避免直接复制官方 logo。
- 启动图：使用 Android 12 `SplashScreen` API（`androidx.core:core-splashscreen`）；老版本用 `windowBackground`；不新建 Splash Activity，避免冷启动变慢。

### 3.6 v1 验收标准

- `./gradlew :app:assembleDebug` 与 `:app:assembleRelease` 均成功。
- 默认 UA 下，真机 Android 10+（至少两台不同 WebView 版本）能进入 eRhema；若默认 UA 被 429 拦截，按 Gate 0 回退评审，**不把“用户改 UA”当作验收通过条件**。
- 阅读、搜索、音频“聆听”可用；外链在浏览器打开；返回键行为符合预期。
- 无网/错误页可用；429 时给出“用浏览器打开”的明确出口。
- UA 设置：默认/桌面 Chrome/自定义可切换；重启后保持；非法输入被拒绝；空值回退默认；恢复默认可用；切换后当前 URL 重载；下载/弹窗继承当前 UA；免责声明可见。
- Release APK 可安装、签名校验通过、版本号与 tag 一致。
- GitHub tag 触发 Release，包含 APK（可选 AAB）与 SHA256；失败时 artifacts 可下载。
- 仓库中无 keystore、密码、Token；`.gitignore` 生效。

---

## 4. GitHub Actions 流水线设计

### 4.1 触发条件

| 事件 | 行为 |
|---|---|
| `push` 到 `main` | 构建 debug APK，上传 artifact；不签名、不发 Release |
| `pull_request` | 构建 debug APK；不接触 Secrets；不发 Release |
| `push` tag `v*` | 构建签名 release APK（可选 AAB），创建 GitHub Release |
| `workflow_dispatch` | 手动构建；可输入版本号；用于补发/验证 |

- `concurrency`：同一 ref 只保留一个构建，`cancel-in-progress: true`。
- 权限：release 需要 `contents: write`；其他步骤尽量只读。不要使用 `pull_request_target`。
- 私有仓库注意 Actions 分钟数；PR/main 只跑 debug，tag 才跑 release。

### 4.2 JDK、Gradle 与缓存

- `ubuntu-latest`，JDK 17（Temurin）；AGP 8.x 与 JDK 17 兼容。
- GitHub 托管 runner 自带 Android SDK；如使用自定义镜像，需 `sdkmanager --licenses` 接受许可。
- 使用 `gradle/actions/setup-gradle@v4` 缓存 Gradle Wrapper 与依赖；缓存 key 包含 OS/JDK；不缓存 Secrets。
- `gradle.properties`：
  - `org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8`
  - `android.useAndroidX=true`
  - `android.nonTransitiveRClass=true`
  - `kotlin.code.style=official`
- 版本锁定：Gradle Wrapper、AGP、Kotlin 全部固定版本，不使用 `latest`；升级单独 PR 验证。

### 4.3 版本号注入

- tag 形如 `v1.2.3`：`versionName=1.2.3`，`versionCode=10203`。
- 非 tag：`versionName=0.0.<run_number>`，`versionCode=<run_number>`（仅 debug）。
- 通过 `-PversionName=... -PversionCode=...` 传给 Gradle；`build.gradle.kts` 读取 `providers.gradleProperty`。
- tag 格式不合法、版本号映射溢出、release 已存在 → 构建失败并输出明确原因。

### 4.4 签名

- tag 构建时解码 `ANDROID_KEYSTORE_BASE64` 到 `$RUNNER_TEMP/release.keystore`。
- 用 `keytool -list` 校验 keystore 可读；密码通过环境变量传入，不写在命令行参数里。
- 历史规划：Gradle 从环境变量读取路径/密码/alias；缺失时 `throw GradleException`，不要静默产出未签名 APK。
- **实际（v0.2.3+）**：缺失时不 `throw`，而是 `signingConfig = null`，可能产出 unsigned APK；CI 的 `apksigner verify` 负责拦截，本地发版需人工确认。
- 构建后 `apksigner verify`；`mapping.txt` 与 APK/AAB 一起上传。
- 发版后清理临时 keystore（runner 临时目录本身会销毁，但仍建议显式 `rm`）。

### 4.5 产物与 Release

- debug：`app-debug.apk` + `mapping`（如有）→ artifact，保留 14 天。
- release：`app-release.apk`、`app-release.aab`（可选）、`mapping.txt`、`SHA256SUMS.txt` → artifact；tag 时附加到 Release。
- Release 正文：自动生成 release notes；补充站点 URL、版本号、versionCode、构建 commit、SHA256。
- 不覆盖已存在的 tag/release；不使用 `--clobber`。
- AAB 仅作为附加产物：GitHub 用户无法直接安装 AAB，APK 才是主产物。

### 4.6 失败可诊断

- Gradle 使用 `--stacktrace --info`（或 `--stacktrace` + 关键步骤 `--info`），保留完整日志。
- 失败时上传：`app/build/reports/`、`app/build/test-results/`、lint 结果、`mapping.txt`（若生成）。
- 工作流日志中不要打印 Secrets；对 keystore 解码失败、tag 冲突、签名校验失败分别给出明确 `echo`。
- artifact 名称包含 run id / version，便于定位。

### 4.7 关键 YAML 骨架

```yaml
name: android-ci

on:
  push:
    branches: [main]
    tags: ["v*"]
  pull_request:
  workflow_dispatch:
    inputs:
      version_name:
        description: "可选：手动指定 versionName，例如 1.2.3"
        required: false
        type: string

permissions:
  contents: read

concurrency:
  group: android-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 30
    permissions:
      contents: write   # 仅 tag 发 Release 需要；如拆分 job 可下沉到 release job

    steps:
      - name: Checkout
        uses: actions/checkout@v4
        with:
          fetch-depth: 0

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "17"

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          cache-read-only: false

      - name: Resolve version
        id: ver
        shell: bash
        env:
          INPUT_VERSION_NAME: ${{ inputs.version_name }}
        run: |
          set -euo pipefail
          IS_RELEASE="false"
          if [[ "${GITHUB_REF}" == refs/tags/v* ]]; then
            VERSION_NAME="${GITHUB_REF_NAME#v}"
            IS_RELEASE="true"
          elif [[ -n "${INPUT_VERSION_NAME}" ]]; then
            VERSION_NAME="${INPUT_VERSION_NAME}"
          else
            VERSION_NAME="0.0.${GITHUB_RUN_NUMBER}"
            VERSION_CODE="${GITHUB_RUN_NUMBER}"
          fi
          if [[ "${IS_RELEASE}" == "true" || -n "${INPUT_VERSION_NAME}" ]]; then
            CORE="${VERSION_NAME%%-*}"
            if [[ ! "${CORE}" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
              echo "versionName 必须是 X.Y.Z 或 X.Y.Z-suffix: ${VERSION_NAME}" >&2
              exit 1
            fi
            IFS=. read -r MAJOR MINOR PATCH <<< "$CORE"
            MAJOR=$((10#${MAJOR})); MINOR=$((10#${MINOR})); PATCH=$((10#${PATCH}))
            if (( MINOR > 99 || PATCH > 99 )); then
              echo "versionName 的 minor/patch 必须 <= 99: ${VERSION_NAME}" >&2
              exit 1
            fi
            VERSION_CODE=$((MAJOR * 10000 + MINOR * 100 + PATCH))
            if (( VERSION_CODE > 2100000000 )); then
              echo "versionCode 超出 Android 上限: ${VERSION_CODE}" >&2
              exit 1
            fi
          fi
          echo "name=${VERSION_NAME}" >> "$GITHUB_OUTPUT"
          echo "code=${VERSION_CODE}" >> "$GITHUB_OUTPUT"
          echo "versionName=${VERSION_NAME}, versionCode=${VERSION_CODE}"

      - name: Verify tag is new (release only)
        if: startsWith(github.ref, 'refs/tags/v')
        env:
          GH_TOKEN: ${{ github.token }}
        run: |
          if gh release view "${GITHUB_REF_NAME}" >/dev/null 2>&1; then
            echo "Release ${GITHUB_REF_NAME} 已存在，拒绝覆盖" >&2
            exit 1
          fi

      - name: Decode keystore (release only)
        if: startsWith(github.ref, 'refs/tags/v')
        env:
          KEYSTORE_BASE64: ${{ secrets.ANDROID_KEYSTORE_BASE64 }}
          STORE_PASS: ${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
        run: |
          set -euo pipefail
          test -n "${KEYSTORE_BASE64:-}" || { echo "缺少 ANDROID_KEYSTORE_BASE64" >&2; exit 1; }
          echo "$KEYSTORE_BASE64" | base64 -d > "$RUNNER_TEMP/release.keystore"
          test -s "$RUNNER_TEMP/release.keystore" || { echo "keystore 解码为空" >&2; exit 1; }
          keytool -list -keystore "$RUNNER_TEMP/release.keystore" -storepass "$STORE_PASS" >/dev/null

      - name: Build debug
        if: ${{ !startsWith(github.ref, 'refs/tags/v') }}
        run: |
          ./gradlew :app:assembleDebug \
            -PversionName="${{ steps.ver.outputs.name }}" \
            -PversionCode="${{ steps.ver.outputs.code }}" \
            --stacktrace --info

      - name: Build release (signed)
        if: startsWith(github.ref, 'refs/tags/v')
        env:
          ANDROID_KEYSTORE_PATH: ${{ runner.temp }}/release.keystore
          ANDROID_KEYSTORE_PASSWORD: ${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
          ANDROID_KEY_ALIAS: ${{ secrets.ANDROID_KEY_ALIAS }}
          ANDROID_KEY_PASSWORD: ${{ secrets.ANDROID_KEY_PASSWORD }}
        run: |
          ./gradlew :app:assembleRelease :app:bundleRelease \
            -PversionName="${{ steps.ver.outputs.name }}" \
            -PversionCode="${{ steps.ver.outputs.code }}" \
            --stacktrace --info

      - name: Verify APK signature (release only)
        if: startsWith(github.ref, 'refs/tags/v')
        run: |
          APK_PATH="$(find app/build/outputs/apk/release -name '*.apk' | head -n1)"
          test -n "$APK_PATH" || { echo "未找到 release APK" >&2; exit 1; }
          apksigner verify --print-certs "$APK_PATH"

      - name: Generate checksums (release only)
        if: startsWith(github.ref, 'refs/tags/v')
        run: |
          mkdir -p app/build/outputs/apk/release
          sha256sum app/build/outputs/apk/release/*.apk > app/build/outputs/apk/release/SHA256SUMS.txt

      - name: Upload build artifacts
        uses: actions/upload-artifact@v4
        with:
          name: android-${{ steps.ver.outputs.name }}-${{ github.run_id }}
          path: |
            app/build/outputs/apk/**/*.apk
            app/build/outputs/bundle/**/*.aab
            app/build/outputs/mapping/**/mapping.txt
            app/build/outputs/apk/release/SHA256SUMS.txt
          if-no-files-found: error
          retention-days: 14

      - name: Create GitHub Release
        if: startsWith(github.ref, 'refs/tags/v')
        uses: softprops/action-gh-release@v2
        with:
          tag_name: ${{ github.ref_name }}
          name: eRhema ${{ steps.ver.outputs.name }}
          generate_release_notes: true
          fail_on_unmatched_files: true
          files: |
            app/build/outputs/apk/release/*.apk
            app/build/outputs/bundle/release/*.aab
            app/build/outputs/apk/release/SHA256SUMS.txt

      - name: Upload diagnostics on failure
        if: failure()
        uses: actions/upload-artifact@v4
        with:
          name: diagnostics-${{ github.run_id }}
          path: |
            app/build/reports/
            app/build/test-results/
          if-no-files-found: ignore
          retention-days: 7
```

> 说明：上面是骨架，不是最终实现。实际落地时建议把“debug 构建”和“tag release”拆成两个 job，进一步收紧 `contents: write` 权限；并把 action 固定到 SHA（供应链安全）。另外需确保 `apksigner` 在 PATH 中（否则改用 `$ANDROID_HOME/build-tools/<version>/apksigner`），并确认仓库中的 `gradlew` 有可执行权限。

### 4.8 Secrets 清单

| Secret | 用途 | 备注 |
|---|---|---|
| `ANDROID_KEYSTORE_BASE64` | release keystore 的 Base64 | 本地生成，勿提交 |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 密码 | 高敏感 |
| `ANDROID_KEY_ALIAS` | key alias | 通常非敏感 |
| `ANDROID_KEY_PASSWORD` | key 密码 | 高敏感 |

本地一次性生成（示例，勿在文档中记录真实密码）：

```bash
keytool -genkeypair -v \
  -keystore release.keystore \
  -alias erhema \
  -keyalg RSA -keysize 4096 -validity 10000
base64 -i release.keystore | tr -d '\n' > keystore.b64
```

### 4.9 发版流程

1. 合并到 `main`，确认 debug workflow 通过。
2. 更新版本号/变更说明，创建 tag：`git tag v1.0.0 && git push origin v1.0.0`（**本次规划不执行**）。
3. 观察 tag workflow：签名、构建、校验、创建 Release。
4. 下载 APK，校验 `SHA256SUMS.txt`，在两台真机安装验证。
5. 如需回滚：保留上一版 Release；不要删除 tag；发新 patch 版本。

---

## 5. 阻碍预判与备选方案

### 5.1 站点/运行时

| 风险 | 触发信号 | 影响 | 可执行应对 |
|---|---|---|---|
| Vercel 人机校验拦截 WebView | 页面停留挑战页；`429`；`x-vercel-mitigated: challenge` | 应用不可用 | 真机 Spike 优先验证；失败则用 Custom Tabs/系统浏览器兜底；联系站点方允许列表/提供 API；必要时重新定义产品为“浏览器快捷入口”。**默认不自动伪装 UA；用户可控 UA 设置仅用于兼容性，不把改 UA 当绕过手段；不破解挑战。** |
| 用户切换 UA 后行为变化 | 页面仍移动布局/排版错乱；登录、音频或下载异常；Vercel 仍 429 或结果变化 | 体验不一致；用户误以为“改 UA 就能绕过” | 明确“仅桌面版/兼容性”定位与免责声明；应用前确认重载；保留默认/恢复默认；显示当前 UA；不承诺通过校验/登录；不自动轮换 UA。 |
| Google 登录被拒 | 登录页 `403 disallowed_useragent` 或空白 | 账户功能不可用 | 先用 WebView 实测；失败切 Custom Tabs/浏览器；v1 不把登录作为硬验收；用户自定义 UA 可能改变结果，但不保证；不把改 UA 作为修复手段；若必须，需站点/后端配合原生 OAuth，另立项目。 |
| OAuth Cookie 不共享 | 浏览器登录成功，App 仍未登录 | 笔记/书签不可用 | 优先全部在 WebView 内完成；`CookieManager` 持久化；不要清 Cookie；接受 Custom Tabs 的隔离限制并提示。 |
| CSP 限制 | DevTools 报 CSP violation；脚本/接口被阻断 | 页面功能缺失 | 实际注入 `assets/page-fix.js` 与最小 CSS；`<style>` 被拦截时用元素内联样式兜底；不尝试关闭 CSP；若脚本失效，按站点自身 CSP/改版排查并反馈站点。 |
| 混合内容 | 控制台 `Mixed Content` 报错 | 图片/音频/接口失败 | `MIXED_CONTENT_NEVER_ALLOW`；定位 http 资源；要求站点改 https；不要全局放宽。 |
| X-Frame-Options | 仅在使用 iframe 时相关 | 当前无影响 | 保持顶层加载；不引入 iframe 包裹。 |
| Cloudflare/其他边缘 | 403/500、CORS 错误 | API 不可用 | 站点当前主域是 Vercel；旧 API 曾用 Cloudflare。以真机网络日志为准；不尝试绕过；必要时反馈站点。 |
| 绝对链接跳出壳 | 点击后跳到外部域名 | 用户迷失/无法返回 | `shouldOverrideUrlLoading` 白名单；站内保留，站外 Custom Tabs；返回键回 App。 |
| 下载不工作 | 点击下载无反应；`blob:` | 资料无法保存 | http/https 用 DownloadManager；blob/data 用浏览器兜底或后续 WebMessageListener；记录失败日志。 |
| 上传不工作 | 文件选择器不弹 | 无法上传 | 实现 `onShowFileChooser`；使用 SAF；检查站点是否真的有 `<input type=file>`。 |
| 弹窗/导出失败 | `window.open` 无反应；Google Docs 打不开 | 分享/导出失败 | `setSupportMultipleWindows` + `onCreateWindow`；外域用 Custom Tabs；国内网络下 Google Docs 本身不可用，需提示。 |
| 字体/中文排版 | 字体缺失、行高异常、繁体错字 | 阅读体验差 | 不覆盖站点 CSS；测试 zh-Hans/zh-Hant；系统字体放大；失败反馈站点。 |
| 深色模式 | 页面过暗/双重变暗/状态栏不协调 | 可读性差 | 不强制算法深色；跟随站点 `prefers-color-scheme`；状态栏同步；提供浅色兜底。 |
| 站点改版 | 路由/登录/接口变化 | 壳功能失效 | 壳只做通用 WebView 能力；不硬编码业务 DOM；错误页可诊断；关注站点变更。 |
| 国内网络 | Google 登录/Google Docs/Google Fonts 不可达；Vercel 访问不稳定 | 部分功能不可用 | 明确提示；不内置翻墙/代理；阅读/音频若依赖境外资源也可能受影响；验收需覆盖目标网络。 |
| 与官方 App 冲突/IP | 包名/图标/名称相似；公开分发 | 法律/商店风险 | 使用自有包名；标注“非官方”；不公开分发/不上架；使用 logo/图标前取得授权。 |

### 5.2 构建环境

| 风险 | 触发信号 | 影响 | 可执行应对 |
|---|---|---|---|
| Gradle 依赖下载慢 | 构建超时、`Could not resolve` | CI 不稳定 | `gradle/actions/setup-gradle` 缓存；优先 `google()`/`mavenCentral()`；必要时配置可信镜像并记录；不要提交不明仓库。 |
| Android SDK 许可 | `license not accepted` | 构建失败 | GitHub 托管 runner 通常已接受；自定义镜像执行 `sdkmanager --licenses` 并逐条确认。 |
| keystore 解码失败 | `base64: invalid input`、keytool 报错 | release 失败 | 校验 Base64 单行、文件非空；`keytool -list` 预检；Secrets 名称/大小写核对；失败即停。 |
| AGP/Gradle/JDK 不兼容 | `Unsupported class file`、AGP 要求 JDK | 构建失败 | 固定 AGP 8.x + Gradle 8.x + JDK 17；不要追最新；升级单独 PR 验证。 |
| Kotlin/Compose 版本冲突 | 编译错误 | 构建失败 | 不使用 Compose；Kotlin 版本与 AGP 匹配；锁定版本。 |
| 缓存污染/密钥泄漏 | 缓存包含敏感文件 | 安全风险 | 只缓存 Gradle 依赖；不缓存 `$RUNNER_TEMP`；Secrets 不落盘到 workspace。 |

### 5.3 发布

| 风险 | 触发信号 | 影响 | 可执行应对 |
|---|---|---|---|
| APK 体积过大 | >10 MB | 下载/安装体验差 | 无 native libs；R8/shrinkResources；`resConfigs`；检查是否误引入框架/大资源。 |
| Release 权限不足 | `Resource not accessible by integration` | 无法创建 Release | 仓库 Settings → Actions → Workflow permissions 设为 Read and write；YAML `contents: write`；私有仓库确认 Actions 启用。 |
| tag 与 versionCode 冲突 | tag 已存在/Release 已存在/versionCode 重复 | 发版失败或覆盖 | tag 不可变；发版前 `gh release view` 检查；versionCode 严格映射；预发布不直接发 Release；不 `--clobber`。 |
| AAB 无法直接安装 | 用户下载 AAB | 投诉 | APK 为主产物；AAB 仅作附加/未来 Play；Release 说明写清楚。 |
| Secrets 泄漏 | 日志出现密码/keystore | 严重安全风险 | GitHub Secrets 掩码；不 `echo` 密码；不上传 keystore；PR 不接触 Secrets。 |
| 私有仓库 Actions 分钟数 | 额度耗尽 | 构建停止 | 只在 PR/main 跑 debug；tag 跑 release；缓存；必要时自托管 runner。 |
| Play 政策 | 上架被拒 | 无法分发 | 本项目只走 GitHub Releases；纯 WebView 壳有“最低功能”风险；如要上架，先做差异化功能与授权。 |

---

## 6. 自省机制（防跑题）

### 6.1 每个阶段结束必须回答的固定问题

1. 当前工作是否仍在“**最小可用 WebView 壳 + CI 发版**”范围内？
2. 是否引入了不必要的框架/依赖/权限/服务（Capacitor、Flutter、Compose、数据库、推送、统计 SDK 等）？
3. 是否擅自扩大了需求（离线全量圣经、原生账号、笔记同步、播放器、TTS、深链、上架商店）？
4. 新增代码是否仍能用“一个 Activity + 一个主 WebView + 少量系统集成”解释？
5. 是否在真机上验证了站点加载、返回键、外链、音频、下载/弹窗中的至少关键路径？
6. 是否没有提交 keystore、密码、Token、签名文件？
7. release 产物是否可安装、版本号单调、可回滚、可校验 SHA256？
8. 构建失败时，是否能从日志/artifact 定位到具体步骤？
9. UA 设置是否仍只是用户可控的兼容性开关？是否验证了默认/桌面 Chrome/自定义、空值/非法输入、持久化、恢复默认、重载，以及下载/弹窗继承？是否没有把它宣传为绕过 Vercel/登录限制的手段？

### 6.2 触发回退/暂停的判据

出现以下任一情况，**停止继续加功能**，回到方案评审：

- 两台以上真机/两个以上 WebView 版本均无法通过 Vercel 校验，且没有站点方认可的解决方案。
- Google 登录是硬需求，但 WebView 被 Google 拒绝，且无法通过站点/后端配合解决。
- 历史红线：需要修改站点、抓取/镜像内容、注入大段 JS，或**默认自动伪装 UA、把 UA 修改作为绕过 Vercel/登录限制的手段**，或对外承诺“改 UA 可通过校验/登录”才能继续。
- **实际注记（v0.2.3+）**：已注入约 11.4KB `assets/page-fix.js` + 17.8KB `assets/t2s.txt`，属于显示层修复，不修改站点数据/Cookie/服务端内容。若未来需要注入站点业务逻辑、修改站点数据或绕过安全挑战，仍视为停止条件。
- 为解决 WebView 问题而引入 Capacitor/Cordova/Flutter/React Native 等框架。
- APK 体积 >10 MB 或构建时间 >10 分钟，且优化后仍无改善。
- CI 连续两次无法完成签名/Release，且原因未定位。
- 需求扩展到 Play 上架、官方品牌、支付、账号体系、离线全量内容，但没有书面授权与独立评审。

### 6.3 变更控制

- 新增依赖：必须说明“不用它会缺什么”，且不能是框架级依赖；默认拒绝。
- 新增权限：必须说明用户可见收益与降级方案；默认不申请。
- 新增页面/功能：先写入 v1 范围外清单，等壳稳定后再评审。
- 站点适配：只做通用 WebView 配置与系统集成；不为某个 DOM 结构写死逻辑。
- 每次提交前跑自检清单；不通过则不提交。

### 6.4 阶段门禁

| 阶段 | 门禁（必须通过才进入下一阶段） |
|---|---|
| Gate 0：Spike | 真机 WebView 能进入站点；确认 429 是否发生；确认 Google 登录是否被拒；确认音频可播；记录默认 UA 与桌面 Chrome 预设下的表现（只记录，不作为绕过承诺） |
| Gate 1：壳 | 阅读/搜索/音频可用；返回键/外链/错误页正常；无崩溃；UA 设置：默认/预设/自定义、持久化、非法输入、恢复默认、重载、下载/弹窗继承均验证 |
| Gate 2：CI | debug 构建成功；tag release 签名成功；Release 附加 APK；失败可诊断 |
| Gate 3：发布 | 两台真机安装成功；SHA256 校验；上一版可回滚；无 Secrets 泄漏 |

---

## 7. 可直接复用的“任务提示词”

以下提示词供后续实现阶段直接使用；使用时把路径/仓库名替换为实际值。

```text
目标
在 /Users/ctpro/Downloads/bible_tjc_org 实现一个“最小可用”的 Android WebView 壳，并用 GitHub Actions 构建、通过 GitHub Releases 发布 APK（必要时附加 AAB）。只做封装与发版，不改站点、不抓取内容。

范围（必须做）
1. 纯 Kotlin + AndroidX + 单 Activity + 单主 WebView；不引入 Compose、Capacitor、Cordova、Flutter、React Native。
2. 启动加载 https://bible.tjc.org/home?lang=zhs（base URL 可配置）。
3. WebView 基础配置：JS、DOM Storage、Cookie、Safe Browsing、禁止文件访问、禁止明文；release 关闭 WebView 调试。
4. 系统集成：返回键（弹窗 → canGoBack → 双击退出）、外链 Custom Tabs/系统浏览器、window.open 弹窗、http/https 下载（DownloadManager）、文件选择器（SAF）、错误页/无网提示、429 时“用浏览器打开”。
5. 生命周期：onPause/onResume、pauseTimers、Cookie flush；音频前台播放，切后台暂停；不做后台播放/前台服务。
6. 多语言/深色/中文排版：不覆盖站点 CSS；跟随站点与系统；不强制算法深色。
7. 版本号：tag vX.Y.Z → versionName=X.Y.Z，versionCode=X*10000+Y*100+Z；tag 不可重复发版。
8. 历史规划：签名 keystore 只从 CI Secrets 读取；缺失时 release 快速失败；构建后 apksigner 校验。**实际（v0.2.3+）**：缺失签名时不 fail-fast，可能产出 unsigned APK；CI 的 `apksigner verify` 会拦截，本地发版需人工确认。
9. R8：release 开启 minify + shrinkResources；保留 mapping.txt。
10. GitHub Actions：push main / PR 构建 debug artifact；push tag v* 构建签名 release 并创建 Release，附加 APK（可选 AAB）与 SHA256；失败上传 reports；不使用 pull_request_target。
11. UA 设置（v1）：设置入口；默认 WebView / 桌面 Chrome 预设 / 自定义；SharedPreferences 持久化；启动前应用；切换后重载当前 URL（必要时重建 WebView）；校验 1–512 字符、拒绝 CR/LF/控制字符、非 ASCII、空值回退默认；恢复默认；免责声明；下载/弹窗继承当前 UA。

禁止项
- 历史规划：不修改、镜像、抓取、批量下载 bible.tjc.org 的内容；不绕过 Vercel 安全挑战；不默认自动伪装/伪造 UA；不把 UA 修改作为绕过 Vercel/登录限制的手段，不承诺改 UA 能通过校验/登录；不注入大段 JS 修改站点行为。
- **实际（v0.2.3+）**：仅注入 `assets/page-fix.js` + `assets/t2s.txt` 做显示层修复（顶部工具条、品牌隐藏、回顶、繁转简、主题上报）；不修改站点数据/Cookie/服务端内容，不注入业务逻辑，不绕过安全挑战。
- 不实现原生账号/笔记/支付/推送/TTS/离线全量圣经；不承诺登录/离线一定可用。
- 不使用官方包名 org.tjc.erhema、官方图标/名称对外分发；不上架 Google Play/国内商店；不公开分发。
- 不提交 keystore、密码、Token、签名文件；不 commit/push 除非用户明确要求。
- 不引入框架级依赖；不为单个 DOM 结构写死逻辑。

验收标准
- ./gradlew :app:assembleDebug 与 :app:assembleRelease 成功。
- 默认 UA 下，真机 Android 10+ 能进入 eRhema；若默认 UA 被 429 拦截，按 Gate 0 回退评审，不以用户改 UA 作为通过条件；阅读/搜索/音频可用。
- 外链在浏览器打开；返回键符合预期；无网/错误页可用；429 有明确出口。
- UA 设置可切换默认/桌面 Chrome/自定义，重启后保持；非法输入被拒绝；空值回退默认；恢复默认可用；切换后重载；下载/弹窗继承；免责声明可见；不承诺通过 Vercel/Google 登录。
- release APK 可安装、签名校验通过、版本号与 tag 一致；GitHub Release 含 APK + SHA256。
- 失败时能从日志/artifact 定位；仓库无 Secrets/keystore。

交付物
- Android 工程（单模块）、.github/workflows/android.yml、.gitignore、README 构建/发版说明。
- 如有必要更新 docs/plan.md；不创建无关文档。

执行顺序
1. 先做真机 WebView Spike（站点加载、429、Google 登录、音频、下载/弹窗），记录结果。
2. Spike 通过后再搭工程骨架与主 WebView。
3. 完成系统集成、错误处理与 UA 设置。
4. 接入 CI，先 debug，再 tag release。
5. 验证 UA 默认/预设/自定义/持久化/恢复默认，并记录其与 429/Google 登录的关系（不承诺成功）。
6. 两台真机验收，输出简短报告；遇到 Gate 0/1/2/3 失败按自省清单暂停并回报。

遇到以下情况立即停止并回报
- 两台以上真机/两个以上 WebView 版本仍被 429 拦截。
- Google 登录是硬需求且被 disallowed_useragent 拒绝。
- 需要默认自动伪装 UA、把 UA 修改作为绕过手段、绕开安全挑战或修改站点才能继续。
- 需要引入框架或扩大需求范围。
```

---

## 附录 A：关键证据摘要

```text
GET/HEAD https://bible.tjc.org/
HTTP/2 429
server: Vercel
x-vercel-mitigated: challenge
content-type: text/html; charset=utf-8
x-vercel-challenge-token: ...

HTTP http://bible.tjc.org/
HTTP/1.0 308 Permanent Redirect
Location: https://bible.tjc.org/

GET https://bible.tjc.org/manifest.json
→ 站点自定义 404（浏览器观察；curl 仍为 429）

2026-12-09 复核（curl）
- /、/home、/home?lang=zhs、/read、/credits、/privacy、
  /manifest.json、/manifest.webmanifest、/sw.js → 均 429

当前应用（浏览器观察）
- URL: https://bible.tjc.org/home?lang=zhs
- 标题: eRhema
- 导航: 阅读 / 探索 / 地图 / 文库
- 登录: 设置 → 使用 Google 登录
- 音频: 阅读页“聆听” → 底部播放器（上一节/暂停/下一节、1×、进度、停止）
- 分享: Word/Google Docs、图片、笔记、试算表
- 离线: 设置中有语言套件/有声圣经下载
- 外链: http://tjc.org/zh、https://www.Lockman.org
- manifest: <link rel="manifest" href="https://bible.tjc.org/manifest.webmanifest">
- service worker: 已注册，scope https://bible.tjc.org/；active script https://bible.tjc.org/service-worker.js
```

> 注意：以上 429 页面不是应用真实响应；CSP/HSTS/X-Frame 等应用响应头仍需在真机/DevTools 中复核。

## 附录 B：实施前必须完成的 Spike 清单

- [ ] Android 10、13、14 各至少一台真机/模拟器；WebView 版本记录。
- [ ] 冷启动加载 `/home?lang=zhs`，观察是否出现 Vercel 挑战、停留时长、是否最终进入。
- [ ] 若出现 429：记录**默认 UA**、WebView 版本、网络出口、Cookie；尝试 Custom Tabs 对照；不把修改 UA 作为绕过手段。
- [ ] UA 设置：默认 / 桌面 Chrome 预设 / 自定义切换；重启后持久化；恢复默认。
- [ ] UA 校验：空值回退默认；超长、CR/LF、控制字符、非 ASCII 被拒绝；错误提示清晰。
- [ ] UA 应用：切换后当前 URL 重载；`window.open` 子 WebView 与下载请求继承当前 UA。
- [ ] 分别记录**默认 UA**与**桌面 Chrome 预设**下的 429/Google 登录结果（只记录，不承诺成功）。
- [ ] Google 登录：点击“使用 Google 登录”，记录是否 `disallowed_useragent`、是否弹窗、登录后 App 内是否保持登录（默认 UA 与桌面 UA 各测一次）。
- [ ] 音频“聆听”：播放/暂停/切换/进度；切后台行为。
- [ ] 分享/导出：Word/Google Docs、图片、笔记、试算表；`window.open` 行为。
- [ ] 下载：离线语言套件/有声圣经；是否 blob/data；DownloadManager 是否收到请求。
- [ ] 外链：tjc.org、Lockman.org；是否跳出 WebView；返回是否正常。
- [ ] 深色模式、系统字体放大 1.3×、简体/繁体排版。
- [ ] 国内网络（如适用）：Google 登录/Google Docs/字体/Vercel 可达性。
- [ ] 记录以上结果，更新本计划的风险表；未通过 Gate 0 不进入实现。

## 附录 C：参考来源

- eRhema 站点：<https://bible.tjc.org/>
- Wayback 历史快照（旧版，仅历史参考）：<https://web.archive.org/web/20251207155236/https://bible.tjc.org/>
- 官方 Android 应用（Google Play 第三方统计页）：<https://chrome-stats.com/d/org.tjc.erhema>
- 官方 Android 应用（第三方分发页）：<https://www.pgyer.com/apk/zh-Hans/apk/org.tjc.erhema>
- 第三方应用信息页：<https://www.freeappy.com/app/e-rhema-bible-app/org.tjc.erhema>
- TWA / Digital Asset Links 说明（实现阶段参考）：<https://developer.android.com/topic/google-play-instant/overview/trusted-web-activity>
- Google Play “Spam and Minimum Functionality” 政策（如未来上架需复核）：<https://support.google.com/googleplay/android-developer/answer/9898842>

---

## 附录 D：本规划的明确边界

- 本文**没有**创建 Android 工程、没有写实现代码、没有修改 README、没有 commit/push。
- 本文的“当前站点”结论以 2026-12-09 浏览器观察为准；429 导致未能获取应用真实 headers/HTML，实施前必须复核。
- 本文的 TWA、Capacitor、Flutter 体积/维护判断为方案级估算，不是基准测试。
- 是否公开分发、是否上架、是否使用官方名称/图标，需站点方授权与独立评审；本文默认“非官方、私有、自用”。
