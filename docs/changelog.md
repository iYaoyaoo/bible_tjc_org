# 项目日志与变更记录

> 记录范围：`3daea87`（2026-12-09 初始化）至 `5a02262`（2026-12-11 当前 HEAD）的全部提交、tag、发版与已留存的验证结果。
>
> 数据来源：`git log` / `git tag`、[进度与路线图](./progress.md)、[发版与 CI](./release-ci.md)、本地 `build-output/` 归档。
>
> 维护约定：只记录已经发生的改动；计划、推测和未验证项必须明确标注。后续每次改动的同步方法见第 8 节。
>
> 关联文档：[README](../README.md) · [需求文档](./requirements.md) · [架构与实现](./architecture.md) · [发版与 CI](./release-ci.md) · [进度与路线图](./progress.md) · [交接清单](./handover.md)

## 1. 记录口径

- **提交级**：每条提交记录日期、短 hash、类型、变更内容、影响范围和验证状态。
- **版本级**：每个 tag 记录目标提交、tag 时间、`versionName` / `versionCode`、产物、SHA256 与验证结果。
- **类型前缀**：沿用仓库已有的 Conventional Commits 前缀：`init`、`feat`、`fix`、`refactor`、`docs`。
- **验证状态**：`已验证` 表示仓库内或文档中有可复核的证据；`未单独记录` 表示该提交本身没有留下构建/真机证据；`待补` 表示明确尚未完成。
- **不重复代码细节**：行为说明以代码和[架构与实现](./architecture.md)为准；本文件只回答“什么时候、改了什么、验证到什么程度”。
- **现行文档以仓库事实为准**：发现过时内容就地修正或覆盖，不在末尾追加新旧并存的说法；强制规则见[协作与文档同步规范](../AGENTS.md)。

## 2. 版本总览

| 版本/基线 | tag | 目标提交 | 日期 | versionCode | 说明 |
|---|---|---|---|---|---|
| 初始化 | — | `3daea87` | 2026-12-09 | — | 仓库与 9 行 README 占位 |
| v0.1.0 基线 | 未单独打 tag | `55cf402` | 2026-12-09 | — | 首个最小 WebView 壳与 CI |
| v0.2.1 | `v0.2.1` | `b9e8686` | 2026-12-09 | `201` | appbar 修复的 CSP 内联兜底 |
| v0.2.2 | `v0.2.2` | `8b35aeb` | 2026-12-09 | `202` | 隐藏教会品牌字样 |
| v0.2.3 | `v0.2.3` | `a64afee` | 2026-12-09 | `203` | 繁转简按实际字符转换 |
| v0.2.3 之后 | — | `8bf3f7d`、`5a02262` | 2026-12-11 | 已包含在 v0.2.4 | 文档体系整理、修复脚本外置 |
| v0.2.4 | `v0.2.4` | `8ce9df1` | 2026-12-11 | `204` | 项目日志、文档同步规范、v0.2.3 后的文档/脚本整理 |

