plugins {
    `kotlin-dsl`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.gradle.android)
    implementation(libs.gradle.kotlin)
    implementation(libs.gradle.compose)
}

gradlePlugin {
    plugins {
        register("klabsLibrary") {
            id = "klabs.library"
            implementationClass = "KlabsLibraryPlugin"
        }
        register("klabsJvm") {
            id = "klabs.jvm"
            implementationClass = "KlabsJvmPlugin"
        }
        register("klabsApp") {
            id = "klabs.app"
            implementationClass = "KlabsAppPlugin"
        }
    }
}
