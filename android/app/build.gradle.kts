import java.time.Duration
import java.util.Base64
import java.util.Properties

val releaseSuffix = 999
val maxDevSuffix = 998

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.room)
    alias(libs.plugins.roborazzi)
}

// ---- Versioning (T006) — scheme documented in android/version.properties ----
val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val vMajor = versionProps.getProperty("MAJOR").toInt()
val vMinor = versionProps.getProperty("MINOR").toInt()
val vPatch = versionProps.getProperty("PATCH").toInt()
val baseVersion = "$vMajor.$vMinor.$vPatch"
val baseCode = vMajor * 10000 + vMinor * 100 + vPatch
// KALIL_CHANNEL: "release" (release.yml, the public app.kalil, D-92), "beta" (beta-build.yml, an internal
// app.kalil.beta artifact), "dev" (dev-build.yml: a debug APK artifact, app.kalil.dev), unset = local.
val channel = providers.environmentVariable("KALIL_CHANNEL").orNull
val runNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull() ?: 0
// If set when tag v<version.properties> already exists, dev builds count as the NEXT patch so they install over the
// tagged release (review finding, P0-02). No workflow sets it since D-92 (dev-build runs assembleDebug only).
val versionAlreadyReleased = providers.environmentVariable("KALIL_VERSION_RELEASED").orNull == "true"
val devBaseCode = if (versionAlreadyReleased) baseCode + 1 else baseCode
val devBaseVersion = if (versionAlreadyReleased) "$vMajor.$vMinor.${vPatch + 1}" else baseVersion
// Dev builds of one base use min(run, 998): never wraps, never passes the tag's 999.
val devSuffix = runNumber.coerceIn(0, maxDevSuffix)
val computedVersionCode = when (channel) {
    "release" -> baseCode * 1000 + releaseSuffix
    "dev" -> devBaseCode * 1000 + devSuffix
    // Beta (D-44): one build per version, for daily use; own app id, so it never fights dev/alpha.
    "beta" -> baseCode * 1000 + devSuffix
    else -> baseCode * 1000
}
val computedVersionName = when (channel) {
    "release" -> baseVersion
    "dev" -> "$devBaseVersion-dev.$runNumber"
    "beta" -> "$baseVersion-beta.$runNumber"
    else -> "$baseVersion-local"
}
check(vMinor < 100 && vPatch < 99) { "MINOR must be < 100 and PATCH < 99 for the versionCode scheme" }

// ---- Signing (T005) — one permanent key, only from env/CI secrets, never in git ----
val keystoreB64 = providers.environmentVariable("KALIL_KEYSTORE_B64").orNull
val keystorePassword = providers.environmentVariable("KALIL_KEYSTORE_PASSWORD").orNull
val keyAliasEnv = providers.environmentVariable("KALIL_KEY_ALIAS").orNull
val keyPasswordEnv = providers.environmentVariable("KALIL_KEY_PASSWORD").orNull
val hasReleaseKey = listOf(keystoreB64, keystorePassword, keyAliasEnv, keyPasswordEnv).all { !it.isNullOrBlank() }
val releaseKeystoreFile = layout.buildDirectory.file("signing/kalil-release.jks").get().asFile
if (hasReleaseKey) {
    releaseKeystoreFile.parentFile.mkdirs()
    releaseKeystoreFile.writeBytes(Base64.getMimeDecoder().decode(keystoreB64))
} else {
    logger.warn(
        "\n⚠️  KALIL: release signing secrets not set — release builds are signed with the " +
            "DEBUG key. Never install such an APK over the real app (see ops/questions.md P0-03).\n",
    )
}

