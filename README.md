<div align="center">

# Polydrive-Android

**polydrive 个人网盘的原生 Android 客户端 · Kotlin + Jetpack Compose，全程无 WebView**

![Kotlin](https://img.shields.io/badge/Kotlin-2.4.10-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202025.01-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![Version](https://img.shields.io/badge/%E7%89%88%E6%9C%AC-1.5.0-blue)
![No WebView](https://img.shields.io/badge/WebView-0-success)

</div>

## 简介

Polydrive-Android 是 polydrive 个人网盘的官方原生 Android 客户端，使用 Kotlin 与 Jetpack Compose 完全原生实现，不依赖 WebView。它面向日常的文件浏览、上传下载、在线预览与多后端备份场景，直接对接基于 Cloudflare Worker 的 polydrive 服务端 API。客户端以单 Activity + Compose 组织界面，采用 MVVM 结构，力求轻量、流畅、可覆盖安装。

## ✨ 功能特性

- **文件浏览**：文件夹进入与面包屑导航、新建文件夹、文件夹重命名；列表 / 九宫格视图切换；6 种排序（时间、名称、大小，各支持升降序）；单分片图片缩略图。
- **文件操作**：在线预览图片、音频、视频（基于 Media3 ExoPlayer）；分片下载并拼接保存到系统下载目录；多选批量下载；复制永久签名直链；重命名与删除（各存储后端上的分片一并清理）。
- **上传**：SHA-256 流式指纹计算 → 秒传去重判定 → 分片 PUT 上传 → complete 收尾，带实时进度与失败重试。
- **备份**：单文件备份与「备份全部」；备份任务列表展示状态与详情，支持取消任务、清空已完成（与服务端 v5.x 的备份队列对齐）。
- **存储后端管理**：查看、添加（Telegram 机器人 / WebDAV）、健康检查、启用 / 停用、删除，并支持优先级配置。
- **登录与会话**：密码登录换取会话，CookieJar 在内存中维护会话态；由构建注入的服务端地址与凭据实现启动自动登录，401 时回到可重试的错误页。

## 🧱 技术栈与架构

- **语言 / UI**：Kotlin、Jetpack Compose（Material 3）、Navigation 由 Compose 状态驱动。
- **网络**：OkHttp 4（HTTP 客户端 + 内存 CookieJar 维护会话），Kotlin Coroutines 处理异步。
- **图片 / 媒体**：Coil 加载图片与缩略图；AndroidX Media3（ExoPlayer）负责音视频播放。
- **安全存储**：AndroidX Security Crypto（EncryptedSharedPreferences）。
- **分层**：单 `MainActivity` 入口；`data` 层封装 API 与数据模型，`ui` 层由 ViewModel + Compose 页面组成，`util` 提供格式化与哈希工具。

## 🚀 快速开始

### 环境要求

- JDK 17
- Android SDK（`compileSdk = 36`，`minSdk = 26`）

### 本地构建

```bash
export JAVA_HOME=<path-to-jdk17>
export ANDROID_HOME=<path-to-android-sdk>
export GRADLE_USER_HOME=$HOME/.gradle

./gradlew assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。

> 服务端地址与访问凭据通过 `buildConfig` 在构建时注入，未提交到公开配置中；如需对接自建服务端，请在本地按需配置。
> debug 包使用固定 keystore 签名（缺失时回退默认 debug 签名），便于不同环境间覆盖安装；CI 上无该 key 时使用默认签名。

### 持续集成

`.github/workflows/android.yml` 在推送到 `main` 或手动触发时，用 JDK 17 构建 debug APK 并上传为构建产物 `polydrive-debug-apk`。

## 📂 目录结构

```text
Polydrive-Android/
├── app/
│   ├── build.gradle.kts              # 应用模块与构建配置
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/lyrnox/polydrive/
│       │   ├── MainActivity.kt       # 入口：自动登录与页面导航
│       │   ├── data/                 # Api.kt / Models.kt：网络与数据模型
│       │   ├── ui/                   # Compose 页面与 ViewModel
│       │   └── util/                 # 格式化、哈希等工具
│       └── res/                      # 图标等资源
├── gradle/libs.versions.toml         # 依赖版本集中管理
├── build.gradle.kts / settings.gradle.kts
└── .github/workflows/android.yml     # CI：构建 debug APK
```

## 📄 许可与致谢

- 本仓库为私有项目，未附带开源许可证文件，版权归作者所有。
- 服务端为基于 Cloudflare Worker 的 polydrive（服务端仓库：<https://github.com/xxxooooxxx/polydrive>）。
- 感谢 Jetpack Compose、OkHttp、Coil、Media3 等优秀开源项目。

## 构建

登录口令不再硬编码在仓库中。构建时通过环境变量 `PD_PASSWORD`（或 Gradle 属性 `-PPD_PASSWORD=`）注入，经 `BuildConfig.PD_PASSWORD` 读取：

```bash
PD_PASSWORD=你的口令 ./gradlew assembleRelease
```
