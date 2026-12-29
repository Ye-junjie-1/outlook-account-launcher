# Outlook 管家 · Outlook Account Launcher

> 把几十个 Outlook 邮箱收进一个简洁的**纵向列表**：打开应用 → 看到所有账号 → 点任意一行 → 进入它自己的 Outlook 网页邮箱。  
> 每个账号拥有**独立的 WebView Profile 会话空间**（Cookie / 本地存储 / 缓存彼此隔离并持久化），账号之间互不串号。
>
> **v1.1.0（2026-12-29）**：修复真机反馈的“登录验证码通过后回跳到 `outlook.live.com/owa/0/?wa=wsignin1.0` 报 `net::ERR_HTTP_RESPONSE_CODE_FAILURE`”问题——捕获主框架 HTTP 错误，自动绕开旧版 OWA 握手、改走 `/mail/0/` 等官方备用入口，并在错误页显示真实 HTTP 状态码。详见 [`docs/05-真机登录回跳失败修复说明.md`](docs/05-真机登录回跳失败修复说明.md)。

<p>
  <img src="docs/screenshots/01-首页-48账号列表.png" width="30%" alt="首页：48 个账号的纵向列表" />
  <img src="docs/screenshots/03-账号独立登录页.png" width="30%" alt="账号独立登录页：微软官方登录页" />
  <img src="docs/screenshots/04-环境与诊断.png" width="30%" alt="环境与诊断" />
</p>

## 它解决什么问题

需要轮流登录、管理几十个 Outlook 邮箱时，普通浏览器只有一个 Cookie 罐：登了 B 就把 A 顶掉，或者点开 A 却看到 B 的收件箱。  
Outlook 管家是一个**多账号启动器**（不是邮件客户端）：

- 一次性录入 / 批量展示所有 Outlook 账号，按名称、分组、登录状态查找；
- 每个账号绑定一个独立的浏览器 Profile —— 登录 A 不会让 B 继承状态，登录 B 也不会覆盖 A；
- 退出应用、重启手机后账号列表、登录状态与各账号的会话都还在（除非微软要求重新验证）；
- 登录全程在**微软官方页面**内完成：应用不保存密码、不读取密码输入、不绕过 MFA / 人机验证。

## 功能特性

- **首页（严格纵向列表，无网格 / 无卡片）**：标题「Outlook 管家」→ 账号总数「共 N 个账号」→ 搜索框 → 蓝色「添加账号」按钮 → 分组筛选条 → 账号列表。
- **每个账号一行**：Outlook 图标 · 自定义名称 · 登录状态标签 · 完整邮箱地址 · 右侧进入箭头 · ⋮ 更多菜单。
- **账号管理**：添加、删除、编辑名称 / 分组、查看并复制邮箱地址、搜索（名称或邮箱片段）、分组筛选、6 种排序（自定义 / 最新添加 / 名称 / 邮箱 / 已登录优先 / 最近进入）以及自定义顺序下的上移 / 下移。
- **登录状态机**：`未登录` / `已登录` / `需重新验证` / `账号不一致`；只有真实页面观察结果才会改变状态，并持久化在 Room 数据库里。
- **独立会话**：基于 `androidx.webkit` 多 Profile（`ProfileStore` + `WebViewCompat.setProfile`）。不支持 `MULTI_PROFILE` 的旧系统 WebView 会被直接阻断并提示更新，**绝不静默降级**到共享 Cookie。
- **查找与诊断**：右上角「环境与诊断」显示 Android 版本、系统 WebView 版本、多 Profile 是否可用、已创建账号 Profile 数量、待补删 Profile 数量。
- **安全**：邮箱地址使用 Android Keystore AES-256-GCM 加密后落库；`allowBackup=false`；仅 https；SSL 错误不忽略；非 http(s) 协议拦截；Release 包关闭 WebView 调试、不包含测试 Activity。
- **界面**：简体中文，Material 3 + Jetpack Compose，单手持握的紧凑行高。

## 技术栈

Kotlin 2.0.21 · Jetpack Compose（BOM 2024.10.01，Material 3）· Room 2.6.1（KSP）· Android Keystore（AES-256-GCM）· androidx.webkit 1.12.0（WebView 多 Profile）· minSdk 26 / targetSdk 35

## 立即安装

1. 下载 [`release/OutlookManager-v1.1.0.apk`](release/OutlookManager-v1.1.0.apk)（约 6.44 MB，release 签名，versionCode 2 / versionName 1.1.0）。
2. 校验（可选）：SHA-256 `98FFE17DC7794BD7BE1C6680E8A89582241CDE3B2396EEB8D23A37F676E9253E`，见 [`release/SHA256.txt`](release/SHA256.txt)。与 v1.0.0 同签名，可直接覆盖安装。
3. 手机要求：Android 8.0 及以上；系统 WebView 支持 `MULTI_PROFILE`（实测 WebView 124 可用，旧版会提示更新）。
4. 首次打开先看右上角 **⋮ → 环境与诊断**，确认「多 Profile 隔离：支持（MULTI_PROFILE 可用）」。