android {
    namespace = "app.kalil"
    // 011 T600a: Compose 1.13 (BOM 2026.11.01, material3 1.5) requires compiling against 37.1; targetSdk stays 37.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.kalil"
        minSdk = 29
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = computedVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // D-65: the home-screen name. The daily app (beta, later release) is just "Kalil"/"קליל";
        // test builds say so, so two installed copies are never confused.
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }

    signingConfigs {
        // Alpha channel (D-43): one fixed, NON-SECRET debug key committed to the repo, so every
        // CI debug build (app.kalil.dev) installs over the previous one and keeps the owner's
        // data. This is not the release key; the release app stays separate (app.kalil).
        getByName("debug") {
            storeFile = file("alpha-debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("kalil") {
            if (hasReleaseKey) {
                storeFile = releaseKeystoreFile
                storePassword = keystorePassword
                keyAlias = keyAliasEnv
                keyPassword = keyPasswordEnv
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-debug"
            // D-65: alpha = "Kalil (alpha)" + a slate icon background (src/debug/res), never mistaken for the daily app.
            manifestPlaceholders["appLabel"] = "@string/app_name_alpha"
            // Pseudo-locales en-XA / ar-XB catch clipping and mirroring bugs (design-system §11).
            isPseudoLocalesEnabled = true
        }
        release {
            // T092 / R16: R8 + resource shrinking keep the APK under the 30 MB budget.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Phones are ARM (the reference device = arm64); x86 libs only serve emulators (debug keeps them).
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
            // Beta (D-44): app.kalil.beta, always the fixed alpha key — adding release secrets later
            // must never change the beta's signature (that would force an uninstall).
            if (channel == "beta") applicationIdSuffix = ".beta"
            signingConfig = if (hasReleaseKey && channel != "beta") {
                signingConfigs.getByName("kalil")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        // T220: like release (R8), debug-signed and profileable, for :benchmark (Macrobenchmark + Baseline Profile).
        create("benchmark") {
            initWith(getByName("release"))
            // Its own app id: never replaces (or tempts uninstalling) the owner's real, release-signed Kalil.
            applicationIdSuffix = ".benchmark"
            manifestPlaceholders["appLabel"] = "@string/app_name_alpha" // D-65: not the daily app
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // Exported Room schemas are debug assets so MigrationTestHelper (Robolectric reads the
    // merged app assets) can open every old version. Debug APK only; release is unaffected.
    sourceSets.getByName("debug").assets.directories.add("$projectDir/schemas")

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.maxHeapSize = "3g"
                // Robolectric needs JDK internals on JDK 17+ (FileDescriptor interceptor).
                test.jvmArgs(
                    "--add-exports=java.base/jdk.internal.access=ALL-UNNAMED",
                    "--add-opens=java.base/jdk.internal.access=ALL-UNNAMED",
                    "--add-opens=java.base/java.io=ALL-UNNAMED",
                )
                // 006 A-17: app tests read the real bank with :core's parser (outside android/, a declared input).
                val bankCsv = rootProject.layout.projectDirectory.file("../data/food-bank/bank.csv").asFile
                test.systemProperty("kalil.bankCsv", bankCsv.canonicalPath)
                test.inputs.file(bankCsv)
                // Optional local override (e.g. a Maven Central mirror) for Robolectric's android-all jars.
                providers.gradleProperty("kalil.robolectricRepoUrl").orNull?.let {
                    test.systemProperty("robolectric.dependency.repo.url", it)
                }
            }
        }
    }

    lint {
        warningsAsErrors = false
        abortOnError = true
        error += listOf("HardcodedText", "MissingTranslation", "ExtraTranslation", "RtlHardcoded")
    }
}

// 014 T685 (SC-V4): `-PcomposeReports` writes the Compose compiler's stability reports and metrics to
// build/compose-reports (which composables skip, which parameters are unstable). Off by default.
if (providers.gradleProperty("composeReports").isPresent) {
    composeCompiler {
        reportsDestination = layout.buildDirectory.dir("compose-reports")
        metricsDestination = layout.buildDirectory.dir("compose-reports")
    }
}

// T460a (D-60): the instructions Snap copies, generated from skills/kalil-meal/SKILL.md (the single source) into
// each variant's assets as kalil-instructions.txt. Never checked in; the generator lives in buildSrc.
androidComponents {
    onVariants { variant ->
        val name = variant.name.replaceFirstChar { it.uppercase() }
        val generate = tasks.register<GenerateClaudeInstructions>("generate${name}ClaudeInstructions") {
            skillMd.set(rootProject.layout.projectDirectory.file("../skills/kalil-meal/SKILL.md"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(generate, GenerateClaudeInstructions::outputDir)
        // 006 T500 (D-60 pattern, D-67, A-17): the read-only food bank, from data/food-bank/bank.csv (outside android/,
        // a declared input), validated and turned into one compact JSON asset. Never checked in.
        val bank = tasks.register<GenerateFoodBank>("generate${name}FoodBank") {
            val dir = rootProject.layout.projectDirectory.dir("../data/food-bank")
            bankCsv.set(dir.file("bank.csv"))
            idsTxt.set(dir.file("ids.txt"))
            denyTxt.set(dir.file("deny.txt"))
        }
        variant.sources.assets?.addGeneratedSourceDirectory(bank, GenerateFoodBank::outputDir)
    }
}

// A release-type APK signed with the debug key must never be produced by accident: installing it
// would force an uninstall (data loss) before the next properly signed update (review finding).
val allowDebugSignedRelease = providers.gradleProperty("kalil.allowDebugSignedRelease").orNull == "true"
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    // F1-39 (D-92): the cert the release variant is signed with (the signingConfig above), checked by SigningGuard —
    // KALIL_CHANNEL=release is refused with the debug cert even when the secrets hold the debug key or the override
    // is set. Beta (D-44) is app.kalil.beta, deliberately signed with the fixed alpha key — never app.kalil.
    val withReleaseKey = hasReleaseKey && channel != "beta"
    val keystore = if (withReleaseKey) releaseKeystoreFile else file("alpha-debug.keystore")
    val storePassword = if (withReleaseKey) keystorePassword.orEmpty() else "android"
    val alias = if (withReleaseKey) keyAliasEnv.orEmpty() else "androiddebugkey"
    val buildChannel = channel
    val releaseKey = hasReleaseKey
    val override = allowDebugSignedRelease
    doFirst {
        val cert = SigningGuard.certSha256(keystore, storePassword, alias)
        SigningGuard.refusal(buildChannel, releaseKey, override, cert)?.let { throw GradleException(it) }
    }
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Screenshot goldens (T098) are committed; CI runs verifyRoborazziDebug against them.
roborazzi {
    outputDir.set(file("src/test/screenshots"))
}

dependencies {
    implementation(project(":core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.profileinstaller) // T220: installs the Baseline Profile on release builds
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.hilt.work)
    ksp(libs.hilt.androidx.compiler)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.work.runtime)
    implementation(libs.glance.appwidget)
    implementation(libs.glance.material3)
    implementation(libs.vico.compose.m3)
    implementation(libs.health.connect)
    implementation(libs.datastore.preferences)
    implementation(libs.documentfile)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.tink.android)
    implementation(libs.coil.compose)
    implementation(libs.androidx.exifinterface)
    implementation(libs.mlkit.barcode)
    implementation(libs.gms.code.scanner) // 003 U-D-16: live scanner, no camera permission

    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.room.testing)
    testImplementation(libs.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.hilt.testing)
    testImplementation(libs.okhttp.mockwebserver)
    kspTest(libs.hilt.compiler)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
}

// CI hardening: Robolectric's android-all jar comes through Gradle (cached, retried) instead of
// Robolectric's own runtime download, which failed on CI runners a few times (ops/questions.md).
// Keep the version in step with Robolectric (see ~/.m2/repository/org/robolectric/ after a run).
val robolectricJars: Configuration by configurations.creating { isTransitive = false }

dependencies {
    robolectricJars("org.robolectric:android-all-instrumented:16-robolectric-13921718-i7")
}

val syncRobolectricJars by tasks.registering(Sync::class) {
    from(robolectricJars)
    into(layout.buildDirectory.dir("robolectric-jars"))
}

tasks.withType<Test>().configureEach {
    dependsOn(syncRobolectricJars)
    // A hung test fails the build instead of blocking CI for 45 min; on CI each test's start is logged
    // so the culprit is visible. QA-21 (2026-12-06): 30, not 15 — on the 4-CPU build machine the 2109-test
    // task takes ~11 min (10m52s measured, lint alongside; no test over 11 s), leaving 15 min too little margin.
    timeout.set(Duration.ofMinutes(30))
    if (System.getenv("CI") == "true") {
        testLogging { events("started", "failed", "skipped") }
    }
    // T103: `-Pkalil.writeFixtures=true` rewrites the persona fixtures on purpose.
    providers.gradleProperty("kalil.writeFixtures").orNull?.let { systemProperty("kalil.writeFixtures", it) }
    val dir = layout.buildDirectory.dir("robolectric-jars").get().asFile.absolutePath
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", dir)
}
