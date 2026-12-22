pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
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
