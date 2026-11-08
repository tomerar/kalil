// T220 (002 SC-D2/SC-D3): Macrobenchmarks (startup, Today scroll) and the Baseline Profile generator.
// Device only (owner action, ops/manual-tests.md › v0.9.0 performance). The benchmark build is a separate app
// (app.kalil.benchmark): set it up once (restore a backup) so the runs measure Today, not onboarding.
plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "app.kalil.benchmark"
    compileSdk = 37

    defaultConfig {
        minSdk = 29
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        create("benchmark") {
            isDebuggable = true
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    targetProjectPath = ":app"
    experimentalProperties["android.experimental.self-instrumenting"] = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.test.ext.junit)
}

androidComponents {
    beforeVariants(selector().all()) { it.enable = it.buildType == "benchmark" }
}
