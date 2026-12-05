plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.luxxcas.notilab"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.luxxcas.notilab"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "0.6.1-m1-dev"
    }

    signingConfigs {
        create("release") {
            val f = System.getenv("NOTILAB_KEYSTORE_FILE")
            if (f != null) {
                storeFile = file(f)
                storePassword = System.getenv("NOTILAB_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("NOTILAB_KEY_ALIAS")
                keyPassword = System.getenv("NOTILAB_KEYSTORE_PASSWORD")
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            if (System.getenv("NOTILAB_KEYSTORE_FILE") != null) signingConfig = signingConfigs.getByName("release")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (System.getenv("NOTILAB_KEYSTORE_FILE") != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    kotlin {
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21) }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":notification"))
    implementation(project(":storage"))
    implementation(project(":forwarding"))

    val composeBom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-icons-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-nav-android:0.9.4")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
