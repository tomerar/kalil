// Root build: plugin versions only (pinned in gradle/libs.versions.toml).
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.test) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.ktlint) apply false
    alias(libs.plugins.detekt)
}

// Static analysis (T097): ktlint (formatting) + detekt (code smells) on every module.
subprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    apply(plugin = "io.gitlab.arturbosch.detekt")

    extensions.configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        android.set(true)
        filter { exclude { it.file.path.contains("/build/") } }
    }
    extensions.configure<io.gitlab.arturbosch.detekt.extensions.DetektExtension> {
        buildUponDefaultConfig = true
        config.setFrom(rootProject.files("config/detekt.yml"))
        parallel = true
    }

    // CI pre-fetch (retried in ci.yml): downloads the ktlint and detekt tool classpaths up front, so a
    // Maven Central / GitHub 5xx is retried instead of failing the build's configuration.
    tasks.register("prefetchTools") {
        notCompatibleWithConfigurationCache("resolves configurations at execution time")
        val tools = listOf("ktlint", "detekt").mapNotNull { configurations.findByName(it) }
        doLast { tools.forEach { it.resolve() } }
    }
}
