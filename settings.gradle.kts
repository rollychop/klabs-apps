pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        // Google's copy of Maven Central, tried first because Central rate-limits busy build machines.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's copy of Maven Central, tried first because Central rate-limits busy build machines.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "klabs-apps"

// Every folder in core/ and apps/ that has a build file is a module, so adding one needs no edit here.
listOf("core", "apps").forEach { group ->
    file(group).listFiles().orEmpty()
        .filter { it.resolve("build.gradle.kts").isFile }
        .sortedBy { it.name }
        .forEach { include(":$group:${it.name}") }
}
