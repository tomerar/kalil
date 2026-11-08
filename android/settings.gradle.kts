pluginManagement {
    repositories {
        google()
        // Google's Maven Central mirror first: it serves the Kotlin compiler jars directly, where Maven Central
        // redirects to GitHub releases (504s broke CI several times on 2026-11-08). Central stays as fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's Maven Central mirror first: it serves the Kotlin compiler jars directly, where Maven Central
        // redirects to GitHub releases (504s broke CI several times on 2026-11-08). Central stays as fallback.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "kalil"
include(":core", ":app", ":benchmark")
