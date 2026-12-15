plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "id.mrobis.siobimonitor"
    compileSdk = 34

    defaultConfig {
        applicationId = "id.mrobis.siobimonitor"
        minSdk = 26
        targetSdk = 34
        versionCode = 59
        versionName = "2.28.0"
    }

    signingConfigs {
        create("release") {
            // Di GitHub Actions, keystore dipulihkan dari repo secret
            // (SIOBI_MONITOR_KEYSTORE_B64 + SIOBI_MONITOR_KEYSTORE_PASSWORD)
            // supaya tanda tangan APK tidak pernah berubah antar-rilis.
            val keystorePath = System.getenv("KEYSTORE_PATH")
            if (keystorePath != null) {
                storeFile = file(keystorePath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = "siobi-monitor"
                keyPassword = System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (System.getenv("KEYSTORE_PATH") != null) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    // Klien SSH murni Java untuk membaca metrik server lewat Tailscale.
    implementation("com.github.mwiede:jsch:2.28.9")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Emulator terminal teruji ConnectBot (Apache-2.0, libvterm).
    implementation("org.connectbot:termlib:0.0.10") {
        exclude(group = "androidx.appcompat")
        exclude(group = "com.google.android.material")
    }
    constraints {
        implementation("androidx.core:core-ktx:1.13.1")
        implementation("androidx.core:core:1.13.1")
    }

    // Material 3 (Expressive) dengan Jetpack Compose.
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")

    testImplementation("junit:junit:4.13.2")
}
