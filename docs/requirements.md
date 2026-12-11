# 需求文档：eRhema 非官方 Android 封装

> 状态：v0.2.3 已实现需求基线  
> 对应代码：`main` @ `a64afee`（tag `v0.2.3`）  
> 关联文档：[README](../README.md) · [架构与实现](./architecture.md) · [进度与路线图](./progress.md) · [历史规划稿](./plan.md)

## 1. 目标

在 Android 上用**最小原生壳**稳定打开 <https://bible.tjc.org/>，让用户获得接近站点的阅读体验，并补齐 WebView 在系统集成上的缺口（返回、外链、弹窗、下载、上传、错误出口、安全区、主题状态栏），同时提供少量不修改站点内容的阅读辅助能力（繁转简、回顶、品牌隐藏、UA 选择）。

成功标准不是“复刻站点”，而是：

1. 冷启动能进入站点并完成阅读、搜索、音频播放等核心路径。
2. 系统级交互（返回、外链、下载、分享）不把用户困在壳里。
3. 站点不被控时，壳能诊断、能降级、能换浏览器出口。
4. 发版可重复：CI 构建、签名校验、Release 下载、版本号与 tag 一致。

## 2. 用户与场景

| 用户 | 场景 | 关键诉求 |
|---|---|---|
| 个人自用者 | 手机阅读/聆听，桌面图标直达 | 打开快、返回不误退、章节滚动后可快速回顶 |
| 繁体内容用户 | 站点部分内容为繁体，希望统一显示简体 | 繁转简可开关、不破坏输入和链接 |
| 桌面版偏好者 | 站点移动布局异常时尝试桌面 UA | UA 可切换、可恢复默认、有免责声明 |
| 维护者 | 改代码后构建、发版、回滚 | 一条命令构建、tag 即发版、失败可定位 |
| 接手人 | 换机器/换人继续开发 | 文档能覆盖环境、签名、CI、历史决策 |

## 3. 功能需求

优先级：**P0** 核心可用；**P1** 体验与合规；**P2** 辅助能力。

### R1 加载站点（P0）

- 冷启动加载 `https://bible.tjc.org/home?lang=zhs`。
- 进程被杀后恢复：优先 `WebView.restoreState()`；恢复失败则重新加载首页。
- 原因：站点是 PWA/SPA，首页带 `lang=zhs` 可确保默认简体入口；恢复历史可减少用户重新找章节。

实现：[MainActivity.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L67)、[onCreate](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L389)、[onSaveInstanceState](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L921)。

### R2 单 Activity + 单主 WebView（P0）

- 不引入 Compose、Capacitor、Cordova、Flutter、React Native；不拆 feature 模块、不引入 DI/数据库/网络库。
- 只有一个 `MainActivity` 和一个主 `WebView`；弹窗时才创建临时第二个 WebView。
- 原因：壳层只做 WebView 配置与系统集成，框架会放大体积、启动开销和维护面，不解决站点问题。

实现：[MainActivity.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L52)、[activity_main.xml](../app/src/main/res/layout/activity_main.xml)。

### R3 返回与导航（P0）

- 返回优先级：**弹窗打开 → 先关闭弹窗**；否则 `canGoBack()` → `goBack()`；否则 2 秒内再次返回才退出，首次提示“再按一次返回退出”。
- 不注入路由补丁、不改写站点 History；SPA 的历史由站点自身维护。
- 原因：WebView 的 `canGoBack` 依赖站点是否使用 History API；强行补路由会与站点冲突。双击退出避免误触直接丢失阅读位置。

实现：[handleBack](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L823)、[OnBackPressedCallback](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L436)。

### R4 外链与 URL 策略（P0）

