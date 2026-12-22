plugins {
    id("klabs.library")
}

android {
    defaultConfig { testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner" }
    testOptions { targetSdk = libs.versions.targetSdk.get().toInt() }
    packaging { resources.excludes += "META-INF/LICENSE*" }
}

dependencies {
    api(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.google.ads)
    implementation(libs.google.ump)

    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)

    androidTestImplementation(project(":core:testing"))
    androidTestImplementation(libs.androidx.activity.compose)
}
