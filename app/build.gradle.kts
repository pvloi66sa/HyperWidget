plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.hyperwidget"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.hyperwidget"
        minSdk = 31
        targetSdk = 37
        versionCode = 231
        versionName = "2.3.1"
    }

    // std: installs everywhere (no notification-listener / call permissions, which
    // Google Play Protect's fraud protection blocks for sideloaded apps in Vietnam).
    // full: adds live sync + music metadata via notification access, and direct calls.
    flavorDimensions += "edition"
    productFlavors {
        create("std") {
            dimension = "edition"
            buildConfigField("boolean", "FULL", "false")
        }
        create("full") {
            dimension = "edition"
            versionNameSuffix = "-full"
            buildConfigField("boolean", "FULL", "true")
        }
        // Experimental: std + Xiaomi widget markers for HyperOS native stacking (see src/miui).
        create("miui") {
            dimension = "edition"
            versionNameSuffix = "-xepchong"
            buildConfigField("boolean", "FULL", "false")
        }
    }

    signingConfigs {
        create("hyper") {
            storeFile = rootProject.file("keystore/hyperwidget.jks")
            storePassword = "hyperwidget"
            keyAlias = "hyperwidget"
            keyPassword = "hyperwidget"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("hyper")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("hyper")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty(
                    "robolectric.dependency.repo.url",
                    providers.gradleProperty("robolectricRepo").getOrElse("https://repo1.maven.org/maven2"),
                )
                it.systemProperty("snapshots.dir", rootProject.file("snapshots-out").absolutePath)
                it.maxHeapSize = "3g"
            }
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.work:work-runtime-ktx:2.12.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core-ktx:1.7.0")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