- `bible.tjc.org`、`www.bible.tjc.org` 留在 WebView。
- Google 登录必需域名留在 WebView：`accounts.google.com`、`accounts.googleusercontent.com`、`myaccount.google.com`、`ssl.gstatic.com`、`www.gstatic.com`、`apis.google.com`。
- 其他 `http`/`https` 用 Custom Tabs 打开；Custom Tabs 失败回退 `ACTION_VIEW`。
- `mailto:`、`tel:`、其他 scheme 交给系统 Intent；`ActivityNotFoundException` 时给出“用浏览器打开”的提示。
- 自定义 scheme `erhema://open-browser` 用于本地错误页跳系统浏览器。
- 原因：站内阅读不能跳出壳；外域跳到浏览器可避免在 WebView 内处理未知登录/支付/下载流程。Google 登录留在同一 CookieJar 才有机会保持登录态。

实现：[handleUrl](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L643)、[isAuthHost](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L671)、[openExternal](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L685)。

### R5 弹窗 `window.open` / `target="_blank"`（P1）

- 开启 `setSupportMultipleWindows(true)` 与 `javaScriptCanOpenWindowsAutomatically`。
- `onCreateWindow` 创建临时 WebView，放进全屏 `Dialog`；继承当前 UA、JS、DOM Storage、禁止文件访问等配置。
- 弹窗内后续导航走统一 `handleUrl`，外域链接会转 Custom Tabs；初始 `window.open` 目标由弹窗 WebView 直接承载，创建时无法预判外域。
- 关闭弹窗时 `destroy()` 并清理引用；返回键优先关闭弹窗。
- 已知限制：弹窗 WebView **不注入** `pageFixScript`，因此繁转简、品牌隐藏、回顶/主题桥在弹窗页不生效。这是当前实现的取舍，不是站点行为。
- 原因：站点导出/预览/登录可能依赖 `window.open`；不实现会表现为“点击无反应”。用 Dialog 承载可避免新增 Activity 和任务栈复杂度。

实现：[onCreateWindow](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L557)、[onCloseWindow](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L618)。

### R6 下载（P1）

- 仅处理 `http`/`https`；使用系统 `DownloadManager`，保存到公共 `Downloads` 目录（按文件名）。
- 请求携带 Cookie 与当前 UA；允许移动网络与漫游。
- Android 13+ 下载前请求 `POST_NOTIFICATIONS`；拒绝时提示“下载可能没有通知”，不阻断下载。
- `blob:` / `data:` 等非 http(s) URL：提示“该下载类型暂不支持”，并打开当前站点到浏览器。
- 原因：`DownloadListener` 拿不到 blob 的可用 URL；用 DownloadManager 能复用系统通知、断点与文件管理，避免自建下载器。

实现：[setDownloadListener](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L479)、[handleDownload](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L771)。

### R7 上传/文件选择（P1）

- `onShowFileChooser` + `ActivityResultContracts.OpenMultipleDocuments`，MIME 固定 `*/*`，支持多选与取消。
- 不申请存储权限；使用 SAF 临时 URI 授权。
- 原因：站点当前没有明显上传入口，但 WebView 必须具备通用能力；SAF 避免存储权限与 Android 版本差异。
- 已知限制：没有把站点 `accept` 类型传入选择器，用户可选择任意文件。

实现：[onShowFileChooser](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L622)、[fileChooserLauncher](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L368)。

### R8 错误页、无网与 429/403（P0）

- 主框架 `onReceivedError`：加载本地 `error.html?code=...`，页面提供“重试”和“用浏览器打开”。
- 主框架 HTTP 429/403：Toast 提示“站点返回 429/403，若长时间无法进入，长按桌面图标选择浏览器”；**不自动重试、不轮换 UA**。
- 主框架 5xx：加载错误页；其他 4xx 与子资源错误不打断页面。
- 错误页本身再次失败时不递归加载错误页。
- 原因：Vercel 人机校验可能自行完成，过早拦截会误伤；429 的可靠出口是系统浏览器，而不是在壳内反复挑战。子资源失败不应毁掉整页。

实现：[onReceivedError](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L521)、[onReceivedHttpError](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L531)、[showError](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L817)、[error.html](../app/src/main/assets/error.html)。

### R9 edge-to-edge 与安全区（P0）

