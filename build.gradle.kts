// AGP 9.x has built-in Kotlin support for Android modules: do NOT apply
// org.jetbrains.kotlin.android. The JVM-only :core module uses the KGP plugin.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