### 使用三步

1. **添加账号**：填名称、Outlook 邮箱、分组（可选）→ 保存并登录。
2. **登录**：在打开的微软 Sign in 页面输入该账号邮箱与密码，按微软提示完成验证码 / 验证（由你本人完成）。
3. **往回切**：左上角返回账号列表；点另一个账号进入它自己的独立会话空间；状态标签自动更新为「已登录」或「需重新验证」。

更细的说明、状态含义、故障排查见 [`docs/04-真机验收与使用指南.md`](docs/04-真机验收与使用指南.md)。

## 独立登录方案（为什么不是简单多开 WebView）

| 结论 | 说明 |
| --- | --- |
| 多个 WebView 默认**不隔离** | 同一进程内所有 WebView 共用默认 `CookieManager`，登 B 会覆盖 A。 |
| 采用方案 | 每个账号一个命名 **WebView Profile**（`ProfileStore.getOrCreateProfile` → `WebViewCompat.setProfile(webView, name)` 作为 WebView 的首个调用）。Cookie、localStorage / IndexedDB、HTTP 缓存、Service Worker 均由 Chromium 按 Profile 隔离存储。 |
| 实测证据 | Android 15 模拟器 / WebView 124 上，两个账号打开后生成 `app_webview/Profile 1` 与 `Profile 2`，各自 8 条 Cookie、`uaid` 不同，`pref_store` 各自映射；跨进程重启 Cookie 仍在。 |
| 登录入口 | 未登录直接访问 `outlook.live.com/mail/0/` 会被带到微软宣传页；改用 `login.live.com/login.srf?...wreply=outlook.live.com/mail/0/&id=292841` 直连登录入口，实测出现微软 Sign in 页。真机实测：登录（含邮箱验证码）完成后微软实际回跳到旧版 OWA 握手地址 `outlook.live.com/owa/0/?wa=wsignin1.0`，该地址可能返回空响应体 4xx/5xx（WebView 显示 `net::ERR_HTTP_RESPONSE_CODE_FAILURE`）。v1.1.0 起：捕获主框架 HTTP 错误并自动改走 `outlook.live.com/mail/0/` → `/mail/` → `outlook.cloud.microsoft/mail/` → 重试 `/mail/0/`（最多 4 次、不重复失败地址）；已持有认证 Cookie 的账号直接打开 `/mail/0/`；未登录误入微软宣传页会自动退回登录入口。 |
| 状态判定 | 三重条件：邮箱域 URL + 页面无登录表单 + 该 Profile 持有认证类 Cookie（`MSPAuth`、`RPSSecAuth`、`MSPProf` 等）；并用页面标题里的邮箱核对账号身份。 |
| 评估但未采用 | MSAL + Microsoft Graph（只能取得 Graph 令牌，不能替代 Outlook 网页版登录会话；要做只能另做原生收件箱客户端）；独立进程 + `setDataDirectorySuffix`；Cookie 快照迁移；系统浏览器。 |

完整研究、踩坑与修正见 [`docs/01-独立登录方案研究与验证报告.md`](docs/01-独立登录方案研究与验证报告.md)。

## 目录结构

```
outlook-account-launcher/
├── README.md
├── settings.gradle.kts / build.gradle.kts / gradle.properties / gradlew(.bat)
├── app/
│   ├── build.gradle.kts / proguard-rules.pro
│   └── src/
│       ├── main/java/com/outlookmanager/app/
│       │   ├── data/        # Room 实体/DAO/数据库/仓库/设置
│       │   ├── domain/      # 校验、搜索/分组/排序、UA 规范化
│       │   ├── security/    # Android Keystore AES-256-GCM
│       │   ├── web/         # ProfileManager/WebViewSetup/LoginDetector/ProfileCleanup
│       │   └── ui/          # HomeScreen / MailboxScreen / ViewModel / 弹窗 / 主题
│       ├── debug/           # 仅 Debug 变体的 E2E 测试宿主 Activity
│       ├── test/            # 26 个 JVM 单元测试
│       └── androidTest/     # 8 个仪器化测试（隔离 / 持久化 / 加密 / UI）
├── docs/                    # 研究报告、测试报告、限制说明、真机验收指南、截图、证据
└── release/                 # 签名 APK 与 SHA-256
```

核心实现位置：`web/ProfileManager.kt`（能力检查、Profile 生命周期、认证 Cookie 判定）、`web/WebViewSetup.kt`（绑定 Profile、UA、链接/SSL/多窗口/渲染崩溃处理）、`ui/MailboxViewModel.kt`（状态机）、`security/VaultCrypto.kt`（字段加密）。

## 构建

需要 JDK 17+（用 JDK 21 验证）与 Android SDK（platform 35、build-tools 35.0.0）。

```bash
# Debug 包（无需签名配置）
./gradlew assembleDebug

# Release 包：需自备 keystore.properties（仓库不包含签名密钥）
./gradlew assembleRelease
```

`keystore.properties` 格式：

```properties
storeFile=keystore/your-release.jks
storePassword=******
keyAlias=your-alias
keyPassword=******
```