- `WindowCompat.setDecorFitsSystemWindows(false)`；状态栏/导航栏透明。
- 根布局按 `systemBars() | displayCutout()` 的 insets 设置四边 padding；WebView 在安全区内铺满。
- 注入脚本把 `html` 的 `padding-top` 设为 `0`，抵消站点基于 `env(safe-area-inset-top)` 的顶部留白，避免站点自身的顶部偏移与原生 inset **重复计算**，导致 `header.appbar` 悬浮在页面中部。
- 状态栏/导航栏图标明暗由页面背景色决定（见 R17）。
- 原因：Android 15+ 默认 edge-to-edge；若原生加一次 inset、站点再加一次，会出现双倍顶部空白。实测表现为 header 不贴顶。

实现：[onCreate insets](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L392)、[pageFixScript html 归零](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L190)、[themes.xml](../app/src/main/res/values/themes.xml)。

### R10 站点工具条贴顶（P0）

- 注入 `header.appbar { top: 0 !important; }`，并设置 `html { padding-top: 0; scroll-padding-top: 72px; }`。
- 通过 `MutationObserver` 监听 `html` 的 `data-reader-theme`/`class`/`style` 与 `body` 的 `class`/`style`，主题切换后重新应用。
- 原因：站点 header 使用 sticky/fixed，依赖顶部安全区偏移；原生已处理安全区后必须让站点归零，否则 header 下移。`scroll-padding-top:72px` 用于锚点跳转不被固定 header 遮挡。站点是 SPA；重渲染（典型如 React）可能覆盖注入的样式或文本，因此用 `MutationObserver` 复查，而不是只执行一次。

实现：[ensureCss/fixBar](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L94)、[MutationObserver](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L352)。

### R11 Header 不透明（P1）

- 注入 `header.appbar { background: var(--paper) !important; backdrop-filter: none !important; -webkit-backdrop-filter: none !important; }`。
- 除 `<style>` 注入外，再对 `header.appbar` 直接设置内联样式作为 **CSP 兜底**。
- 原因：站点 header 原本半透明并使用 `backdrop-filter`；部分 WebView/GPU 组合下模糊不生效，滚动内容会从 header 透出，影响可读性。直接内联样式用于应对 `style-src` 限制导致 `<style>` 被拦的情况。

实现：[ensureCss](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L94)、[fixBar](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L108)。

### R12 品牌字样隐藏与保留项（P1）

隐藏规则：

1. CSS 隐藏指向 `http://tjc.org`、`https://tjc.org`、任意 `//tjc.org`、非 `bible.tjc.org` 的 `*.tjc.org`、含 `truejesus` 的链接。
2. JS 遍历所有 `a[href]`，解析 hostname 后再次判断并隐藏；相对链接按当前页面解析。
3. JS 遍历正文文本节点，匹配品牌模式：
   - `真耶稣教会国际联合总会（International Assembly of the True Jesus Church）`
   - `（International Assembly of the True Jesus Church）` / `(International Assembly of the True Jesus Church)`
   - `真耶稣教会国际联合总会`
   - `International Assembly of the True Jesus Church`
   - `True Jesus Church`
   - `真耶稣教会`
4. 若节点文本“只有品牌”，隐藏其父元素；否则从文本中删除品牌字样，保留其余内容；删除后父元素为空则隐藏。
5. `MutationObserver` 以 350ms 防抖重跑，覆盖 SPA 动态渲染。

保留项：

- `bible.tjc.org` / `www.bible.tjc.org` 站内链接。
- `mailto:` 联系邮箱、电话等非品牌链接。
- 非品牌正文、经文内容。
- App 内“关于”页的非官方声明与权利人说明。
- 应用名 `eRhema（非官方）` 中的 eRhema 名称。

原因：这是非官方壳，不应在壳内强化与官方机构的关联；但隐藏只改善视觉，不改变商标/版权归属，也不替代授权。保留站内链接和邮箱避免破坏站点可用性与联系渠道。

实现：[brandPatterns/stripBrand/hideBrand](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L118)、[CSS 链接隐藏](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L102)、[品牌观察器](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L357)。

已知限制：只处理 DOM 文本与 `<a href>`；不处理图片/Logo、`<title>`、meta、Shadow DOM、Canvas、伪元素、属性值中的品牌字样。隐藏规则是 best-effort，站点改版可能失效。

