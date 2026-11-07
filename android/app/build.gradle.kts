import java.util.Base64
import java.util.Properties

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
// KALIL_CHANNEL: "release" (tag build), "dev" (main pre-release), unset = local.
val channel = providers.environmentVariable("KALIL_CHANNEL").orNull
val runNumber = providers.environmentVariable("GITHUB_RUN_NUMBER").orNull?.toIntOrNull()
val computedVersionCode = when (channel) {
    "release" -> baseCode * 1000 + 999
    "dev" -> baseCode * 1000 + ((runNumber ?: 0) % 999)
    else -> baseCode * 1000
}
val computedVersionName = when (channel) {
    "release" -> baseVersion
    "dev" -> "$baseVersion-dev.${runNumber ?: 0}"
    else -> "$baseVersion-local"
}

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
    compileSdk = 37

    defaultConfig {
        applicationId = "app.kalil"
        minSdk = 29
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = computedVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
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
            // Pseudo-locales en-XA / ar-XB catch clipping and mirroring bugs (design-system §11).
            isPseudoLocalesEnabled = true
        }
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKey) {
                signingConfigs.getByName("kalil")
            } else {
                signingConfigs.getByName("debug")
            }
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
    implementation(libs.datastore.preferences)
    implementation(libs.documentfile)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.tink.android)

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
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.rule)
}
