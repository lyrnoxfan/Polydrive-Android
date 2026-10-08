# Polydrive-Android

polydrive 个人网盘的原生 Android 客户端（Kotlin + Jetpack Compose，**无 WebView**）。

服务端：https://github.com/xxxooooxxx/polydrive（Cloudflare Worker）

## 功能（与网站 v5.2 对齐）

- 密码登录（EncryptedSharedPreferences 保存，启动自动登录）
- 文件浏览：文件夹/面包屑/新建/重命名、列表/九宫格切换、6 种排序、单分片图片缩略图
- 文件操作：在线预览（图片/音频/视频，ExoPlayer）、下载（分片拼接存到下载目录）、复制永久直链、重命名、删除
- 备份：单文件备份、备份全部（POST /api/backup，后台 Queue 复制）
- 存储后端管理：查看/添加（Telegram 机器人 / WebDAV）/检查/启用停用/删除
- 上传：SHA-256 流式指纹 → 秒传判定 → 32MB 分片 PUT → complete，带进度和重试

## 构建

```bash
export JAVA_HOME=<jdk17> ANDROID_HOME=<sdk> GRADLE_USER_HOME=$HOME/.gradle
./gradlew assembleDebug
```

debug 包用固定 keystore（`~/workspace/apk-build/lyrnox-debug.keystore`）签名，保证换 VM 后仍可覆盖安装。

包名 `com.lyrnox.polydrive`，minSdk 26。