### R13 右侧快捷菜单（P1）

- 页面右侧垂直居中放置 22×44dp 把手（三点图标），默认 alpha 0.45，半透明胶囊背景，颜色随页面明暗变化。
- 点击弹出 `PopupMenu`：UA 设置、浏览器、刷新、繁转简、分享、关于。
- 不遮挡正文与站点翻页按钮；仅占页面边缘很窄区域。
- 原因：去掉原生 Toolbar 后需要保留设置入口；底部或顶部按钮会与站点 UI 冲突，右侧边缘把手冲突最小。长按桌面图标是第二入口。

实现：[activity_main.xml](../app/src/main/res/layout/activity_main.xml#L13)、[showQuickMenu](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L841)、[menu_quick.xml](../app/src/main/res/menu/menu_quick.xml)、[styleSideButton](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L735)。

### R14 回到顶部（P2）

- JS 监听捕获阶段 `scroll` 事件，兼容 `window` 滚动与内部滚动容器。
- 滚动超过 400px 显示按钮；显示后低于 280px 才隐藏（滞回，避免抖动）。
- 通过 `ErhemaScroll.setScrollState(Boolean)` 通知原生；原生淡入/淡出按钮。
- 点击调用 `window.__erhemaScrollTop()`：对检测到的滚动容器和 window 做 `scrollTo({top:0,behavior:'smooth'})`；800ms 后若几乎未动，强制置 0。
- 页面开始加载时重置按钮状态。
- 原因：长经文页滚动很深，站点没有全局回顶；WebView 无法可靠从原生控制内部滚动容器，因此把滚动控制放在 JS，原生只负责按钮显示。

实现：[setupScroll](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L195)、[ScrollBridge](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L968)、[showBackToTop](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L747)。

### R15 繁转简（P2）

- 默认开启；开关在快捷菜单，切换后 `reload()` 当前页。
- 字表来自 OpenCC `TSCharacters.txt`（Apache-2.0），只保留 BMP 字符对；`t2s.txt` 两行等长，当前 **8913 对**。
- 转换规则：
  1. 先应用词组特例 `PRE`（如 `坐著→坐着`、`藉基督→借基督`、`瞭解→了解`）。
  2. 再按字表替换 `U+3400–U+9FFF` 范围内的字符。
  3. 最后应用 `POST` 特例（`干坤→乾坤`、`干隆→乾隆`、`干卦→乾卦`）。
- 跳过 `script/style/noscript/textarea/input/select/option/code/pre/kbd/samp`、`contenteditable`、`translate="no"`；不转换 URL（`http(s)`、`mailto:`、`tel:`、`www.`）。
- 用 `TreeWalker` 分批处理（每批 250 节点，`requestIdleCallback`/`setTimeout`），`MutationObserver` 250ms 合并动态内容；`WeakMap` 记录已转换文本，避免重复处理。
- **按实际字符转换，不看页面 `lang`**：即使页面声明 `zh-Hans`/`zhs`，正文仍可能包含繁体字（站点共享内容/版本差异）。字表只替换繁体字符，简体字符保持不变，因此对简体页面是幂等的。
- 原因：早期实现按 `lang`/URL 参数判断，导致“声明简体但正文是繁体”的页面不转换；`a64afee` 移除了该判断。按字符判断更符合实际显示结果。
- 已知限制：词组特例覆盖有限，可能出现“著/着”“乾/干”等上下文误判；专有名词、人名可能被转换。字表只覆盖 BMP，扩展区汉字不处理。

实现：[t2sTableScript](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L76)、[setupConvert](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L245)、[t2s.txt](../app/src/main/assets/t2s.txt)、[onPageFinished 注入](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L506)、[AppPrefs.convertTraditional](../app/src/main/java/io/github/iyaoyaoo/erhema/AppPrefs.kt#L31)。

### R16 User-Agent 设置（P1）

- 模式：`DEFAULT`（系统 WebView 默认）、`DESKTOP`（固定桌面 Chrome UA，当前 `Chrome/131.0.0.0`）、`CUSTOM`。
- 校验：`trim` 后 1–512 字符；只允许可打印 ASCII `0x20–0x7E`（因此禁止 CR/LF/控制字符/非 ASCII）。
- 空自定义值：回退默认并提示；不保存为空自定义。
- 持久化：`SharedPreferences` 文件 `erhema_prefs`，键 `ua_mode`、`ua_custom`。
- 应用：设置 `webView.settings.userAgentString` 后 `loadUrl(currentSiteUrl())`；主 WebView、弹窗 WebView、下载请求都使用当前 UA。
- “恢复默认”：清除 `ua_mode`/`ua_custom`，应用默认 UA 并重载。
- 设置页固定展示免责声明：仅用于桌面版/兼容性，不保证通过 Vercel 校验或 Google 登录。
- 原因：部分用户需要桌面版站点或兼容性排查；但 UA 不是访问控制绕过手段，不能把它宣传为“改 UA 就能过校验/登录”，也不能自动轮换 UA。

实现：[AppPrefs.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/AppPrefs.kt)、[SettingsDialog.kt](../app/src/main/java/io/github/iyaoyaoo/erhema/SettingsDialog.kt)、[dialog_settings.xml](../app/src/main/res/layout/dialog_settings.xml)、[applyUserAgent](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L701)。

### R17 主题与状态栏（P1）

- 页面加载完成后读取 `getComputedStyle(document.body).backgroundColor`，按亮度公式 `0.299R + 0.587G + 0.114B` 判断明暗（阈值 0.5）。
- 通过 `ErhemaTheme.setTheme(dark, hex)` 通知原生；原生设置根布局、DecorView、WebView 背景色，切换状态栏/导航栏图标明暗。
- 读取不到 RGB 时回退 `prefers-color-scheme`；原生在首屏前按系统深色模式给一个兜底背景。
- 监听 `data-reader-theme`/`class`/`style` 变化，站点 Aa 主题切换后同步状态栏。
- 原因：站点主题可独立于系统切换；如果状态栏图标固定白色/黑色，会在某些主题下不可见。WebView 不能直接读状态栏，必须由 JS 上报。

实现：[send/ThemeBridge](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L339)、[applyPageChrome](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L707)、[ThemeBridge](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L954)。

### R18 分享（P2）

- 快捷菜单“分享”发送 `ACTION_SEND` + `text/plain`，内容为当前站点 URL；非 `bible.tjc.org` 页面回退首页 URL。
- 使用系统分享选择器；无可用应用时提示。
- 原因：站点自身分享能力较丰富，但壳层至少应能分享当前阅读链接；不复制站点导出逻辑。

实现：[shareCurrentUrl](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L879)。

### R19 关于页（P1）

- 显示应用名、站点 URL、`versionName (versionCode)`、非官方声明、入口说明。
- 保留“与原作者无隶属关系；站点内容与商标归其权利人所有”。
- 原因：合规标注与版本排障；也是应用内唯一的版本信息入口。

实现：[showAbout](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L891)、[about_message](../app/src/main/res/values-zh-rCN/strings.xml)。

### R20 桌面快捷方式（P2）

- 静态快捷方式 5 个：UA 设置、浏览器、刷新、分享、关于。
- 冷启动时在首页加载后处理快捷方式 Intent；已在前台时 `onNewIntent` 处理。
- 原因：没有原生 Toolbar 时，长按图标是系统级、零占屏的入口；部分桌面可能不展示静态快捷方式，因此右侧把手仍是主入口。

实现：[shortcuts.xml](../app/src/main/res/xml/shortcuts.xml)、[handleShortcutIntent](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L905)、[onNewIntent](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L915)。

### R21 生命周期、Cookie 与音频（P1）

- `onPause`：`webView.onPause()`、`pauseTimers()`、`CookieManager.flush()`。
- `onResume`：`resumeTimers()`、`webView.onResume()`。
- `onDestroy`：关闭弹窗、停止加载、销毁 WebView。
- 配置变化（旋转/分屏/键盘）通过 `configChanges` 避免 Activity 重建与页面重载。
- 音频：允许用户手势触发的前台播放；切后台暂停是可接受行为；**不做**后台播放、前台服务、MediaSession、TTS。
- 原因：站点“聆听”是 HTML5 音频；后台播放会引入通知、权限、电量与商店政策复杂度，不属于最小壳。

实现：[onPause/onResume/onDestroy](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L928)、[AndroidManifest.xml](../app/src/main/AndroidManifest.xml#L17)。

### R22 安全与隐私（P0，非功能）

- `android:usesCleartextTraffic="false"` + `network_security_config` 禁止明文。
- 禁止文件访问：`allowFileAccess=false`、`allowContentAccess=false`、`allowFileAccessFromFileURLs=false`、`allowUniversalAccessFromFileURLs=false`。
- 混合内容 `MIXED_CONTENT_NEVER_ALLOW`。
- 开启 Safe Browsing；release 关闭 WebView 调试，debug 开启。
- 接受第三方 Cookie（站点登录/挑战依赖）；不做证书锁定（站点证书/边缘会变化，锁死会导致不可用）。
- JS 桥仅暴露 `ErhemaTheme`/`ErhemaScroll` 两个对象；原生侧校验当前页面 host 必须是 `bible.tjc.org` 或本地错误页 `appassets.androidplatform.net`。
- `allowBackup=false`；只有 Launcher Activity `exported=true`。
- 不在日志/文档写入 Cookie、Token、密码、keystore 内容。
- 原因：WebView 壳的攻击面主要来自任意页面导航与 JS 桥；限制 host 与文件访问可降低风险。`@JavascriptInterface` 在使用前必须做 origin 校验（当前实现是 host 级校验，见架构文档“已知风险”）。

实现：[AndroidManifest.xml](../app/src/main/AndroidManifest.xml)、[network_security_config.xml](../app/src/main/res/xml/network_security_config.xml)、[setupWebView](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L447)、[ThemeBridge host 校验](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L954)、[ScrollBridge host 校验](../app/src/main/java/io/github/iyaoyaoo/erhema/MainActivity.kt#L968)。

### R23 构建、版本与发布（P0，非功能）

- tag `vX.Y.Z` → `versionName=X.Y.Z`，`versionCode=X*10000+Y*100+Z`；例：`v0.2.3` → `0.2.3` / `203`。
- 非 tag 的 debug 构建使用 `0.0.<run_number>` / `<run_number>`。
- release 必须使用 release keystore 签名；CI 在构建后用 `apksigner verify` 校验。
- 同一 tag 不允许重复发版；Release 附 APK、AAB、SHA256。
- 仓库不得包含 keystore、密码、Token；`.gitignore` 必须覆盖构建产物与本地配置。
- 原因：版本号可比较、签名可升级、发版可复现；tag 不可变避免“同一版本不同内容”。

实现：[app/build.gradle.kts](../app/build.gradle.kts)、[android.yml](../.github/workflows/android.yml)、[.gitignore](../.gitignore)。详见[发版与 CI](./release-ci.md)。

## 4. 明确不做

以下为 v0.2.x 的范围外；以后要做需单独立项评审：

- 不镜像、抓取、批量下载、改写站点内容；不绕过的 Vercel 人机校验；不伪造/轮换 UA 绕过访问控制。
- 不做原生账号体系、OAuth、笔记/书签同步、支付、推送、TTS、后台播放、离线全量圣经。
- 不引入 Capacitor/Cordova/Flutter/React Native/Compose；不引入数据库、网络库、DI 框架、统计 SDK。
- 不上架 Google Play/国内应用商店；不使用官方包名 `org.tjc.erhema`、官方图标/名称对外分发。
- 不做 https 深链/App Links（没有站点 `assetlinks.json` 控制权）；不做自定义 scheme 深链（除内部错误页跳转）。
- 不做打印、PDF 导出、投屏、站点分享导出的原生复刻。
- 不承诺登录一定可用、离线一定可用、站点永久兼容。
- 不修改站点 CSS 字体、不做全局深色反色、不做文本缩放覆盖。

## 5. 验收标准

### 5.1 构建与发布

- [ ] `./gradlew :app:assembleDebug` 成功。
- [ ] 配齐签名环境变量后 `./gradlew :app:assembleRelease` 成功，`apksigner verify` 通过。
- [ ] CI 在 `main` push 构建 debug artifact；tag `v*` 构建签名 release 并创建 Release。
- [ ] Release 包含 APK、AAB、`SHA256SUMS.txt`；APK 可安装，版本号与 tag 一致。
- [ ] 仓库无 keystore、密码、Token；`.gitignore` 生效。

### 5.2 真机功能

至少两台设备/两个 WebView 版本（建议 Android 10+，覆盖 Android 13/14/15）：

- [ ] 冷启动能进入 `/home?lang=zhs`；若遇到 429，能看到提示并用浏览器打开。
- [ ] 阅读、搜索、音频“聆听”可用；切后台再回来页面不崩。
- [ ] 返回键：弹窗 → 历史 → 双击退出符合预期。
- [ ] 外链（tjc.org/Lockman.org 等）在浏览器打开，返回 App 正常。
- [ ] `window.open` 弹窗可打开、可关闭。
- [ ] http/https 下载开始并有通知；blob 下载给出浏览器提示。
- [ ] 文件选择器可打开、可取消。
- [ ] 无网/5xx 显示错误页；“重试”和“用浏览器打开”可用。
- [ ] 状态栏/导航栏图标在浅色/深色页面均可见；安全区无重复留白；header 贴顶。
- [ ] 右侧把手可点，菜单 6 项可用；回顶按钮在长页滚动后出现并能回顶。
- [ ] 繁转简默认开启，输入框/URL 不被转换；切换开关后页面重载并生效。
- [ ] UA 默认/桌面/自定义可切换，重启后保持；空值/非法输入/恢复默认符合预期。
- [ ] 分享、关于、5 个桌面快捷方式可用。
- [ ] 长按桌面图标或右侧把手能进入 UA 设置。

### 5.3 合规与文档

- [ ] 关于页包含非官方声明；README 与文档不出现密钥/密码/Token。
- [ ] 文档与代码一致；不一致项已在[进度文档](./progress.md)标注“待修正”。
- [ ] 新接手人按[交接清单](./handover.md)可在新机器完成构建。

## 6. 需求到实现映射

| 需求 | 主要实现 |
|---|---|
| R1/R2 加载与单 WebView | `MainActivity.onCreate`、`setupWebView` |
| R3 返回 | `handleBack`、`OnBackPressedCallback` |
| R4 外链 | `handleUrl`、`isAuthHost`、`openExternal` |
| R5 弹窗 | `onCreateWindow`、`onCloseWindow` |
| R6 下载 | `setDownloadListener`、`handleDownload` |
| R7 上传 | `onShowFileChooser`、`fileChooserLauncher` |
| R8 错误页 | `onReceivedError`、`onReceivedHttpError`、`showError`、`assets/error.html` |
| R9/R10/R11 页面适配 | `pageFixScript` 的 `ensureCss`/`fixBar`/html 归零 |
| R12 品牌隐藏 | `brandPatterns`、`hideBrand`、`MutationObserver` |
| R13 快捷菜单 | `activity_main.xml`、`menu_quick.xml`、`showQuickMenu` |
| R14 回顶 | `setupScroll`、`ScrollBridge`、`showBackToTop` |
| R15 繁转简 | `t2sTableScript`、`setupConvert`、`t2s.txt`、`AppPrefs.convertTraditional` |
| R16 UA | `AppPrefs`、`SettingsDialog`、`applyUserAgent` |
| R17 主题 | `send`、`ThemeBridge`、`applyPageChrome` |
| R18 分享 | `shareCurrentUrl` |
| R19 关于 | `showAbout`、`strings.xml` |
| R20 快捷方式 | `shortcuts.xml`、`handleShortcutIntent` |
| R21 生命周期 | `onPause`/`onResume`/`onDestroy`/`onSaveInstanceState` |
| R22 安全 | `AndroidManifest.xml`、`network_security_config.xml`、`setupWebView`、桥 host 校验 |
| R23 构建发布 | `app/build.gradle.kts`、`.github/workflows/android.yml` |
