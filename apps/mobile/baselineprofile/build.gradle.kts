// The Macrobenchmark and Baseline Profile module: it drives the benchmarkRelease build of :app on a connected device,
// the VM's emulator or a phone, to measure the start and the journeys the owner finds slow, and to generate the
// baseline profile of the app (:app:generateBaselineProfile).
plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.novelrealm.baselineprofile"
    // The same SDK as :app, which this module installs and drives.
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 28
        targetSdk = 36

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

// The device is whatever adb sees, ANDROID_SERIAL choosing among several, rather than a Gradle-managed emulator.
baselineProfile {
    useConnectedDevices = true
}

dependencyLocking {
    lockAllConfigurations()
}

dependencies {
    implementation(libs.androidx.junit)
    implementation(libs.androidx.uiautomator)
    implementation(libs.androidx.benchmark.macro.junit4)
}

// The tests read the application id of the build they drive, ".benchmark" included, from this argument.
androidComponents {
    onVariants { variant ->
        val loader = variant.artifacts.getBuiltArtifactsLoader()

        variant.instrumentationRunnerArguments.put("targetAppId",
            variant.testedApks.map { requireNotNull(loader.load(it)).applicationId })
    }
}
