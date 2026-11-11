// T460a: buildSrc holds one pure generator (SKILL.md → the bundled Claude instructions) and its Gradle task.
dependencyResolutionManagement {
    repositories {
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}
