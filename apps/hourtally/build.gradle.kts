plugins {
    id("klabs.app")
}

android {
    defaultConfig {
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(project(":apps:hourtally-engine"))
}
