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
    // Meta Audience Network, reached through AdMob. The adapter asks for Google's older ads SDK, which
    // clashes with the one above. The Next-Gen SDK has its own copy of what the adapter needs.
    implementation(libs.google.ads.meta) { exclude(group = "com.google.android.gms", module = "play-services-ads") }
    implementation(libs.meta.ads)

    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)

    androidTestImplementation(project(":core:testing"))
    androidTestImplementation(libs.androidx.activity.compose)
}
