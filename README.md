# 江夏校园通

福建江夏学院校园工具（Android + iOS）。应用标识：`edu.fjjxu.hub`，Apache-2.0。

```
android/   Android 版（Kotlin + Jetpack Compose，最低 API 26）
ios/       iOS 版（SwiftUI，最低 iOS 14）
.github/   云端构建：Android 产 apk，iOS 产未签名 ipa
```

## 版本

Android 与 iOS 共用同一版本号（下一版 `0.3.0`）。

## 构建

### iOS（云端，无需 Mac）
`ios/project.yml` 由 XcodeGen 生成 Xcode 工程，`.github/workflows/ios.yml` 在 `macos-14` 上跑单元测试并归档未签名 ipa，产物上传为 `ios-unsigned-ipa`。
产物用 Sideloadly / AltStore 以 Apple ID 签名后安装（免费证书 7 天有效）。

本地有 Mac 时：

```sh
cd ios
xcodegen generate
open JiangxiaHub.xcodeproj
```

### Android

```sh
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Android 签名统一使用仓库内 `android/keystore/jiangxia-hub.jks`（别名 `jiangxia`，库/密钥口令 `jiangxiahub`），debug 与 release 共用，保证各次构建签名一致；首次换用该签名时需先卸载旧版。

微验公告与更新的密钥放在 `android/local.properties`（不随仓库提交）。

## iOS 说明

- 最低 iOS 14；无桌面小组件，改用本地通知（课前提醒 + 前晚汇总）。
- 无内建公告与更新检查；版本见 GitHub Releases。
- 支持课表/设置 JSON 导出与导入（`JXH1` 加密备份格式与 Android 互通）。
