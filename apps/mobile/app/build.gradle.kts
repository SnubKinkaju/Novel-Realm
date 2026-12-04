import dev.detekt.gradle.Detekt
import java.util.Properties
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile
import org.openapitools.generator.gradle.plugin.tasks.GenerateTask

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.detekt)
    alias(libs.plugins.openapi.generator)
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

// The Firebase app of Novel Realm, which push notifications reach the phone through. The values are public by nature,
// every APK carries them, so they are written here; a key of local.properties (never committed) overrides each one, to
// point a build at another Firebase project. The app reads no google-services.json and applies no google-services
// plugin: NovelRealmApp initializes Firebase from these BuildConfig fields, and a build whose values are blank has no
// push, nothing else missing.
//   novelrealm.firebase.projectId, novelrealm.firebase.applicationId, novelrealm.firebase.apiKey,
//   novelrealm.firebase.senderId
val firebaseValues: Map<String, String> = mapOf(
    "FIREBASE_PROJECT_ID" to ("projectId" to "novel-realm-4f080"),
    "FIREBASE_APPLICATION_ID" to ("applicationId" to "1:1057879941740:android:84678e41ab996d6eb9ae49"),
    "FIREBASE_API_KEY" to ("apiKey" to "AIzaSyA36E1utlRda9-yxQ6N_SFh52A0k_QpsZ0"),
    "FIREBASE_SENDER_ID" to ("senderId" to "1057879941740"),
).mapValues { (_, keyAndDefault) ->
    val (key, default) = keyAndDefault
    (localProperties.getProperty("novelrealm.firebase.$key") ?: default).trim()
}

// The version of a release, which the Release workflow passes as -Pnovelrealm.version=1.3.0 (mise app:release).
// versionCode follows from it, 1.3.0 giving 10300, so that each release installs over the last: Android refuses an
// update whose versionCode is not higher. A build without the flag is a development build, "dev", below every release.
val releaseVersion: String? = (project.findProperty("novelrealm.version") as String?)?.trim()

val releaseVersionCode: Int = releaseVersion?.let { version ->
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(version)?.destructured

    requireNotNull(parts) { "novelrealm.version must read major.minor.patch, such as 1.3.0, got \"$version\"." }

    val (major, minor, patch) = parts.toList().map(String::toInt)

    require(minor < 100 && patch < 100) { "novelrealm.version $version: minor and patch must stay below 100." }

    major * 10_000 + minor * 100 + patch
} ?: 1

