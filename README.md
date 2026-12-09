# eRhema（非官方 Android 封装）

将 <https://bible.tjc.org/> 封装为最小可用的 Android WebView 壳，并由 GitHub Actions 构建、通过 GitHub Releases 发布 APK。

> 本项目是**非官方**封装，与真耶稣教会无隶属关系。站点内容、名称与商标归其权利人所有；请勿将本应用冒充官方应用公开分发或上架应用商店。仓库默认 private，仅用于自用/内部验证。

## 技术范围

- 纯 Kotlin + AndroidX，单 Activity + 单主 WebView
- 不引入 Compose / Capacitor / Cordova / Flutter / React Native
- `minSdk 26`，`compileSdk 36`，`targetSdk 36`
- 包名：`io.github.iyaoyaoo.erhema`
- 主要能力：返回键、外链 Custom Tabs、`window.open` 弹窗、下载、文件选择器、错误页/429 出口、Cookie/生命周期、深色/浅色、safe area、用户可控 User-Agent

## 环境

- JDK 17
- Android SDK Platform 36、Build-Tools 36.0.0
- Gradle Wrapper 固定为 8.11.1，AGP 8.10.1，Kotlin 2.1.21

本机没有 JDK/Android SDK 时，可以直接使用 GitHub Actions 构建；本地只装 JDK 用于生成 keystore 也可以。

## 本地构建

```bash
./gradlew :app:assembleDebug \
  -PversionName="0.1.0" \
  -PversionCode=1
```

Debug APK 输出：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Release 构建与签名

签名材料**不进入仓库**。本地默认路径：

```text
~/.local/share/erhema/keys/erhema-release.keystore
~/.local/share/erhema/keys/keystore-password.txt
```

通过环境变量提供签名信息：

```bash
export ANDROID_KEYSTORE_PATH="$HOME/.local/share/erhema/keys/erhema-release.keystore"
export ANDROID_KEYSTORE_PASSWORD="$(cat "$HOME/.local/share/erhema/keys/keystore-password.txt")"
export ANDROID_KEY_ALIAS="erhema"
export ANDROID_KEY_PASSWORD="$ANDROID_KEYSTORE_PASSWORD"

./gradlew :app:assembleRelease :app:bundleRelease \
  -PversionName="1.0.0" \
  -PversionCode=10000
```

签名缺失时不要用 debug 签名替代 release；CI 会在签名校验步骤失败。

## GitHub Actions

工作流：`.github/workflows/android.yml`

- `push` 到 `main` / `pull_request`：构建 debug APK，上传 artifact
- `push` tag `v*`：构建签名 release APK（并构建 AAB），创建 GitHub Release，附加 APK、AAB、SHA256
- 手动 `workflow_dispatch`：按当前 ref 构建

Release 需要的 Secrets：

| Secret | 说明 |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | keystore 的 Base64（单行） |
| `ANDROID_KEYSTORE_PASSWORD` | keystore 密码 |
| `ANDROID_KEY_ALIAS` | key alias（当前为 `erhema`） |
| `ANDROID_KEY_PASSWORD` | key 密码 |

配置示例（不要打印密码）：

```bash
base64 -i "$HOME/.local/share/erhema/keys/erhema-release.keystore" | tr -d '\n' > /tmp/erhema-keystore.b64
gh secret set ANDROID_KEYSTORE_BASE64 --repo iYaoyaoo/bible_tjc_org < /tmp/erhema-keystore.b64
gh secret set ANDROID_KEYSTORE_PASSWORD --repo iYaoyaoo/bible_tjc_org < "$HOME/.local/share/erhema/keys/keystore-password.txt"
gh secret set ANDROID_KEY_ALIAS --repo iYaoyaoo/bible_tjc_org --body "erhema"
gh secret set ANDROID_KEY_PASSWORD --repo iYaoyaoo/bible_tjc_org < "$HOME/.local/share/erhema/keys/keystore-password.txt"
rm -f /tmp/erhema-keystore.b64
```

发版：

```bash
git tag v1.0.0
git push origin v1.0.0
```

## 界面与入口

- 不显示原生标题栏，WebView 内容直接铺满窗口；状态栏/导航栏使用透明背景并按系统栏 insets 留出安全区。
- 状态栏图标颜色读取页面实际背景色（含站点 Aa 主题切换）自动切换明暗。
- 设置与操作入口：**长按桌面应用图标**的静态快捷方式，或点击页面右侧边缘的小半透明把手（三点图标）展开菜单：UA 设置、浏览器、刷新、分享、关于。把手仅占约 22×44dp，颜色随页面明暗变化，不遮挡正文与翻页按钮。
- 应用名仍为 “eRhema（非官方）”，关于页保留非官方声明，合规标注未移除。
- 站点 header 的半透明背景在 WebView 中可能因 `backdrop-filter` 不生效而透底；壳层仅注入最小样式覆盖（不透明 `var(--paper)`、关闭 `backdrop-filter`），不改站点其它样式。
- 壳层已按系统栏 insets 为 WebView 预留安全区，同时将站点自身的 `env(safe-area-inset-top)` 顶部偏移归零，避免状态栏安全区被重复计算导致 `header.appbar` 悬浮在页面中部。

## User-Agent 设置

长按桌面图标 → “UA 设置”：

- 默认（WebView）
- 桌面版 Chrome（预设）
- 自定义（1–512 字符，可打印 ASCII，禁止 CR/LF/控制字符）
- 空自定义值回退默认；支持“恢复默认”

该开关**仅用于桌面版网站/兼容性**，不是绕过 Vercel 人机校验或 Google 登录限制的手段，也不承诺修改后一定能通过校验或登录。

## 已知限制

- 站点由 Vercel 托管并可能启用人机校验；WebView 是否通过需真机验证，失败时长按桌面图标选择“浏览器”。
- Google 登录在 WebView 中可能返回 `disallowed_useragent`；登录不是 v1 的硬性验收项。
- 站点“离线下载”等能力能否在 WebView 内完成需实测；本应用不承诺全量离线。
- 本项目不发布到 Google Play 或国内应用商店。
