import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun Project.versionInt(name: String): Int = libs.findVersion(name).get().requiredVersion.toInt()

/** Settings every module shares: SDK levels, Java 17, Compose, and JVM tests that can read resources. */
internal fun Project.configureAndroid(android: CommonExtension<*, *, *, *, *, *>) {
    android.apply {
        compileSdk = versionInt("compileSdk")
        defaultConfig { minSdk = versionInt("minSdk") }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }
        buildFeatures { compose = true }
        testOptions {
            unitTests {
                isIncludeAndroidResources = true
                all {
                    it.maxHeapSize = "3g"
                    // Robolectric downloads Android itself, outside Gradle and without retries. Maven Central
                    // often rate limits CI machines, so it uses Google's mirror of Central.
                    it.systemProperty("robolectric.dependency.repo.id", "google-central-mirror")
                    it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2")
                    // Real rendering, so Robolectric screenshots look like the app.
                    it.systemProperty("robolectric.graphicsMode", "NATIVE")
                    it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                    // Declared, so a test task taken from the build cache brings its screenshots with it.
                    it.outputs.dir(layout.buildDirectory.dir("e2e"))
                    it.systemProperty("roborazzi.test.record", "true")
                    // Real rendering, so Robolectric screenshots look like the app.
                    it.systemProperty("robolectric.graphicsMode", "NATIVE")
                    it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                    // Declared, so a test task taken from the build cache brings its screenshots with it.
                    it.outputs.dir(layout.buildDirectory.dir("e2e"))
                }
            }
        }
    }
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    dependencies {
        val bom = platform(libs.findLibrary("compose-bom").get())
        add("implementation", bom)
        add("testImplementation", bom)
        add("testImplementation", libs.findLibrary("junit").get())
        add("testImplementation", libs.findLibrary("kotlinx-coroutines-test").get())
    }
}
