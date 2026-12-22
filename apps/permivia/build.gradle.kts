plugins {
    id("klabs.app")
}

android {
    defaultConfig {
        versionCode = 1
        versionName = "0.1.0"
    }
    // The app switches language itself, so every phone needs both, whatever its own language is.
    bundle { language { enableSplit = false } }
}

dependencies {
    implementation(project(":apps:permivia-engine"))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}