> 说明：发布用的 release 签名密钥属于私密文件，**没有提交到本仓库**；直接用仓库源码构建 Debug 包不受影响。

## 测试

- **JVM 单元测试 33 个**：校验规则、搜索/分组/6 种排序、登录域/标题身份解析、UA 规范化、邮箱入口自动恢复（`MailboxRecoveryTest` 7 个，v1.1.0 新增）—— 全部通过。
- **仪器化测试 8 个**（Android 15 模拟器 / WebView 124.0.6367.219，`androidx.test.runner.AndroidJUnitRunner`）：
  - `WebViewProfileE2ETest`：真实 WebView 加载微软登录页；两个 Profile 的 Cookie 互不可见；默认 Profile 看不到；
  - `ProfileIsolationTest`：3 个命名 Profile 隔离、A→B→A 不串号、清除/删除单账号不影响其他；
  - `T1PersistenceWriteTest` → `T2PersistenceReadTest`：跨进程重启 Cookie 持久化；
  - `SecurityAtRestTest`：邮箱密文落库，DB 原始字节无明文，Keystore 别名存在；
  - `AccountUiTest`：添加/编辑/搜索/分组/排序/上下移/删除/重复拦截 + 48 账号滚动 + 状态显示。
- 全部输出与逐项对照见 [`docs/02-测试报告.md`](docs/02-测试报告.md) 及 `docs/evidence/`。

## 已知限制（请先读）

- **真实 Outlook 账号的“登录成功之后”链路：已遇到真机问题，v1.1.0 已修，但仍待实体手机复测**：
  - 2026-12-29 实体手机（账号 `muse1` / `benjamin.11111@outlook.com`）实测：Outlook 邮箱、微软登录、邮箱验证码均通过，但微软把 WebView 回跳到旧版 OWA 握手地址 `https://outlook.live.com/owa/0/?wa=wsignin1.0` 后，WebView 报 `net::ERR_HTTP_RESPONSE_CODE_FAILURE`（切换 2 次 VPN 节点无效）。
  - 该问题说明 v1.0.0 中“登录后会回到 `outlook.live.com/mail/0/`”的假设不成立；v1.1.0 已加入旧版 OWA 回跳失败的自动恢复（改走 `/mail/0/` 等入口）与 HTTP 状态码诊断，详见 [`docs/05-真机登录回跳失败修复说明.md`](docs/05-真机登录回跳失败修复说明.md)。
  - **修复后是否真能在实体手机上进入收件箱，尚未复测**；状态切换、切换 20 次、重启后会话保持等仍需账号所有者按 [`docs/04-真机验收与使用指南.md`](docs/04-真机验收与使用指南.md) 在实体手机上补完。
- 需要系统 WebView 支持 `MULTI_PROFILE`（旧版会被阻断并提示更新系统 WebView）。
- 仅在 Android 15 模拟器（WebView 124）实测，未在实体手机 / 各厂商 ROM 上测试。
- 不是邮件客户端：不提供附件上传/下载、通知、离线阅读、写邮件等原生能力。
- 页面标题不含邮箱时，无法通过标题识别“登成了别的账号”；此时只能依据“邮箱域 + 无登录表单 + 认证 Cookie”判断，发现登错请用「清除此账号登录状态」重登。
- 完整限制清单见 [`docs/03-未完成功能与技术限制.md`](docs/03-未完成功能与技术限制.md)。

## 隐私与安全

- 不保存密码 / 验证码，不读取登录页输入框内容；登录只在微软官方页面内完成。
- 邮箱地址经 Android Keystore 加密后存 Room；WebView 的 Cookie 库由 Chromium 保存在应用私有目录（依赖 Android 应用沙盒）。
- 卸载应用或清除应用数据会清空全部账号与会话。
- 本项目为个人项目，与 Microsoft 无关联；Outlook、Microsoft 是 Microsoft Corporation 的商标。

## 文档索引

| 文档 | 内容 |
| --- | --- |
| [`docs/01-独立登录方案研究与验证报告.md`](docs/01-独立登录方案研究与验证报告.md) | 第一阶段：技术路线对比、实测结果、踩坑与修正、安全设计、证据索引 |
| [`docs/02-测试报告.md`](docs/02-测试报告.md) | 测试环境、结果总览、任务书 8 项逐项对照（通过/部分/未测试）、修复记录、复现命令 |
| [`docs/03-未完成功能与技术限制.md`](docs/03-未完成功能与技术限制.md) | 未完成验证项、平台/微软/功能/安全边界 |
| [`docs/04-真机验收与使用指南.md`](docs/04-真机验收与使用指南.md) | 安装使用说明、真实三账号验收清单、常见问题排查 |
| [`docs/05-真机登录回跳失败修复说明.md`](docs/05-真机登录回跳失败修复说明.md) | v1.1.0：真机“登录后回跳到旧版 OWA 握手地址 `owa/0/?wa=wsignin1.0` 报 `ERR_HTTP_RESPONSE_CODE_FAILURE`”的排查证据、修复内容与复测步骤 |