版本号映射规则以[发版与 CI 第 2 节](./release-ci.md#2-版本号映射规则)为准：`versionCode = X * 10000 + Y * 100 + Z`。

## 3. 未发布

> 当前无未归档改动。v0.2.4 的发版内容与 CI/Release 验证已归档到第 4.2 节与第 5.4 节。

## 4. 变更索引与时间线

### 4.1 功能/文档变更索引

| 能力或变更 | 首次提交 | 后续修正/补充 |
|---|---|---|
| 最小 WebView 壳、下载/上传/外链/弹窗/错误页、UA 设置、CI 发版 | `55cf402` | `aec4ee0`、`cbb629c`、`b9e8686` |
| 去掉原生 Toolbar、WebView 铺满、insets 安全区、主题桥 | `aec4ee0` | `cbb629c`、`b9e8686` |
| 站点 appbar 贴顶、右侧快捷菜单 | `cbb629c` | `b9e8686`（CSP 兜底） |
| 隐藏教会品牌字样 | `8b35aeb` | — |
| 淡入淡出的回到顶部按钮 | `15591b3` | — |
| 繁转简、字表、开关 | `3fcf050` | `a64afee`（移除 `isHans()` 前置判断） |
| 文档体系（需求/架构/开发/发版/进度/交接/ADR/iOS 规划） | `8bf3f7d` | `5a02262`（一致性修正） |
| 页面修复脚本外置到 `assets/page-fix.js` | `5a02262` | — |

### 4.2 逐提交时间线

#### 2026-12-09

##### `3daea87` · `init: 初始化 bible_tjc_org 项目`

- 时间：2026-12-09 11:48:25 +08:00
- 变更：初始化仓库，新增 9 行 README 占位。
- 影响：仓库根目录。
- 验证：仅初始化，无构建记录。

##### `55cf402` · `feat: add minimal eRhema WebView shell and CI release`

- 时间：2026-12-09 13:14:44 +08:00
- 版本：v0.1.0 基线（未单独打 tag）。
- 变更：
  - 创建 Android 工程：AGP 8.10.1、Kotlin 2.1.21、`compileSdk` / `targetSdk` 36、`minSdk` 26。
  - 单 Activity + 主 WebView；返回键、外链 / Custom Tabs、`window.open` 弹窗、下载、上传、错误页、主题桥、UA 设置。
  - 新增 GitHub Actions `android-ci`，包含 debug 与 tag release 流程。
  - 新增 885 行 `docs/plan.md` 规划稿，更新 README。
- 影响：`app/`、Gradle 配置、`.github/workflows/android.yml`、README、`docs/plan.md`。当时存在 `menu_main.xml`，后在 `aec4ee0` 删除。
- 验证：本提交没有留下独立构建记录；后续版本有本地归档。

##### `aec4ee0` · `fix: remove native toolbar and fix site appbar transparency`

- 时间：2026-12-09 13:43:12 +08:00
- 变更：
  - 去掉原生 Toolbar，WebView 铺满窗口。
  - 状态栏 / 导航栏透明，按系统栏与刘海 insets 留白。
  - 修复站点 appbar 透底问题；加入主题桥。
  - 删除 `menu_main.xml`；新增 `res/xml/shortcuts.xml`；同步 README、字符串和主题资源。
- 影响：`MainActivity.kt`、布局、Manifest、资源。
- 验证：无独立记录；内容进入 `v0.2.1`。

##### `cbb629c` · `fix: pin site appbar to top and add edge quick menu`

- 时间：2026-12-09 14:01:10 +08:00
- 变更：把站点 appbar 固定到顶部；新增右侧边缘快捷菜单（把手 + `menu_quick.xml`）；通过注入 CSS 修复样式。
- 影响：`MainActivity.kt`、`activity_main.xml`、新增 `ic_quick_menu.xml` 与 `menu_quick.xml`、字符串。
- 验证：无独立记录；内容进入 `v0.2.1`。

##### `b9e8686` · `fix: keep appbar fix CSP-safe with inline fallback`

- 时间：2026-12-09 14:06:17 +08:00
- 版本：tag `v0.2.1` 指向本提交，tag 创建于 2026-12-09 14:13:33 +08:00。
- 变更：appbar 修复增加元素内联样式兜底，降低站点 CSP 拦截 `<style>` 的影响。
- 影响：`MainActivity.kt`（+17 / -4）。
- 发版：`v0.2.1`，`versionCode` 201；本地归档 APK 约 571 KB、AAB 约 990 KB。
- 验证：本地归档与 SHA256 已记录（见 5.1）；未留存真机记录。

##### `8b35aeb` · `feat: hide church branding in About and site content`

- 时间：2026-12-09 14:34:59 +08:00
- 版本：tag `v0.2.2` 指向本提交，tag 创建于 2026-12-09 14:35:02 +08:00。
- 变更：
  - 注入脚本隐藏站点与关于页中的教会品牌文本/链接。
  - 保留 `bible.tjc.org` 站内链接、`mailto:` 邮箱和非品牌正文。
  - 更新中英文案字符串。
- 影响：`MainActivity.kt`、`values/strings.xml`、`values-zh-rCN/strings.xml`。
- 决策：[ADR-003](./adr.md#adr-003在壳内隐藏教会品牌字样)。
- 发版：`v0.2.2`，`versionCode` 202；本地归档 APK 约 572 KB、AAB 约 990 KB。
- 验证：本地归档与 SHA256 已记录（见 5.2）；未留存真机记录。

##### `15591b3` · `feat: add fading back-to-top side button`

- 时间：2026-12-09 14:50:57 +08:00
- 变更：
  - 新增右侧“回到顶部”按钮：滚动超过 400 px 淡入、回落到 280 px 以下隐藏。
  - 点击平滑回顶，带 800 ms 兜底逻辑。
  - 新增 `ErhemaScroll` JS 桥、滚动监听、图标与布局；补充 ProGuard keep 规则。
- 影响：`MainActivity.kt`、`activity_main.xml`、`ic_back_to_top.xml`、字符串、`proguard-rules.pro`。
- 验证：无独立记录；内容进入 `v0.2.3`。

##### `3fcf050` · `feat: convert traditional Chinese text to simplified in page`

- 时间：2026-12-09 15:15:46 +08:00
- 变更：
  - 新增 `assets/t2s.txt` OpenCC 繁转简字表。
  - 默认开启繁转简；快捷菜单增加开关；设置持久化。
  - 跳过输入框、代码块、可编辑区域和 URL。
- 影响：`MainActivity.kt`（+146 / -4）、`AppPrefs.kt`、`t2s.txt`、`menu_quick.xml`、字符串。
- 备注：初始实现包含 `isHans()` 简体声明前置判断，`a64afee` 将其移除。
- 验证：无独立记录；内容进入 `v0.2.3`。

##### `a64afee` · `fix: convert traditional text on pages declared simplified`

- 时间：2026-12-09 15:39:19 +08:00
- 版本：tag `v0.2.3` 指向本提交，tag 创建于 2026-12-09 15:45:31 +08:00。
- 变更：移除 `isHans()` 前置判断，只要繁转简开关开启就按实际字符转换；修复“声明简体但正文含繁体”的页面不转换问题。
- 影响：`MainActivity.kt`（+1 / -15）。
- 决策：[ADR-005](./adr.md#adr-005繁转简按实际字符判断不看页面-lang)。
- 发版：`v0.2.3`，`versionCode` 203；本地归档 APK 约 590 KB、AAB 约 1.0 MB。
- 验证：本地归档与 SHA256 已记录（见 5.3）；未留存真机记录。

#### 2026-12-11

##### `8bf3f7d` · `docs: 整理 v0.2.3 交接文档并补充 .gitignore`

- 时间：2026-12-11 15:30:50 +08:00
- 变更：
  - 重写 README 入口页，补充版本、功能、快速开始和文档索引。
  - 新增需求、架构、开发环境、发版 CI、进度路线图、交接清单、ADR、iOS 规划。
  - `plan.md` 增加历史规划与实际实现的差异说明。
  - `.gitignore` 补充 `.kotlin/`、APK/AAB、iOS 签名产物等规则。
- 规模：11 个文件，+3260 / -94。
- 备注：本提交说明中的“8913 对”后被 `5a02262` 更正为“2,971 对（两行各 8,913 字节）”。
- 验证：文档变更，无构建记录。

##### `5a02262` · `refactor: extract page fix script to assets and align docs`

- 时间：2026-12-11 15:48:55 +08:00（当前 HEAD）。
- 变更：
  - 页面修复脚本从 `MainActivity.kt` 外置到 `app/src/main/assets/page-fix.js`（274 行 / 11,387 字节）。
  - 脚本覆盖顶部修复、header 不透明、品牌隐藏、回顶、繁转简、主题上报；运行时与 `assets/t2s.txt` 一起注入。
  - `MainActivity.kt` 减少 276 行、新增 5 行（净减少 271 行）。
  - 同步更新 README、adr、architecture、handover、ios-plan、plan、progress、requirements。
  - 繁转简字表计数统一为 2,971 对（两行各 8,913 字节，文件 17,828 字节）。
- 规模：10 个文件，+377 / -351。
- 验证：重构不改变程序行为；本提交未新增构建/真机记录。2026-12-11 的本地构建记录见第 6 节。

##### `8ce9df1` · `docs: 归档项目日志并固化文档同步规范`

- 时间：2026-12-11 16:40:45 +08:00。
- 版本：tag `v0.2.4` 指向本提交。
- 变更：
  - 新增 `AGENTS.md`，固化“改动即同步文档/日志、过时内容就地修正”的强制规则。
  - 新增 `docs/changelog.md`，回溯全部提交、tag、发版与验证记录。
  - README 增加项目日志入口、协作规范、目录与索引；progress/handover/release-ci/development/requirements 同步更新。
  - 修正进度时间线提交号、`page-fix.js` 行数、交接清单锚点与代码基线。
- 影响：`AGENTS.md`、`README.md`、`docs/`。
- 发版：`v0.2.4`，`versionCode` 204；本地归档 APK 约 590 KB、AAB 约 1.0 MB；APK SHA256 见 5.4。
- 验证：本地 debug 与 signed release 构建通过，`apksigner verify` 通过；CI release 48747056613 与 main debug 48747056984 均通过。
- 提交：`8ce9df1`。

## 5. 发布记录

> Release 位于私有仓库，需要仓库访问权限。以下“本地归档”指 `build-output/release-v*/`；该目录被 `.gitignore` 忽略、不入库。SHA256 是本地归档 APK 的值，用于核对归档完整性，不替代 GitHub Release 资产校验。

### 5.1 v0.2.1

| 项目 | 值 |
|---|---|
| tag | `v0.2.1` |
| tag 时间 | 2026-12-09 14:13:33 +08:00 |
| 目标提交 | `b9e8686` |
| versionName / versionCode | `0.2.1` / `201` |
| 本地产物 | `app-release.apk` 约 571 KB、`app-release.aab` 约 990 KB、`SHA256SUMS.txt` |
| APK SHA256 | `deeccf97a32b694014334aaa0a9b276c0523322362c0a8a763bbf7888a3be38a` |
| Release | <https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.1> |
| 验证 | 本地归档存在；真机记录未留存 |

### 5.2 v0.2.2

| 项目 | 值 |
|---|---|
| tag | `v0.2.2` |
| tag 时间 | 2026-12-09 14:35:02 +08:00 |
| 目标提交 | `8b35aeb` |
| versionName / versionCode | `0.2.2` / `202` |
| 本地产物 | `app-release.apk` 约 572 KB、`app-release.aab` 约 990 KB、`SHA256SUMS.txt` |
| APK SHA256 | `11314c49a28c3f8d328ad030d5116ad793dadc7946901d8a75315eb290e6036b` |
| Release | <https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.2> |
| 验证 | 本地归档存在；真机记录未留存 |

### 5.3 v0.2.3

| 项目 | 值 |
|---|---|
| tag | `v0.2.3` |
| tag 时间 | 2026-12-09 15:45:31 +08:00 |
| 目标提交 | `a64afee` |
| versionName / versionCode | `0.2.3` / `203` |
| 本地产物 | `app-release.apk` 约 590 KB、`app-release.aab` 约 1.0 MB、`SHA256SUMS.txt` |
| APK SHA256 | `e4c0578ec36f4d906ac242cba5be0fd44c711f7aaf7008ea0158aba52c7a550c` |
| Release | <https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.3> |
| 验证 | 本地归档存在；真机记录未留存 |

### 5.4 v0.2.4

| 项目 | 值 |
|---|---|
| tag | `v0.2.4` |
| tag 时间 | 2026-12-11 16:40:58 +08:00 |
| 目标提交 | `8ce9df1` |
| versionName / versionCode | `0.2.4` / `204` |
| 本地产物 | `app-release.apk` 约 590 KB（604,454 字节）、`app-release.aab` 约 1.0 MB（1,034,820 字节）、`SHA256SUMS.txt` |
| 本地 APK SHA256 | `9d7500345e450bda53ee17585c18697a14c059278153bdff28c20703ee03ae72` |
| Release APK SHA256 | `fed205e20f6e2acebaa9953f5f3ddda87726bd08c7671f635cd0ead25e30a9de` |
| Release AAB SHA256 | `a2ba2ca069d5ddf8f35d22457d6fe20ae72a5b332d5a143c8eb1b356c2bedf7c` |
| Release | <https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.4> |
| Release 发布时间 | 2026-12-11 16:42:40 +08:00 |
| 验证 | 本地 debug/release 构建与 `apksigner verify` 通过；Release 资产已下载并核对 SHA256；Release APK versionName `0.2.4` / versionCode `204`，签名证书 SHA-256 `6087c3de...` |

## 6. 验证与证据

| 日期 | 范围 | 结果 | 证据/来源 |
|---|---|---|---|
| 2026-12-09 | `v0.2.1`–`v0.2.3` 产物 | 三版 APK/AAB/SHA256SUMS 均存在于本地归档 | `build-output/release-v0.2.1/` 至 `v0.2.3/` |
| 2026-12-11 | 本地 debug 构建 | 通过，约 33 秒 | [进度与路线图](./progress.md)、[开发环境与构建](./development.md) |
| 2026-12-11 | 本地 signed release 构建 | 通过，约 41 秒；`apksigner verify` 通过 | [进度与路线图](./progress.md)、[开发环境与构建](./development.md) |
| 2026-12-11 | `v0.2.4` 本地 debug 构建 | 通过，约 14 秒 | `./gradlew :app:assembleDebug -PversionName=0.2.4-local -PversionCode=204` |
| 2026-12-11 | `v0.2.4` 本地 signed release 构建 | 通过，约 34 秒；`apksigner verify` 通过；versionName `0.2.4` / versionCode `204` | `assembleRelease`、`bundleRelease`、`apkanalyzer` |
| 2026-12-11 | CI（v0.2.4） | release `48747056613` 与 main debug `48747056984` 均成功 | [run 48747056613](https://github.com/iYaoyaoo/bible_tjc_org/actions/runs/48747056613)、[run 48747056984](https://github.com/iYaoyaoo/bible_tjc_org/actions/runs/48747056984) |
| 2026-12-11 | v0.2.4 Release 资产 | APK/AAB/SHA256 下载成功；APK SHA256 与 `SHA256SUMS.txt` 一致；签名与版本核对通过 | [Release v0.2.4](https://github.com/iYaoyaoo/bible_tjc_org/releases/tag/v0.2.4) |
| 未记录 | 真机核心路径 | 待补：429、Google 登录、音频、下载、弹窗、安全区、主题矩阵 | [进度与路线图 3.3](./progress.md#33-文档与代码不一致处理状态)、[交接清单 1.5](./handover.md#15-装机验证) |

补充说明：

- 项目目前没有单元测试或仪器测试，回归依赖构建加真机手工验收。
- `build-output/` 不入库，新克隆仓库只能通过 GitHub Release 资产核对发布产物；本地 SHA256 仅用于本机归档。
- v0.2.4 的 CI run ID 与 Release 资产 SHA256 已写入 5.4 / 6；v0.2.1–v0.2.3 的 run ID 未持久化，需要时用 `gh run list` 现场复核。

## 7. 文档职责与同步矩阵

| 文档 | 负责记录 | 何时更新 |
|---|---|---|
| [协作与文档同步规范](../AGENTS.md) | 强制规则：改动即同步文档与日志；过时内容就地修正；发版与验证要求 | 新增/调整协作规则时 |
| [README](../README.md) | 项目定位、当前版本、功能概览、文档索引、目录结构 | 版本、功能概览、文档索引变化 |
| [项目日志](./changelog.md) | 全部提交、tag、发版产物、验证证据 | 每次改动、每次发版 |
| [进度与路线图](./progress.md) | 当前状态、已完成、已知问题、待办 | 版本、功能、问题状态变化 |
| [需求文档](./requirements.md) | 目标、功能需求、不做清单、验收标准 | 行为或范围变化 |
| [架构与实现](./architecture.md) | 结构、类职责、注入脚本、JS 桥、持久化 | 实现结构变化 |
| [开发环境与构建](./development.md) | 环境、从零恢复、构建、排障 | 工具链、构建方式变化 |
| [发版与 CI](./release-ci.md) | workflow、签名、tag 发版、回滚 | CI、签名、发版流程变化 |
| [交接清单](./handover.md) | 第一天动作、凭据、自检 | 环境、凭据、交接流程变化 |
| [决策记录](./adr.md) | 关键决策、理由、后果 | 出现需要长期保留的取舍 |
| [Android 规划稿](./plan.md) / [iOS 规划](./ios-plan.md) | 历史规划与移植规划 | 规划变化或发现与实现偏差 |

## 8. 后续每次改动如何同步更新

### 8.1 日常改动

1. 完成代码或文档改动后，在[第 3 节“未发布”](#3-未发布)追加一条记录，模板如下：

```text
### YYYY-MM-DD · <type>: <summary>
- 变更：
- 影响：
- 验证：
- 提交：<hash，发版或补记时填写>
```

2. `type` 使用仓库已有前缀：`init`、`feat`、`fix`、`refactor`、`docs`。
3. 验证一栏必须写实际执行过的命令和结果；没有执行就写“未验证”及原因，不能留空或推测。
4. 按现有提交风格提交：`<type>: <summary>`；代码提交可用英文摘要，文档整理可用中文摘要，但同一提交保持一种语言。
5. 一个提交无法包含自身的 hash。日常提交可以先不写 hash；发版归档时用 `git log` 批量补齐，或在下一次 `docs:` 提交中补记上一提交的 hash。

### 8.2 发版时

1. 运行 `git log <上一 tag>..HEAD --oneline`，确认“未发布”条目与实际提交一致。
2. 把“未发布”条目移入第 5 节对应版本，补齐：
   - tag、目标提交、tag 时间；
   - `versionName` / `versionCode`；
   - APK/AAB 大小与 SHA256；
   - CI run、`apksigner verify`、真机验证结果。
3. 同步更新：
   - [README](../README.md)“当前版本”与 Release 链接；
   - [进度与路线图](./progress.md)当前状态与时间线；
   - [发版与 CI](./release-ci.md)如果流程/Secrets/签名有变化；
   - 行为有变化时更新[需求文档](./requirements.md)与[架构与实现](./architecture.md)。
4. 在 Release notes 中写明主要变更与已知问题；私有 Release 仍需仓库访问权限。

### 8.3 文档改动

- 只改文档时，也要在“未发布”记录，类型用 `docs`。
- 文档改动提交后，把条目从“未发布”移入第 4.2 节并补上 commit hash；如果该文档改动随下一次发版一起交付，也可以在发版时统一归档。
- 新增文档时，同步更新 README 的文档索引和目录结构。
- **就地修正**：README、需求、架构、开发、发版、交接等现行文档发现过时内容时，直接修改或覆盖原段落，不在末尾追加新旧并存的说法。
- changelog 的历史条目如果本身有误，直接修正该条目并注明更正来源；例如 `8bf3f7d` 条目中的“8,913 对”已直接更正为“2,971 对（两行各 8,913 字节）”。
- 强制规则与提交前检查清单见[协作与文档同步规范](../AGENTS.md)。

### 8.4 不应写入日志的内容

- 未发生的计划、猜测的发布日期、未验证的“已通过”。
- 密码、keystore、Token、私人账号、Release 私有链接以外的敏感信息。
- 与仓库现状不符的版本号或产物描述。

## 9. 审计命令与已知缺口

### 9.1 审计命令

```bash
# 按时间正序查看提交
git log --reverse --date=short --pretty=format:'%h|%ad|%s'

# 查看 tag、目标对象与 tag 时间
git tag -l --format='%(refname:short)|%(objectname:short)|%(taggerdate:short)'

# 查看当前 HEAD 与工作区
git log --oneline --decorate -n 20
git status --short
```

核对标准：

- 日志中的每个短 hash 都能在 `git log` 中找到。
- 第 5 节的每个 tag 都能在 `git tag -l` 中找到，且目标提交一致。
- “未发布”条目要么对应工作区改动，要么在发版后移入版本段。

### 9.2 已知缺口

- 无自动化测试；没有单元测试、仪器测试或 `page-fix.js` 的 JS 测试。
- 真机验证记录未入库；429、Google 登录、音频、下载、弹窗、安全区、主题矩阵仍是待补项。
- `build-output/` 被忽略，历史产物的 SHA256 不能从新克隆仓库直接复核。
- v0.2.1–v0.2.3 的 CI run ID 与 Release 资产校验值未持久化到仓库；v0.2.4 已补记。
- `v0.1.0` 只是基线称呼，没有对应 tag 或 Release。
