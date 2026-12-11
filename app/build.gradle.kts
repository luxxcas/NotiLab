import java.util.Base64
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    alias(libs.plugins.android.application)
    // AGP 9.x has built-in Kotlin support; org.jetbrains.kotlin.android must NOT be applied.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Manual CI builds are debug-signed; only tag pushes may use the release key.
val isDevBuild = project.findProperty("notilabDevBuild") == "true"

android {
    namespace = "com.luxxcas.notilab"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        applicationId = "com.luxxcas.notilab"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = (project.findProperty("versionCode") as? String)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as? String) ?: "0.1.0-local"
        androidResources.localeFilters += listOf("en", "zh-rCN")
    }

    signingConfigs {
        create("release") {
            // Path only. The keystore is decoded from CI secrets immediately
            // before the signing task runs, never at configuration time.
            storeFile = layout.buildDirectory.file("notilab-release.p12").get().asFile
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("KEY_ALIAS") ?: "notilab"
            keyPassword = System.getenv("KEY_PASSWORD") ?: ""
            storeType = "PKCS12"
        }
    }

    buildTypes {
        getByName("debug") { isMinifyEnabled = false }
        getByName("release") {
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = if (isDevBuild) {
                signingConfigs.getByName("debug")
            } else {
                signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = false
    }
}

val prepareReleaseKeystore = tasks.register("prepareReleaseKeystore") {
    onlyIf { !isDevBuild }
    doLast {
        val encoded = System.getenv("KEYSTORE_BASE64")
        if (encoded.isNullOrBlank()) {
            throw GradleException("KEYSTORE_BASE64 missing: release artifact requires the signing key")
        }
        val file = layout.buildDirectory.file("notilab-release.p12").get().asFile
        file.parentFile.mkdirs()
        file.writeBytes(Base64.getDecoder().decode(encoded))
    }
}

tasks.matching {
    it.name == "assembleRelease" || it.name == "bundleRelease" || it.name == "packageRelease"
}.configureEach {
    dependsOn(prepareReleaseKeystore)
}

// Miuix 0.9.5 ships inline members compiled for JVM 21; app code must match.
tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_21)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":storage"))
    implementation(project(":notification"))
    implementation(project(":forwarding"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)

    // Miuix is the ONLY UI kit: no Material3 components are used in this app.
    implementation(libs.miuix.ui)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.nav)
    implementation(libs.miuix.glass)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
