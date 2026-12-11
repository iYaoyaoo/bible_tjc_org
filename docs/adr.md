# 决策记录（ADR）

> 简短记录关键决策、理由与后果。状态：Accepted（已采纳）/ Superseded（被取代）。  
> 关联文档：[需求文档](./requirements.md) · [架构与实现](./architecture.md) · [进度与路线图](./progress.md)

## ADR-001：用原生 Kotlin + WebView，不用 TWA/Capacitor/Flutter

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：目标是把远程 PWA <https://bible.tjc.org/> 封装成 Android 应用；站点不受我们控制，不能修改 `assetlinks.json`。
- **决策**：纯 Kotlin + AndroidX，单 Activity + 单主 WebView；不引入 Compose、Capacitor、Cordova、Flutter、React Native。
- **理由**：
  - TWA 的无地址栏体验依赖站点 `/.well-known/assetlinks.json` 声明我们的包名与签名；没有控制权，未验证 TWA 会显示 URL 栏，且依赖系统 Chrome。
  - Capacitor/Cordova 会引入运行时、插件与升级负担，但不解决 WebView 固有问题。
  - Flutter 若只包 WebView 是过度工程；重写 UI 则完全超出“最小壳”范围。
  - 原生壳体积小、启动直接、下载/上传/外链/返回键全部可控。
- **后果**：需要自己维护 WebView 配置与系统集成；没有跨端复用；iOS 需要另写 Swift 壳（见 [ios-plan.md](./ios-plan.md)）。

## ADR-002：GitHub Releases 侧载，不上架应用商店

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：项目是非官方封装；站点有官方 Android 应用（`org.tjc.erhema`）；内容/商标属于第三方。
- **决策**：只通过私有 GitHub Releases 分发 APK，不上架 Google Play/国内商店，不使用官方包名/图标/名称对外分发。
- **理由**：
  - 纯 WebView 壳在商店容易触发“最低功能/垃圾应用”政策。
  - 使用第三方名称/内容有知识产权与混淆风险；没有书面授权。
  - 项目定位是自用/内部验证，Release 足够。
- **后果**：用户需手动下载/安装/更新；没有商店的签名托管与崩溃统计；keystore 必须自行长期保管。

## ADR-003：在壳内隐藏教会品牌字样

- **日期**：2026-12-09（`8b35aeb`）
- **状态**：Accepted
- **背景**：非官方壳不应强化与官方机构的关联；站点页面和关于页会出现品牌名称/链接。
- **决策**：注入脚本隐藏 `tjc.org`/`truejesus` 链接与“真耶稣教会”等品牌文本；保留 `bible.tjc.org` 站内链接、`mailto:` 邮箱、非品牌正文和关于页非官方声明。
- **理由**：降低壳内视觉混淆；保留站内导航与联系渠道，避免破坏可用性。
- **后果**：
  - 规则依赖 DOM 文本与链接，站点改版会失效；不处理图片/Logo/Shadow DOM/`<title>`。
  - 隐藏只是视觉处理，**不改变商标/版权归属，也不替代授权**。
  - 可能误隐藏用户需要的 `tjc.org` 外链；这是有意的取舍。

## ADR-004：UA 只做用户可控的兼容性开关

- **日期**：2026-12-09（规划 v0.2）
- **状态**：Accepted
- **背景**：部分页面可能需要桌面版 UA；站点有 Vercel 人机校验与 Google 登录限制。
- **决策**：提供默认（WebView）/桌面 Chrome 预设/自定义三种模式；默认不伪装；只有用户主动切换才改变；不自动轮换；不承诺通过校验或登录。
- **理由**：
  - UA 修改可能影响 Vercel 挑战、Google 登录、布局、音频、下载，结果不确定。
  - 把它宣传为“绕过手段”既不可靠也不合规。
  - 用户需要桌面版/兼容性排查时应有可控入口，并能一键恢复默认。
- **后果**：设置页必须展示免责声明；切换后重载当前页；可能出现登录态变化/布局异常；排障时需记录 UA 但不记录个人信息。

## ADR-005：繁转简按实际字符判断，不看页面 `lang`

- **日期**：2026-12-09（`a64afee`）
- **状态**：Accepted（取代 `3fcf050` 的 `isHans()` 判断）
- **背景**：站点可能声明 `lang=zhs`/`zh-Hans`，但正文仍包含繁体字（共享内容、版本差异、混合排版）。早期实现看到“简体声明”就跳过转换，导致这些页面不转换。
- **决策**：移除 `isHans()` 前置判断；只要开关开启，就对页面文本执行字表转换。字表只把繁体字符映射为简体，简体字符不变，因此对简体页面是幂等的。
- **理由**：以实际显示字符为准，比依赖 `lang`/URL 参数更可靠；不需要为站点语言声明做特殊分支。
- **后果**：
  - 需要处理词组歧义（`著/着`、`乾/干`、`藉/借` 等），当前用 `PRE`/`POST` 特例，覆盖有限。
  - 专有名词/人名可能被误转；扩展区汉字不处理。
  - 转换是 DOM 文本级，不改变站点数据/搜索索引。

