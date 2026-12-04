import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
}

// The base URL of the API, set without editing this file. Precedence: -Pnovelrealm.baseUrl, then local.properties
// (never committed), then production. The flag wins over the file because it describes one build, while the file
// describes a habit of the machine: the other way round, a forgotten local address would ship in a release APK.
// Production is the default so that an installed APK works away from the home network:
//   emulator         http://10.0.2.2:8080/
//   phone over USB   http://localhost:8080/ with `adb reverse tcp:8080 tcp:8080`
//   phone over Wi-Fi http://<LAN-IP-of-the-machine>:8080/
// These local addresses are plain http and rely on usesCleartextTraffic in the manifest.
val localProperties = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

val apiBaseUrl: String = run {
    val raw = (project.findProperty("novelrealm.baseUrl") as String?)
        ?: localProperties.getProperty("novelrealm.baseUrl")
        ?: "https://novel-api.iap.software/"

    val trimmed = raw.trim()

    // Without a scheme the app builds and installs, then crashes at launch with an obfuscated trace: fail here instead.
    require(trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
        """
        novelrealm.baseUrl must start with http:// or https://, got "$trimmed".
        Fix it in local.properties (never committed), for example:
          novelrealm.baseUrl=http://localhost:8080/   phone over USB (with adb reverse tcp:8080 tcp:8080)
          novelrealm.baseUrl=http://10.0.2.2:8080/    emulator
        """.trimIndent()
    }

    // Retrofit refuses a base URL that does not end with a slash.
    if (trimmed.endsWith("/")) trimmed else "$trimmed/"
}

android {
    namespace = "com.novelrealm.mobile"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.novelrealm.mobile"
        minSdk = 26
        targetSdk = 36

        // versionCode must grow with every distributed build: Android refuses to install over an equal or higher one.
        versionCode = 4
        versionName = "1.2"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "BASE_URL", "\"$apiBaseUrl\"")
    }

    // The release signing key, declared only when local.properties names it. Android installs an update only when it
    // carries the same signature as the installed app, so losing or changing this key strands every user:
    //   novelrealm.storeFile=keys/novelrealm.jks   (relative to the project root)
    //   novelrealm.storePassword=...
    //   novelrealm.keyAlias=novelrealm
    //   novelrealm.keyPassword=...
    val releaseKeystore = localProperties.getProperty("novelrealm.storeFile")
        ?.let { rootProject.file(it) }
        ?.takeIf { it.exists() }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = localProperties.getProperty("novelrealm.storePassword")
                keyAlias = localProperties.getProperty("novelrealm.keyAlias")
                keyPassword = localProperties.getProperty("novelrealm.keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            // Without a release key, fall back to the debug key so that a release build can be installed and measured
            // on a development phone. Such an APK must never be distributed: the debug key is public and expires.
            signingConfig = if (releaseKeystore != null) {
                signingConfigs.getByName("release")
            } else {
                logger.warn(
                    "NovelRealm: release build signed with the DEBUG key " +
                        "(no novelrealm.storeFile in local.properties). " +
                        "Fine for testing on your own phone, never for distribution."
                )
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    // What the unit tests share, such as the rule that swaps the main dispatcher, lives in src/testFixtures: a file of
    // src/test is a test of one source file, and the naming check holds it to that.
    testFixtures {
        enable = true
    }
}

// The limits of the project's Kotlin code, on top of detekt's defaults: config/detekt/detekt.yml.
detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    baseline = rootProject.file("config/detekt/baseline.xml")
}

// The plain detekt task runs without type resolution, which skips the rules that need it, LongParameterList among
// them: `detekt` also runs the type-resolved analysis of the app, its unit tests and their fixtures.
tasks.named("detekt") {
    dependsOn("detektDebug", "detektDebugUnitTest", "detektDebugTestFixtures")
}

dependencies {
    detektPlugins(libs.compose.rules.detekt)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.security.crypto)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.coil.compose)
    // Without this decoder Coil shows a GIF frozen on its first frame; GifImage.kt builds the ImageLoader that uses it.
    implementation(libs.coil.gif)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    // The Compose compiler plugin applies to every source set, test fixtures included, and needs the runtime there.
    testFixturesImplementation(platform(libs.androidx.compose.bom))
    testFixturesImplementation(libs.androidx.compose.ui)
    testFixturesImplementation(libs.junit)
    testFixturesImplementation(libs.kotlinx.coroutines.test)
    // The API fakes of src/testFixtures implement the Retrofit interfaces, whose signatures use these types.
    testFixturesImplementation(libs.retrofit)
    testFixturesImplementation(libs.okhttp)
    testFixturesImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
