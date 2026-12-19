# 江夏校园通（Jiangxia Hub）

> 面向福建江夏学院学生的个人校园效率工具 · **Android（Kotlin + Jetpack Compose）+ iOS（SwiftUI）**

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?logo=android&logoColor=white)](#)
[![iOS](https://img.shields.io/badge/iOS-14%2B-black?logo=apple&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)](#)
[![Swift](https://img.shields.io/badge/Swift-SwiftUI-F05138?logo=swift&logoColor=white)](#)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue)](#)
[![Release](https://img.shields.io/github/v/release/25lwww/jiangxia-hub?label=Latest%20Release)](https://github.com/25lwww/jiangxia-hub/releases/latest)

**⬇️ [前往 Releases 下载最新版本](https://github.com/25lwww/jiangxia-hub/releases/latest)**

- Android：下载 `JiangxiaHub-<版本>.apk` 直接安装（Android 8.0 及以上）
- iOS：下载 `JiangxiaHub-<版本>.ipa`，需自签安装，步骤见 [iOS 安装与使用教程](docs/ios-install.md)

## 项目简介

**江夏校园通** 是一款完全本地运行、无自建后端的校园工具客户端，把课表、教务导入、校园生活入口和宿舍热水集成在一个 App 里，Android 与 iOS 双端功能对齐、共用同一版本号。

- 课表数据、设置、备份全部保存在本机，不上传服务器；
- 教务登录通过内置 WebView 直连学校统一身份认证，账密仅保存在本机 Keychain/Keystore；
- 更新检查走 GitHub Releases（Android 取 apk，iOS 取 ipa）；
- 应用永久开源免费（Apache-2.0）。


## 预览图

<p>
  <img src="docs/1.jpg" width="19%" />
  <img src="docs/2.jpg" width="19%" />
  <img src="docs/3.jpg" width="19%" />
  <img src="docs/4.jpg" width="19%" />
  <img src="docs/5.jpg" width="19%" />
</p>

## 核心功能

### 📅 首页与课表
- **今日课程**：按「节次 / 起止时间」+「课程名 / 教室」展示当天全部课程；
- **常用服务 & 必备指南**：可勾选、拖动排序，首页按保存顺序展示全部已选服务（不再限制数量）；
- **课表管理**：手动增删改课程、学期管理（新建 / 切换 / 删除）、开学日期日历（自绘，周一起始）；
- **课表展示**：七列 × 13 节网格、十一组柔和课程配色、单双周 / 周次区间、单次课程、跳课（长按停课，带撤销提示）、重叠课程聚合与角标；
- **点击课程**：单节直接进入编辑；重叠课程弹出列表可分别编辑；
- **完整信息 / 非本周课程**：可在偏好设置中开关。

### 🎓 教务
- 内置 WebView 登录学校统一身份认证（`authserver.fjjxu.edu.cn`）；
- 快速填充账密（右下角钥匙按钮，长按编辑；凭据使用系统安全存储加密）；
- **识别导课**：自动解析个人课表页，支持「清空并导入 / 覆盖 / 合并」与开学日期设置，导入前确认；
- 教务系统、网上办事大厅、学校官网内置浏览器。

### 🏫 校园生活
- 生活页两列卡片：趣智校园、乐校通、快递取件、宿舍购电、教务系统、网上办事大厅、第二课堂、必备指南、故障报修、学生缴费、学校官网；
- **乐校通**：单击按设置渠道（微信小程序 / 支付宝小程序）直达，长按修改设置；
- **快递取件**：菜鸟 / 淘宝 / 拼多多 / 抖音 / 京东 的身份码与待取快递快捷跳转（由深链逐级回退到 App / 网页）；
- **必备指南**：校历、校园生活（快递站点、校园 WiFi 账密）、校园地图，支持双指缩放 1x–5x 与双击缩放。

### 🚿 趣智校园（宿舍热水）
- 手机号短信验证码登录；
- 余额、历史账单、常用设备收藏；
- **附近设备**：扫描后自动识别并显示设备名；点击就地展开收藏 / 切换通道 / 开始用水；
- **蓝牙水控**：开阀前自动补结算设备遗留记录、关阀后采集结算并写回、断线重连复核；
- **超时关水**：1 / 2 / 5 / 8 / 10 分钟档位（默认 5 分钟），后台监控自动关阀；
- 结算金额延迟时自动登记待对账，稍后自动核对并提示实际扣费；
- 手机号脱敏、用户名空值显示「江夏学子」。

### 🔔 提醒
- **课前提醒**：可设置提前 5 / 10 / 15 / 30 / 60 分钟；
- **前晚汇总**：可开关、可设置时间（默认 21:00），提示明天有几门课及第一节等课程；
- **下课提醒**可选；
- Android 通过 AlarmManager 滚动排程（21 天窗口，每天 4:05 自动重排）；iOS 通过本地通知滚动排程（64 条上限，回前台补齐）。

### 💾 备份与恢复
- 我的页独立「备份与恢复」板块：
  - **导出**：勾选课表与学期 / 设置与首页 / 趣智校园常用设备 → 输入密码加密 → 系统文件管理器保存为 `jiangxia-hub-backup-<日期>.json`；
  - **导入**：选择备份文件 → 输入密码解密 → 预览本地与备份数据量 → 选择**覆盖**/**合并**；
- 加密格式：`jxhub-backup` JSON 信封（PBKDF2-HMAC-SHA256 240000 轮 + AES-256-GCM），双端互通；同时兼容旧版 JXH1 二进制备份与明文 JSON。

### 🔄 更新检查
- 双端读取 GitHub 仓库 [Latest Release](https://github.com/25lwww/jiangxia-hub/releases/latest)；
- Android 取 `.apk` 资产，支持浏览器打开 / 应用内下载安装；
- iOS 取 `.ipa` 资产，用 Safari 打开下载后重新签名安装。

### 🎨 外观与其它
- 主题：跟随系统 / 深色 / 浅色；
- 我的页「课表概况」：当前学期与周数，右侧「赞助」入口（国内用户可扫码赞助）；
- 关于与开源致谢、声明与隐私边界；
- Android 桌面小组件「当天课程表」4×2，可在「我的 → 偏好设置 → 添加桌面小组件」一键唤起系统添加界面。

## 最近更新

### v0.5.8
- iOS 修复备份勾选「账号与登录信息」导出必闪退的问题（WKWebView Cookie 改为主线程异步收集，去掉后台线程与信号量阻塞）。
- 备份加密 JSON 直接无感保存到「文件」App → 我的 iPhone → 江夏校园通，不再弹系统文件选择器/共享面板；导入仍使用系统文件管理器。
- iOS 备份导出闪退系列修复：移除 SwiftUI `fileExporter`，改为写入 Documents 并开启文件共享（`UIFileSharingEnabled` / `LSSupportsOpeningDocumentsInPlace`）。

### v0.5.6～v0.5.2
- iOS 趣智校园蓝牙水控修复：`discoverCharacteristics` 缺失导致“此设备不包含水控蓝牙服务”；`clData` 解密补上 AES-ECB 选项（此前误走 CBC 导致写回数据为空）；补结算/关水清理支持写回后重连复查；开阀后无订单号时用蓝牙会话判定“用水中”，计时正常走动。
- 双端课程提醒改造：「上课提前提醒」「下课提醒」可选 关闭 / 立即 / 5 / 10 / 15 / 20 / 30 分，按提前分钟数准点触发并显示对应内容文案。
- 双端备份新增「账号与登录信息」敏感分区（默认不勾选，带风险提示），包含趣智校园登录会话与教务/统一身份认证等 WebView Cookie。

### v0.5.0～v0.4.6
- Android 后台常驻改为 GKD 风格 `specialUse` 前台服务 + 低优先级常驻通知，默认并在最近任务隐藏卡片；常驻通知按今天剩余课程动态显示「还剩 N 节课 / 课都上完了，好好休息一下吧 / 今天没有课，时间由你把握」，在下课时间点由服务内 Handler 定时刷新。
- 双端课表从其他页面切回时自动回到本周、今天；iOS 教务 WebView 支持 `window.open` / `target=_blank`（修复“个人课表查询”点击无反应）。
- iOS 趣智校园登录字段兼容 JSON 数字（`str()`），修复登录成功却不跳转；附近设备核验支持广播数据/状态帧 MAC 候选并并发查询，新增信号强弱提示与最强设备推荐。

### v0.3.4
- 双端新增「赞助」入口弹窗（微信 / 支付宝收款码，点击图片周边空白可关闭）；
- 双端「检查更新」改为 GitHub Latest Release（Android 取 apk，iOS 取 ipa），Android 启动时自动检查；
- Android 关于页 GitHub 仓库链接启用。

### v0.3.3
- 课表长按停课加入提示与撤销（双端）；Android 偏好设置 / iOS 课表单点直接编辑；
- Android 加入「前晚汇总」开关与汇总时间设置；
- iOS 修复必备指南仅校历有图的问题。

### v0.3.2
- 首页常用服务不再限制 6 个；补齐生活区 11 项可选；修正主题标签顺序；
- 趣智校园附近设备自动识别名称并原地展开操作、手机号脱敏、清空按钮、超时关水档位；
- 蓝牙水控流程对齐 LinYu（补结算、phoneSystem=ios / version=6.5.34 兼容、后台线程、266 处理、待对账）；
- 双端「备份与恢复」改为勾选内容 + 密码加密 JSON + 覆盖/合并预览。

### v0.3.1
- Android 统一签名（`keystore/jiangxia-hub.jks`），构建产物稳定覆盖升级；
- 双端课表卡片去掉了节次小字；Android 增加晚间课程汇总提醒。

### v0.3.0
- 首次加入 iOS 版（SwiftUI，最低 iOS 14），Android 与 iOS 同步版本号；
- 单仓库包含 `android/` 与 `ios/` 两端源码，GitHub Actions 自动构建。

## 下载与安装

前往 [Releases 页面](https://github.com/25lwww/jiangxia-hub/releases/latest)，按平台下载：

| 平台 | 文件 | 说明 |
|---|---|---|
| Android | `JiangxiaHub-<版本>.apk` | 直接安装；若从很旧的版本升级，请先卸载再装（签名已统一） |
| iOS | `JiangxiaHub-<版本>.ipa` | 未签名，需要用 Sideloadly / AltStore 以 Apple ID 自签，免费证书 7 天有效 |

- iOS 安装步骤、注意事项与常见问题：[docs/ios-install.md](docs/ios-install.md)
- 旧版本打开 App 后在「关于」里点「检查更新」会从 GitHub Releases 读取最新版本提示升级。

## 本地编译

### Android

- 环境要求：JDK 17、Android SDK 35（compileSdk 35，minSdk 26）
- 编译与单元测试：

```bash
cd android
./gradlew testDebugUnitTest assembleDebug
```

- 输出 APK：`android/app/build/outputs/apk/debug/app-debug.apk`
- 签名使用仓库内 `android/keystore/jiangxia-hub.jks`（别名 `jiangxia`，storePass / keyPass 均为 `jiangxiahub`），debug 与 release 共用。

### iOS

- 环境要求：macOS + Xcode（Xcode 16 / macOS 15 runner 已验证），[XcodeGen](https://github.com/yonaskolb/XcodeGen)；
- 本地有 Mac 时：

```bash
cd ios
xcodegen generate
open JiangxiaHub.xcodeproj
```

- 命令行构建未签名 ipa：

```bash
cd ios
xcodegen generate
xcodebuild test -project JiangxiaHub.xcodeproj -scheme JiangxiaHub \
  -destination 'platform=iOS Simulator,name=iPhone 16'
xcodebuild archive -project JiangxiaHub.xcodeproj -scheme JiangxiaHub \
  -configuration Release -destination 'generic/platform=iOS' \
  -archivePath build/JiangxiaHub.xcarchive \
  CODE_SIGNING_ALLOWED=NO CODE_SIGNING_REQUIRED=NO CODE_SIGN_IDENTITY=""
# 把 .xcarchive 里的 JiangxiaHub.app 放进 Payload/ 压缩成 .ipa 即可
```

- 没有 Mac？仓库已配置 GitHub Actions（`.github/workflows/ios.yml`，`macos-15` runner），push 到 `main` 后自动跑单元测试、归档并上传未签名 ipa 产物（名为 `JiangxiaHub-<版本>.ipa`）。

### CI 与产物命名

- `.github/workflows/android.yml`：`ubuntu-latest`，跑 `testDebugUnitTest` 与 `assembleDebug`，产物改名 `JiangxiaHub-<版本>.apk`；
- `.github/workflows/ios.yml`：`macos-15`，跑模拟器单元测试 + 无签名归档，产物 `JiangxiaHub-<版本>.ipa`；
- 发布时把这两个文件上传到 GitHub Release 即可被客户端「检查更新」读取。

## 项目结构

```
jiangxia-hub/
├─ android/                     # Android 工程（Kotlin + Jetpack Compose）
│  ├─ app/src/main/java/edu/fjjxu/hub/
│  │  ├─ MainActivity.kt        # 页面、首页、课表、我的、底部导航
│  │  ├─ Plan.kt / PlanStore.kt # 学期、课程、设置模型与本地存储
│  │  ├─ Alerts.kt              # 课表提醒与晚间汇总（AlarmManager）
│  │  ├─ Jwxt*.kt               # 教务登录、识别导课、快速填充
│  │  ├─ Qizhi*.kt / qizhi/ / ble/  # 趣智校园 API、BLE 协议（LinYu）
│  │  ├─ Widgets.kt             # 桌面小组件「当天课程表」
│  │  ├─ Backup.kt              # 备份与恢复（加密 JSON）
│  │  └─ GitHubUpdate.kt        # GitHub Release 更新检查
│  └─ app/src/test/             # JUnit 单元测试
├─ ios/                         # iOS 工程（SwiftUI，XcodeGen 配置）
│  ├─ project.yml               # 工程定义（最低 iOS 14）
│  ├─ JiangxiaHub/              # 源码（Home/Schedule/Life/Jwxt/Qizhi/Backup …）
│  │  └─ Qizhi/                 # 趣智校园（CoreBluetooth 水控）
│  └─ JiangxiaHubTests/         # XCTest 单元测试
├─ docs/ios-install.md          # iOS 安装与使用教程
├─ .github/workflows/           # Android / iOS 云端构建
└─ README.md
```

## 测试

- Android：`cd android && ./gradlew testDebugUnitTest`（课表周次 / 单双周 / 重叠 / 教务解析 / 蓝牙帧 / 微信版本判断等）
- iOS：在 Xcode 或 `xcodebuild test` 跑 `JiangxiaHubTests`（学期周次、课程匹配、配色哈希、导入导出、提醒排程等 11 项）

## 常见问题

**Q：Android 装不上（签名冲突）？**
A：0.3.1 起统一签名；更早版本是旧的调试签名，需要先卸载旧版再安装（课表可先用「备份与恢复 → 导出」保存再导入）。

**Q：iOS 安装后打不开 / 7 天后闪退？**
A：免费 Apple ID 签名的证书 7 天到期，用 Sideloadly 重新签名安装即可；详见 [iOS 教程](docs/ios-install.md)。

**Q：收不到课程提醒？**
A：确认系统通知权限已授予；Android 上还需在系统设置里允许「江夏校园通」通知，并在设置中给电池优化设为「不限制」；「课程提醒」「前晚汇总」开关都要打开。

**Q：趣智校园蓝牙开阀提示「上笔账单已结清，请重新点一次」？**
A：设备里留有上一笔未结算记录，已自动结算并清理，再点一次「开始用水」即可。

**Q：备份文件能双端互换吗？**
A：可以。新版导出的 `jxhub-backup` 加密 JSON 在 Android / iOS 均可导入；也兼容旧版 JXH1 与明文 JSON。

## 声明与隐私边界

- **非官方作品**：本软件非福建江夏学院官方作品，仅由个人开发与维护，与学校官方及校内任何机构不存在隶属、合作、授权或赞助关系。
- **本地化**：课表导入通过应用内置网页直接访问学校教务系统，不在第三方服务器中继或保存账号密码；课表、提醒、偏好及备份数据均保存在手机本地，不上传云端。
- **凭据**：教务 / 趣智账密分别使用 Android Keystore / iOS Keychain 加密保存，不写入日志。
- **第三方服务**：趣智校园、快递、缴费、教务等第三方功能仅在你主动点击后与对应服务通信；学校相关系统的 IP 归其权利人所有。
- **使用提示**：学校教务、缴费、水控等第三方系统可能调整接口或规则，相关功能以实际可用为准；因使用第三方服务产生的账号、费用及数据风险由用户自行承担。

## 开源致谢

- [CampusHub-User](https://github.com/qianyumeng0228/CampusHub-User)（相关功能参考）
- [WUTer-pocket](https://github.com/adrian147258/WUTer-pocket)（相关功能参考）
- [LinYu](https://github.com/yehu-imei/linyu)（蓝牙水控协议、签名与流程的逆向成果）
- [QuickJump](https://github.com/chuhe0719/QuickJump)（快递快捷跳转入口）
- [GKD](https://github.com/gkd-kit/gkd)（后台常驻保活思路参考）
- [FolkPatch](https://github.com/LyraVoid/FolkPatch)、[Android Design System Skills](https://github.com/Yang-Ya-Chao/android-design-system-skills)（UI设计参考）

## 许可

[Apache-2.0](LICENSE) · 第三方许可与归属见 [NOTICE](NOTICE) 与 `android/third_party/`
