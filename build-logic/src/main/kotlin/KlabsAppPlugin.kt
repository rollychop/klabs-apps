import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import java.util.Properties

/**
 * An app. The folder name decides both ids: `apps/starter` has code in `app.klabs.starter`
 * ("in" is a Kotlin keyword) and the Play package id `in.klabs.starter`.
 *
 * `apps/<name>/ads.properties` holds the real AdMob ids. Debug builds always use Google's test ids.
 * A release build without real ids has ads switched off, unless `testAds=true` asks for Google's test ads.
 * Test ads earn nothing. Real ids replace them by themselves once they are filled in.
 * `native`, `appOpen` and `rewarded` are optional: a format left out is off in release.
 *
 * `google` and `meta` switch the ad networks, in every build type. Meta's ads arrive through Google's SDK, so
 * `google=false` means no ads at all. With Meta off, its software is left out of the app.
 */
class KlabsAppPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.android")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        val ads = Properties().apply {
            val f = file("ads.properties")
            if (f.exists()) f.inputStream().use(::load)
        }
        val google = ads.switch("google")
        val meta = google && ads.switch("meta")
        if (!meta) {
            configurations.configureEach {
                exclude(mapOf("group" to "com.google.ads.mediation", "module" to "facebook"))
                exclude(mapOf("group" to "com.facebook.android", "module" to "audience-network-sdk"))
            }
        }

        extensions.configure<ApplicationExtension> {
            namespace = "app.klabs.${project.name}"
            configureAndroid(this)
            defaultConfig {
                applicationId = "in.klabs.${project.name}"
                targetSdk = versionInt("targetSdk")
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                resValue("bool", "klabs_meta_ads", meta.toString()) // Replaces the default in core/ads.
            }
            // Journeys are end-to-end tests that run both on the JVM and on a device. See docs/TESTING.md.
            listOf("test", "androidTest").forEach { sourceSets.getByName(it).kotlin.srcDir("src/journeys/kotlin") }
            packaging { resources.excludes += "META-INF/LICENSE*" }
            buildFeatures { buildConfig = true }

            signingConfigs {
                // Shared debug key, so each debug APK installs over the last one from any machine.
                getByName("debug") {
                    storeFile = rootProject.file("config/debug.keystore")
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
                // The Play upload key comes from the environment and is never kept in the repo.
                val store = System.getenv("KLABS_UPLOAD_KEYSTORE")
                if (!store.isNullOrBlank()) {
                    create("release") {
                        storeFile = file(store)
                        storePassword = System.getenv("KLABS_KEYSTORE_PASSWORD")
                        keyAlias = System.getenv("KLABS_KEY_ALIAS")
                        keyPassword = System.getenv("KLABS_KEY_PASSWORD") ?: System.getenv("KLABS_KEYSTORE_PASSWORD")
                    }
                }
            }

            buildTypes {
                getByName("debug") {
                    applicationIdSuffix = ".debug"
                    versionNameSuffix = "-debug"
                    signingConfig = signingConfigs.getByName("debug")
                    adIds(TEST_IDS, enabled = google)
                }
                getByName("release") {
                    // -PdebugSignedRelease=true makes an installable release APK without the upload key.
                    signingConfig = signingConfigs.findByName("release")
                        ?: signingConfigs.getByName("debug").takeIf { project.findProperty("debugSignedRelease") == "true" }
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                    if (project.file("proguard-rules.pro").exists()) proguardFiles("proguard-rules.pro")
                    val real = AD_KEYS.associateWith { ads.getProperty(it).orEmpty().trim() }
                    val complete = real.values.all { it.isNotEmpty() }
                    val optional = OPTIONAL_AD_KEYS.associateWith { ads.getProperty(it).orEmpty().trim() }
                    val testAds = google && !complete && ads.getProperty("testAds").orEmpty().trim() == "true"
                    adIds(if (complete) real + optional else TEST_IDS, enabled = google && (complete || testAds))
                    if (testAds && signingConfig?.name == "release") {
                        logger.warn("w: ${project.name} is signed for Play but shows test ads, which earn nothing. Fill in ads.properties.")
                    }
                }
            }
        }

        dependencies {
            listOf("common", "designsystem", "ads", "appshell")
                .filter { rootProject.file("core/$it/build.gradle.kts").exists() }
                .forEach { add("implementation", project(":core:$it")) }
            add("testImplementation", project(":core:testing"))
            add("testImplementation", libs.findLibrary("robolectric").get())
            add("testImplementation", libs.findLibrary("roborazzi").get())
            add("androidTestImplementation", project(":core:testing"))
        }
    }

    /** On unless the file says false. A typo fails the build rather than leaving a network on. */
    private fun Properties.switch(name: String): Boolean = when (val value = getProperty(name)?.trim()) {
        null, "true" -> true
        "false" -> false
        else -> throw GradleException("ads.properties: $name must be true or false, not \"$value\"")
    }

    private fun com.android.build.api.dsl.ApplicationBuildType.adIds(ids: Map<String, String>, enabled: Boolean) {
        manifestPlaceholders["admobAppId"] = ids.getValue("appId")
        buildConfigField("boolean", "ADS_ENABLED", enabled.toString())
        buildConfigField("String", "ADMOB_APP_ID", "\"${ids.getValue("appId")}\"")
        buildConfigField("String", "ADMOB_BANNER_ID", "\"${ids.getValue("banner")}\"")
        buildConfigField("String", "ADMOB_INTERSTITIAL_ID", "\"${ids.getValue("interstitial")}\"")
        buildConfigField("String", "ADMOB_NATIVE_ID", "\"${ids.getValue("native")}\"")
        buildConfigField("String", "ADMOB_APP_OPEN_ID", "\"${ids.getValue("appOpen")}\"")
        buildConfigField("String", "ADMOB_REWARDED_ID", "\"${ids.getValue("rewarded")}\"")
    }

    private companion object {
        val AD_KEYS = listOf("appId", "banner", "interstitial")
        val OPTIONAL_AD_KEYS = listOf("native", "appOpen", "rewarded")

        /** Google's public test ids: https://developers.google.com/admob/android/test-ads */
        val TEST_IDS = mapOf(
            "appId" to "ca-app-pub-3940256099942544~3347511713",
            "banner" to "ca-app-pub-3940256099942544/9214589741",
            "interstitial" to "ca-app-pub-3940256099942544/1033173712",
            "native" to "ca-app-pub-3940256099942544/2247696110",
            "appOpen" to "ca-app-pub-3940256099942544/9257395921",
            "rewarded" to "ca-app-pub-3940256099942544/5224354917",
        )
    }
}
