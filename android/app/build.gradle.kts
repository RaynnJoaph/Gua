import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun prop(key: String, default: String = ""): String {
    val value = localProps.getProperty(key) ?: System.getenv(key) ?: default
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

val enableAliyunSdk = (localProps.getProperty("GUA_ENABLE_ALIYUN_SDK")
    ?: System.getenv("GUA_ENABLE_ALIYUN_SDK")
    ?: "true").toBoolean()

android {
    namespace = "com.gua.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.gua.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        buildConfigField("String", "GUA_ARTC_APP_ID", "\"${prop("GUA_ARTC_APP_ID")}\"")
        buildConfigField("String", "GUA_ARTC_APP_KEY", "\"${prop("GUA_ARTC_APP_KEY")}\"")
        buildConfigField("String", "GUA_LIVE_PUSH_DOMAIN", "\"${prop("GUA_LIVE_PUSH_DOMAIN")}\"")
        buildConfigField("String", "GUA_LIVE_PLAY_DOMAIN", "\"${prop("GUA_LIVE_PLAY_DOMAIN")}\"")
        buildConfigField("String", "GUA_LIVE_APP_NAME", "\"${prop("GUA_LIVE_APP_NAME", "gua")}\"")
        buildConfigField("String", "GUA_LIVE_AUTH_KEY", "\"${prop("GUA_LIVE_AUTH_KEY")}\"")
        buildConfigField("String", "GUA_OSS_ENDPOINT", "\"${prop("GUA_OSS_ENDPOINT")}\"")
        buildConfigField("String", "GUA_OSS_BUCKET", "\"${prop("GUA_OSS_BUCKET")}\"")
        buildConfigField("String", "GUA_OSS_ACCESS_KEY_ID", "\"${prop("GUA_OSS_ACCESS_KEY_ID")}\"")
        buildConfigField("String", "GUA_OSS_ACCESS_KEY_SECRET", "\"${prop("GUA_OSS_ACCESS_KEY_SECRET")}\"")
        buildConfigField("String", "GUA_OSS_PUBLIC_BASE_URL", "\"${prop("GUA_OSS_PUBLIC_BASE_URL")}\"")
    }

    val keystorePath = prop("GUA_KEYSTORE_PATH")
    val keystorePassword = prop("GUA_KEYSTORE_PASSWORD")
    val keyAliasName = prop("GUA_KEY_ALIAS")
    val keyPasswordValue = prop("GUA_KEY_PASSWORD")
    val hasReleaseSigning = keystorePath.isNotBlank() &&
        keystorePassword.isNotBlank() &&
        keyAliasName.isNotBlank() &&
        keyPasswordValue.isNotBlank() &&
        file(keystorePath).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasName
                keyPassword = keyPasswordValue
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            pickFirsts += listOf("**/libc++_shared.so", "**/libRtsSDK.so")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    implementation("androidx.datastore:datastore-preferences:1.1.1")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    if (enableAliyunSdk) {
        // 阿里云音视频一体化 SDK（含 ARTC 语音 + DataChannel + AliPlayer RTS 播放）
        implementation("com.aliyun.aio:AliVCSDK_InteractiveLive:7.11.0")
    }

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
