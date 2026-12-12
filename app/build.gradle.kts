import java.io.File

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.assistantkit"
    compileSdk = 35
    buildToolsVersion = "36.0.0"

    // 调试签名：仓库里不提交 keystore。本地没有就用 JDK 自带的 keytool 生成一个，
    // 生成失败则退回 AGP 默认的调试签名，保证任何机器 clone 下来都能直接编译。
    val localDebugKeystore = rootProject.file("debug.keystore")
    val hasDebugKeystore: Boolean = localDebugKeystore.exists() || run {
        runCatching {
            val exe = if (System.getProperty("os.name").lowercase().contains("win")) "keytool.exe" else "keytool"
            val keytool = File(File(System.getProperty("java.home"), "bin"), exe)
            providers.exec {
                commandLine(
                    keytool.absolutePath, "-genkeypair",
                    "-keystore", localDebugKeystore.absolutePath,
                    "-storepass", "android",
                    "-keypass", "android",
                    "-alias", "androiddebugkey",
                    "-keyalg", "RSA",
                    "-keysize", "2048",
                    "-validity", "10000",
                    "-dname", "CN=Android Debug,O=Android,C=US"
                )
            }.result.get()
            localDebugKeystore.exists()
        }.getOrDefault(false)
    }

    signingConfigs {
        getByName("debug") {
            if (hasDebugKeystore) {
                storeFile = localDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    defaultConfig {
        applicationId = "com.example.assistantkit"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
}



