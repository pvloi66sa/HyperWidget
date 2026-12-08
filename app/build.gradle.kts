plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Khóa ký cố định lấy từ GitHub Secrets (xem README). Cùng một khóa thì bản mới cài đè được
// lên bản cũ mà không mất widget. Chưa cấu hình thì tạm ký bằng khóa debug.
val releaseKeystore = System.getenv("SIGNING_KEYSTORE")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.hyperwidget"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.hyperwidget"
        minSdk = 26
        targetSdk = 34
        versionCode = 5
        versionName = "2.3"
    }
    signingConfigs {
        if (releaseKeystore != null) create("release") {
            storeFile = releaseKeystore
            storePassword = System.getenv("SIGNING_PASSWORD")
            keyAlias = "hyperwidget"
            keyPassword = System.getenv("SIGNING_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    testImplementation("junit:junit:4.13.2")
}
