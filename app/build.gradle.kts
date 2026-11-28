plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.lyrnox.polydrive"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.lyrnox.polydrive"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.5.0"
        // 注意: 密码直接 baked 进 APK（用户明确要求免登录）。
        // APK 和本仓库必须保持私有，不得公开或转发。
        buildConfigField("String", "PD_SERVER", "\"https://polydrive.lyrnox.com\"")
        // 口令不硬编码：构建期从环境变量/BuildConfig 注入（PD_PASSWORD）
        val pdPassword = (System.getenv("PD_PASSWORD")
            ?: project.findProperty("PD_PASSWORD") as String? ?: "")
        buildConfigField("String", "PD_PASSWORD", "\"" + pdPassword + "\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    // 固定 debug 签名：VM 更换会导致默认 ~/.android/debug.keystore 丢失，
    // 曾在 Blog 项目出现签名对不上的事故。本地构建用这把 key，保证后续版本都能直接覆盖安装；
    // CI 上没有这把 key 时回退默认 debug 签名。
    signingConfigs {
        getByName("debug") {
            val ks = file("/home/hatch/workspace/apk-build/lyrnox-debug.keystore")
            if (ks.exists()) {
                storeFile = ks
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform(libs.androidx.compose.bom)
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.core)
    // 注意: compose 1.7+ 的 KMP 产物里 core/extended 图标都在 icons.filled 同一个包下,
    // extended 只是补全 core 没有的图标 (Image/Movie/Folder/GridView 等)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.tooling.preview)
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.security.crypto)

    // HTTP + cookies
    implementation(libs.okhttp)
    // 图片加载
    implementation(libs.coil.compose)
    // 音视频播放
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)
}
