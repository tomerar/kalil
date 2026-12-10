// :core — pure Kotlin/JVM. Deterministic logic only (Constitution II). NO Android deps.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)

    testImplementation(platform(libs.junit5.bom))
    testImplementation(libs.junit5.jupiter)
    testRuntimeOnly(libs.junit5.launcher)
    testImplementation(libs.truth)
}

val bankCsv = rootDir.resolve("../data/food-bank/bank.csv")

// 013 SC-C3 (A-23): the method document's Constants table is checked against the code.
val methodDoc = rootDir.resolve("../docs/nutrition-method.md")

// 016 T725 (A-34): the medication method document's Constants table is checked against `DoseLevel.PARAMS`.
val medMethodDoc = rootDir.resolve("../docs/medication-method.md")

tasks.test {
    useJUnitPlatform()
    // 006 A-17: :core tests read the real bank (outside android/, a declared input) with :core's own parser.
    systemProperty("kalil.bankCsv", bankCsv.canonicalPath)
    inputs.file(bankCsv)
    systemProperty("kalil.methodDoc", methodDoc.canonicalPath)
    inputs.file(methodDoc)
    systemProperty("kalil.medMethodDoc", medMethodDoc.canonicalPath)
    inputs.file(medMethodDoc)
}

// Guard: fail the build if any Android / AndroidX artifact sneaks into :core.
val coreArtifacts = configurations.runtimeClasspath.flatMap { it.incoming.artifacts.resolvedArtifacts }
val forbidAndroidDeps = tasks.register("forbidAndroidDeps") {
    val artifacts = coreArtifacts
    doLast {
        val bad = artifacts.get()
            .mapNotNull {
                (it.id.componentIdentifier as? org.gradle.api.artifacts.component.ModuleComponentIdentifier)?.group
            }
            .filter { it.startsWith("androidx") || it.startsWith("com.android") || it.startsWith("com.google.android") }
            .distinct()
        check(bad.isEmpty()) { ":core must stay pure Kotlin, found Android deps: $bad" }
    }
}
tasks.named("test") { dependsOn(forbidAndroidDeps) }