// A signing value from local.properties, else from the environment of the Release workflow, which has no such file.
fun signingValue(key: String, variable: String): String? = localProperties.getProperty(key) ?: System.getenv(variable)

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

        versionCode = releaseVersionCode
        versionName = releaseVersion ?: "dev"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "BASE_URL", "\"$apiBaseUrl\"")
        firebaseValues.forEach { (field, value) -> buildConfigField("String", field, "\"$value\"") }
    }

    // The release signing key, declared only when local.properties or the environment names it. Android installs an
    // update only when it carries the same signature as the installed app, so losing or changing this key strands
    // every user. `mise release:setup` writes the four lines on the owner's machine and the secrets of the workflow:
    //   novelrealm.storeFile=/home/me/.config/novelrealm/release.jks   (NOVELREALM_STORE_FILE; relative to the project root)
    //   novelrealm.storePassword=...                                   (NOVELREALM_STORE_PASSWORD)
    //   novelrealm.keyAlias=novelrealm                                 (NOVELREALM_KEY_ALIAS)
    //   novelrealm.keyPassword=...                                     (NOVELREALM_KEY_PASSWORD)
    val releaseKeystore = signingValue("novelrealm.storeFile", "NOVELREALM_STORE_FILE")
        ?.let { rootProject.file(it) }
        ?.takeIf { it.exists() }

    signingConfigs {
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = signingValue("novelrealm.storePassword", "NOVELREALM_STORE_PASSWORD")
                keyAlias = signingValue("novelrealm.keyAlias", "NOVELREALM_KEY_ALIAS")
                keyPassword = signingValue("novelrealm.keyPassword", "NOVELREALM_KEY_PASSWORD")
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
                        "(no novelrealm.storeFile in local.properties, no NOVELREALM_STORE_FILE). " +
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

// The client of the API, generated at every build from the contract the API commits, apps/api/openapi.json: Retrofit
// interfaces in com.novelrealm.client.api, kotlinx.serialization models in com.novelrealm.client.model. It lands under
// build/generated, is never committed, and is registered as generated sources, which Android Lint leaves out; the
// detekt tasks leave it out below. The app owns its Retrofit, OkHttp and Json, so of the generator's supporting files
// only CollectionFormats.kt, which the interfaces import, is kept.
val apiContract = layout.projectDirectory.file("../../api/openapi.json")

val generateApiClient = tasks.register<GenerateTask>("generateApiClient") {
    group = "openapi tools"
    description = "Generates the Kotlin client of the API from apps/api/openapi.json."
    generatorName = "kotlin"
    library = "jvm-retrofit2"
    inputSpec = apiContract
    packageName = "com.novelrealm.client"
    apiPackage = "com.novelrealm.client.api"
    modelPackage = "com.novelrealm.client.model"
    removeOperationIdPrefix = true
    cleanupOutput = true
    generateApiTests = false
    generateModelTests = false
    generateApiDocumentation = false
    generateModelDocumentation = false
    globalProperties = mapOf("apis" to "", "models" to "", "supportingFiles" to "CollectionFormats.kt")
    configOptions = mapOf(
        "serializationLibrary" to "kotlinx_serialization",
        "useCoroutines" to "true",
        // `suspend fun list(): List<LibraryEntryResponse>`: a failure throws HttpException, which safeApiCall catches.
        "useResponseAsReturnType" to "false",
        // Instants stay ISO strings, as in the hand-written DTOs, and need no contextual serializer.
        "dateLibrary" to "string",
        "enumPropertyNaming" to "UPPERCASE",
        // A value a newer API adds to an enum decodes as UNKNOWN_DEFAULT_OPEN_API instead of failing the whole response:
        // an installed app keeps working when the server ships a new notification type, say.
        "enumUnknownDefaultCase" to "true",
        // The files sit at the root of the directory that AGP registers as a source folder.
        "sourceFolder" to "",
    )
    // A free-form JSON object, such as the preferences of a user, is a JsonObject rather than an `Any` that
    // kotlinx.serialization cannot decode.
    typeMappings = mapOf("object" to "JsonObject")
    importMappings = mapOf("JsonObject" to "kotlinx.serialization.json.JsonObject")
}

// AGP sets the output directory, build/generated/kotlin/generateApiClient, the same for every variant.
androidComponents {
    onVariants { variant ->
        variant.sources.kotlin?.addGeneratedSourceDirectory(generateApiClient, GenerateTask::outputDir)
    }
}

tasks.withType<Detekt>().configureEach {
    exclude("com/novelrealm/client/**")
}

// Left out of what detekt reports on, the client must still resolve in its type-resolved analysis: without it, every
// call into the client is unresolved, and the rules that need types report false findings on the code that uses it, a
// redundant `suspend` among them. The tasks read it from the compiled classes of the app. The plugin sets their
// libraries once the project is evaluated, so this adds to them afterwards; the plain detekt task has none.
afterEvaluate {
    val compileDebugKotlin = tasks.named<KotlinJvmCompile>("compileDebugKotlin")
    tasks.withType<Detekt>().matching { it.name != "detekt" }.configureEach {
        libraries.from(compileDebugKotlin.flatMap { it.destinationDirectory })
    }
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
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.security.crypto)

    // Push notifications: Firebase Cloud Messaging without the google-services plugin, and WorkManager for the catch-up
    // of missed notifications and the polling of a phone without Google Play services.
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.work.runtime.ktx)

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
    // The architecture gate tests (ArchitectureGateTest, ScreenAnatomyGateTest) read the sources with Konsist.
    testImplementation(libs.konsist)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
