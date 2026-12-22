plugins {
    id("klabs.library")
}

dependencies {
    api(project(":core:common"))
    api(project(":core:designsystem"))
    api(libs.androidx.activity.compose)
    api(libs.androidx.lifecycle.runtime.compose)
    api(libs.androidx.lifecycle.viewmodel.compose)
}
