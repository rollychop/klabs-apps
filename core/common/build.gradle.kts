plugins {
    id("klabs.library")
}

dependencies {
    api(libs.androidx.core.ktx)
    api(libs.kotlinx.coroutines.core)
    api(libs.androidx.datastore.preferences)
    implementation(libs.compose.ui)
    implementation(libs.play.review.ktx)
}
