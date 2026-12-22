plugins {
    id("klabs.library")
}

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui.test.junit4)
    api(libs.androidx.test.core)
    api(libs.androidx.test.ext.junit)
    api(libs.androidx.test.runner)
    api(libs.junit)
    implementation(libs.androidx.core.ktx)
    // JVM-only. KlabsAppPlugin gives these to JVM tests, so they never reach a device APK.
    compileOnly(libs.robolectric)
    compileOnly(libs.roborazzi)

    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.compose.material3)
    testImplementation(libs.androidx.activity.compose)
}