## ADR-006：单 Activity + 单主 WebView

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：壳只需要一个主页面；弹窗是少数场景。
- **决策**：一个 `MainActivity`、一个主 `WebView`；弹窗时临时创建第二个 WebView 放在 Dialog。
- **理由**：状态、生命周期、返回键、主题同步都围绕一个主 WebView 最简单；避免多 Activity 任务栈和 WebView 状态同步。
- **后果**：
  - 弹窗 WebView 需要单独配置，当前未注入 `pageFixScript`，繁转简/品牌/主题/回顶在弹窗页不生效。
  - Activity 重建用 `configChanges` 规避；进程死亡只恢复 URL/历史，不恢复 JS 状态。

## ADR-007：用注入脚本修复站点 UI（偏离“最小壳”）

- **日期**：2026-12-09（`aec4ee0` 起，后续多次扩展）
- **状态**：Accepted，**Superseded 历史规划中的“不注入 JS/CSS”**
- **背景**：站点 header 在 WebView 中透底/悬浮；安全区重复计算；需要品牌隐藏、回顶、繁转简、主题上报。这些都必须访问页面 DOM/CSS。
- **决策**：在 `onPageFinished` 注入 `pageFixScript`；用 `<style>` + 元素内联样式做顶部/header 修复；用 `MutationObserver` 处理 SPA 动态内容。
- **理由**：
  - 原生层无法直接改站点 CSS，也无法可靠控制内部滚动容器。
  - 只做少量、可解释的修复，不硬编码业务 DOM、不镜像内容。
- **后果**：
  - 与 `docs/plan.md` 的“不注入大段 JS”冲突；以代码为准，plan 标记为历史。
  - 站点改版/CSP 可能让脚本失效；需要保持脚本小而可诊断。
  - 注入脚本增加维护面，必须做真机回归。

## ADR-008：版本号由 tag 映射，tag 不可变

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：需要可比较的升级、可复现的发版、避免同一版本不同内容。
- **决策**：`vX.Y.Z` → `versionName=X.Y.Z`，`versionCode=X*10000+Y*100+Z`；`minor/patch <= 99`；同一 tag 不允许重复 Release；不发预发布后缀（会与稳定版 versionCode 冲突）。
- **理由**：规则简单、可人工校验；versionCode 单调递增；tag 作为唯一版本源，仓库不需要版本文件。
- **后果**：minor/patch 有 99 上限；回滚必须发新 patch，不能改小 versionCode；tag 一旦推送不移动。

## ADR-009：release 签名放 CI Secrets，keystore 不进仓库

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：仓库私有但可能被多人访问；签名材料泄露会导致冒充发版。
- **决策**：keystore 只存本地 `~/.local/share/erhema/keys/` 与 CI Secrets；`.gitignore` 覆盖 `*.keystore`/`*.jks`/`*.b64`；CI 从 Base64 解码到 `$RUNNER_TEMP`；构建后 `apksigner verify`。
- **理由**：仓库零密钥；CI 可复现签名；本地保留离线备份。
- **后果**：
  - keystore 丢失 = 无法覆盖升级；必须有多份离线备份。
  - 本地环境变量缺失时 `assembleRelease` 会产出 unsigned APK（不是 fail-fast）；发版前必须人工校验。
  - Secrets 无法读回，只能由有权限的账号重设。

## ADR-010：不做 https 深链/App Links

- **日期**：2026-12-09
- **状态**：Accepted
- **背景**：没有站点 `assetlinks.json` 控制权；官方 App 已存在。
- **决策**：不注册 https 深链，不做 `autoVerify=true`；仅保留内部 `erhema://open-browser` 用于错误页跳浏览器。
- **理由**：未验证的 https 深链会弹应用选择器，体验差且可能与官方 App 冲突；自定义 scheme 已够内部使用。
- **后果**：用户从外部点开 `bible.tjc.org` 链接不会进入本 App；需要手动打开应用。

## ADR-011：状态栏明暗由页面背景色驱动

- **日期**：2026-12-09（`aec4ee0`）
- **状态**：Accepted
- **背景**：站点有独立于系统的 Aa 主题；状态栏图标颜色固定会导致某些主题下不可见。
- **决策**：JS 读取 `body` 计算背景色与亮度，通过 `ErhemaTheme.setTheme(dark, hex)` 上报；原生切换状态栏/导航栏图标明暗与宿主背景。
- **理由**：WebView 无法直接获知页面背景；桥是最小可行方案。
- **后果**：桥需要 host 校验；页面背景透明/图片背景时依赖 fallback；JS 被禁用或脚本失效时状态栏可能不同步。
