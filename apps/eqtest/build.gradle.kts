// A throwaway test app, on purpose free of core/ and ads: it only answers "does an equalizer stay on?".
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.klabs.eqtest"
    compileSdk = libs.versions.compileSdk.get().toInt()
    defaultConfig {
        applicationId = "in.klabs.eqtest"
        minSdk = 28 // DynamicsProcessing
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1"
    }
    signingConfigs {
        getByName("debug") { storeFile = rootProject.file("config/debug.keystore") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
