# 江夏校园通（Jiangxia Hub）

> 面向福建江夏学院学生的个人校园效率工具 · **Android（Kotlin + Jetpack Compose）+ iOS（SwiftUI）**

[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?logo=android&logoColor=white)](#)
[![iOS](https://img.shields.io/badge/iOS-14%2B-black?logo=apple&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)](#)
[![Swift](https://img.shields.io/badge/Swift-SwiftUI-F05138?logo=swift&logoColor=white)](#)
[![License](https://img.shields.io/badge/License-Apache--2.0-blue)](#)
[![Release](https://img.shields.io/github/v/release/25lwww/jiangxia-hub?label=Latest%20Release)](https://github.com/25lwww/jiangxia-hub/releases/latest)

**⬇️ [前往 Releases 下载最新版本](https://github.com/25lwww/jiangxia-hub/releases/latest)**

- Android：下载 `JiangxiaHub.apk` 直接安装（Android 8.0 及以上）
- iOS：下载 `JiangxiaHub.ipa`，需自签安装，步骤见 [iOS 安装与使用教程](docs/ios-install.md)
- 测试设备：一加Ace6（Android 17/ColorOS 17）/ iPhone 13 mini（iOS17.0.3）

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
  <img src="docs/6.jpg" width="19%" />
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
- **快递取件**：顶部菜鸟/淘宝/拼多多/抖音快捷入口；移植 PalmZZU 适配器支持淘宝·菜鸟 / 拼多多 / 顺丰短信登录同步取件码、单号物流查询、平台安全验证、菜鸟身份码弹窗、短信取件码识别；数据全部本地 AES-GCM 加密、无后端上传；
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
- **上课提醒 / 课前提醒**：上课时间到点弹上课提醒；课前提醒可选 5 / 10 / 15 / 20 / 25 / 30 / 40 / 50 / 60 / 90 / 120 分钟；
- **前晚汇总**：可开关、可设置时间（默认 21:00），提示明天有几门课及第一节等课程；
- **下课提醒**可选；
- Android 通过 AlarmManager 滚动排程（21 天窗口，每天 4:05 自动重排）；iOS 通过本地通知滚动排程（64 条上限，回前台补齐）。

### 💾 备份与恢复
- 我的页独立「备份与恢复」板块：
  - **导出**：勾选课表与学期 / 设置与首页 / 趣智校园常用设备 → 输入密码加密 → 系统文件管理器保存为 `jiangxia-hub-backup-<日期>.json`；
  - **导入**：选择备份文件 → 输入密码解密 → 预览本地与备份数据量 → 选择**覆盖**/**合并**；
- 加密格式：`jxhub-backup` JSON 信封（PBKDF2-HMAC-SHA256 240000 轮 + AES-256-GCM），双端互通；同时兼容旧版 JXH1 二进制备份与明文 JSON。

### 🎓 学习通知
- 首页「学习通知」：标题右侧管理/登录；登录学习通后展示「作业」「收件箱」两行横向卡片，点击软件内弹窗看详情不跳转；已完成/已读归档并支持撤销；管理弹窗可查看归档与退出账号清空敏感信息。

### 🔄 更新检查
- 双端读取 GitHub 仓库 [Latest Release](https://github.com/25lwww/jiangxia-hub/releases/latest)；
- Android 取 `.apk` 资产，支持浏览器打开 / 应用内下载安装；
- iOS 取 `.ipa` 资产，用 Safari 打开下载后重新签名安装。

### 🎨 外观与其它
- 主题：跟随系统 / 深色 / 浅色；
- 我的页「课表概况」：当前学期与周数，右侧「赞助」入口（国内用户可扫码赞助）；
- 关于与开源致谢、反馈与建议、声明与隐私边界；
- Android 桌面小组件「当天课程表」4×2，可在「我的 → 偏好设置 → 添加桌面小组件」一键唤起系统添加界面。

## 最近更新

### v0.8.7
- Android 仅保留 `armeabi-v7a` / `arm64-v8a`，移除 x86/x86_64 原生库。
- Android 发布构建保持 Release + R8 代码压缩 + 资源压缩，并启用 R8 full mode；APK 约 6.6 MB。
- 双端生活页入口改为柔和 tone 色卡片（不同功能不同浅色底与同色图标），统一圆角、间距与信息层级；Android/iOS 视觉同步。
- iOS 修复浅色模式下导航栏/底部标签栏偶发变深、标题文字发白、底部标签栏黑边以及主题切换后顶部栏不即时刷新：统一使用主题色不透明导航栏与标签栏外观，并直接刷新当前已创建的导航/标签栏控制器。
- 双端版本 0.8.7，后续构建默认使用 Release 产物。

## 最近更新

### v0.8.6
- 生活页重构：新增「志愿汇」（活动/签到/工时）、「查看学分」、「宿舍电量查询」、「智子校园」，调整「教务系统」为选课/查询/教评入口、「网上办事大厅」为图书检索/校园卡；移除宿舍购电、第二课堂、故障报修卡片；小字说明文字超长时自动缩小字号。
- 教务查询：
  - 修复登录失效时接口直接返回 HTTP 901、无法触发后台自动登录的问题；
  - CAS 自动登录失败时增加正方 v9 直连登录兜底；
  - 成绩查询改为全部学期，按提交时间降序，显示提交时间、提交人；
  - 新增 GPA、百分制 GPA；非数字等级成绩同时显示百分制分数；
  - 新增「未公布成绩」课程列表。
- 新增「查看学分」：按 2024/2025/2026 级和理工/人文社科/艺术类设置，统计自然科学、社会科学、美育教育、安全健康教育及总学分进度；课程归属与学分查询自正方选课名单接口。
- 新增「宿舍电量查询」：通过完美校园云缴费接口按 主校区→楼栋→单元/楼层→房间 精确查询剩余电量（度），显示电价 0.533 元/度、预计用完时间、当前可用时长；支持自定义 1–24 小时定期查询与低电通知，按撑到次日 08:00 并预留 20% 余量判断，兼顾每日 00:00–00:30 结算时段。
- 必备指南新增「选课」分类与「选课教程」长图（已替换为最新长图）；网上办事大厅改为系统浏览器打开。
- Android 发布构建改用 Release + R8 代码压缩与资源压缩，APK 由约 16 MB 降至约 7 MB；移除重复依赖声明。
- Android 流体云提醒不再依赖后台常驻：未开启常驻时，由精确闹钟在课前窗口每分钟直接发布/刷新流体云，课程开始后自动收起；常驻开启时仍由前台服务刷新。
- Android 流体云实时活动：课前提醒接入 Android 16 Live Updates；胶囊右侧仅显示「x分钟后」，左侧大图标显示「准备上课」；展开卡片显示完整上课时间（第一节开始到最后一节结束），地点与课程名称同一行同字号，x分钟后上课字号加大；常驻通知剩余课程改为「x门课」；增加独立的流体云权限设置卡片。
- 开源致谢补充志愿汇、完美校园云缴费/电量查询及 ColorOS 流体云参考项目，软件内与 README 同步。
- 版本号 Android 0.8.6（102）/ iOS 0.8.6（71）。

### v0.7.8
- 教务会话持久化：双端保存统一认证/正方 Cookie，重新打开自动恢复并探活；失效时自动回到统一认证并尝试账密自动登录，需验证码时提示手动完成。
- 新增正方 v9 原生课表 / 成绩 / 考试接口：生活页移除「教务系统」入口，新增「成绩查询」「考试安排」原生列表页，适配深色模式。
- 课表页「导课」图标改为弹窗：支持定期更新当前课表（1-30 天）、手动导课、静默更新当前课表；更新覆盖以前识别的课程并保留手动添加课程，`【调】` 前缀不再造成重复。
- 手动导课检测到学期不一致时自动创建/切换到对应学期；课表底部显示上次更新时间与结果。
- 学期管理：课程不为 0 时先「清空」，课程为 0 后才能「删除」；清空提供撤销；当前使用中的学期禁止删除。
- 「交互震感反馈」全局生效：底部导航、按钮、开关、勾选、弹窗均支持轻震（iOS 窗口级 Touch 识别；Android 窗口级 + 弹窗级检测），滚动/拖动不触发。
- 必备指南适配深色模式，生活页「必备指南」与「第二课堂」交换位置。
- Android 常驻通知栏课前倒计时：开启后台常驻和课前提醒后，常驻通知在课前窗口显示「距离某课上课还有 X 分钟，上课地点在…」，按分钟刷新，上课后恢复剩余课程数。
- 版本号 Android 0.7.8（100）/ iOS 0.7.8（70）。

## 国内下载加速

- 稳定直链（每个 Release 都会同时上传同名文件，永远指向最新版）：
  - Android：`https://github.com/25lwww/jiangxia-hub/releases/latest/download/JiangxiaHub.apk`
  - iOS：`https://github.com/25lwww/jiangxia-hub/releases/latest/download/JiangxiaHub.ipa`
- 国内加速直链（App 内检测到更新后也会自动使用这一形式，按版本号拼出）：
  - Android：`https://v6.gh-proxy.org/https://github.com/25lwww/jiangxia-hub/releases/download/v<版本>/JiangxiaHub.apk`
  - iOS：`https://v6.gh-proxy.org/https://github.com/25lwww/jiangxia-hub/releases/download/v<版本>/JiangxiaHub.ipa`
  - 更新检查接口：`https://gh-proxy.com/https://api.github.com/repos/25lwww/jiangxia-hub/releases/latest`（失败回退官方 API）
  - Release 页面：`https://gh-proxy.com/#https://github.com/25lwww/jiangxia-hub/releases/latest`
- 公共加速节点可能变动或限速，如果 `gh-proxy.com` 不可用，可换用 `https://ghfast.top/`、`https://ghproxy.net/` 等前缀（用法相同）；也可以把仓库导入到 Gitee/GitCode 等国内代码托管平台（手动上传 Release 附件或镜像仓库）。
- 源码 ZIP 加速：`https://gh-proxy.com/https://github.com/25lwww/jiangxia-hub/archive/refs/heads/main.zip`

## 下载与安装

前往 [Releases 页面](https://github.com/25lwww/jiangxia-hub/releases/latest)，按平台下载：

| 平台 | 文件 | 说明 |
|---|---|---|
| Android | `JiangxiaHub.apk` | 直接安装；若从很旧的版本升级，请先卸载再装（签名已统一） |
| iOS | `JiangxiaHub.ipa` | 未签名，需要用 Sideloadly / AltStore 以 Apple ID 自签，免费证书 7 天有效 |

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
- [ZZUPocket](https://github.com/3beuml/ZZUPocket)、[PalmZZU](https://github.com/Hutong1337/PalmZZU)（学习通通知/签到、快递取件适配器参考）
- [Schedule](https://gitcode.com/2401_87059416/Schedule)、[shangkeschedule](https://github.com/qiqqqqq517/shangkeschedule)、[轻屿课表](https://github.com/Mutx163/mikcb)（课程提醒与保活实现参考）
- [FolkPatch](https://github.com/LyraVoid/FolkPatch)、[Android Design System Skills](https://github.com/Yang-Ya-Chao/android-design-system-skills)（UI设计参考）
- [HBPU-Hub](https://github.com/25lwww/HBPU-Hub)（志愿汇功能与实现参考）
- [perfect-campus_electricity-alert](https://github.com/zuwei522/perfect-campus_electricity-alert)、[wanmeixiaoyuandianfei](https://github.com/peterli222/wanmeixiaoyuandianfei)、[campus-electricity-monitor](https://github.com/jialiangh/campus-electricity-monitor)、[wanxiao-electric-apis](https://github.com/Jursin/wanxiao-electric-apis)、[WMXY](https://github.com/Mokusei-Hana/WMXY)、[campus-power-monitor](https://github.com/devfishzen/campus-power-monitor)、[astrbot_plugin_wanmei_dorm_power](https://github.com/cyqmq/astrbot_plugin_wanmei_dorm_power)（完美校园电量查询、云缴费接口与房间结构参考）
- [sleepy](https://github.com/lingion/sleepy)、[torn-pda](https://github.com/Manuito83/torn-pda)、[DSHA](https://github.com/DSH-APP/DSHA)（ColorOS 流体云/Android 16 Live Updates 行为与样式参考）

## 许可

[Apache-2.0](LICENSE) · 第三方许可与归属见 [NOTICE](NOTICE) 与 `android/third_party/`
