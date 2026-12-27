import com.android.build.api.variant.impl.VariantOutputImpl

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.leslie.zcodemobile"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.leslie.zcodemobile"
        minSdk = 26
        targetSdk = 34
        versionCode = 3
        versionName = "1.0.2"
    }

    signingConfigs {
        // 签名密钥随仓库公开(见 README「签名说明」):
        // 本应用为 WebView 壳、无任何敏感数据,公开密钥换取人人可复现构建与跨版本平滑升级
        create("release") {
            storeFile = file("release.keystore")
            storePassword = "zcodemobile"
            keyAlias = "zcodemobile"
            keyPassword = "zcodemobile"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures {
        // 检查更新/关于 需要 BuildConfig.VERSION_NAME
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// 发布产物文件名:ZCodeMobile-v<版本号>.apk(替代 Gradle 默认的 app-release.apk)
androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.outputs.forEach { output ->
            (output as VariantOutputImpl).outputFileName.set(
                "ZCodeMobile-v${output.versionName.get()}.apk"
            )
        }
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
    // URL 里含连接密钥,用加密存储
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // 扫码(不依赖 Google Play 服务)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
}
