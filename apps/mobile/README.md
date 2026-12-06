# Novel Realm for Android

The native Android client of Novel Realm, written in Kotlin with Jetpack Compose and Material 3. It is the client with every feature of the project, beside the web site of `apps/web`: it talks to the Spring Boot API of `apps/api` over `/api/**`, through a client generated from the API's contract, and its interface is in French. The [README](../../README.md) of the repository says what it does, and the guides of [docs/features/](../../docs/features/) follow each feature end to end. [The Android app](../../docs/architecture/mobile.md) describes its layers and its structure, and the [Design system](../../docs/design/design-system.md) its visual identity.

## Requirements

`mise dev:setup` at the repository root installs what the app needs and asks first: the Android SDK packages (platform 36.1, build tools, platform tools), the emulator with a virtual device named `NovelRealm`, and `local.properties` pointing at the SDK. `mise dev:doctor` says what is still missing. Android Studio is not required; open `apps/mobile` in it if you prefer.

The following table gives the toolchain of the app; the exact versions live in `gradle/libs.versions.toml`:

| Part | What it uses |
|---|---|
| Language | Kotlin 2.2, Jetpack Compose, Material 3 |
| Build | Android Gradle Plugin 9.1 with its built-in Kotlin support, Gradle 9.3 through the wrapper |
| SDK | `compileSdk` 36.1, `targetSdk` 36, `minSdk` 26 (Android 8.0) |
| Libraries | Retrofit and OkHttp with kotlinx.serialization, behind the client that openapi-generator writes from `apps/api/openapi.json`; Navigation Compose, Coil (covers, animated GIFs), AndroidX Security (encrypted token storage); Firebase Cloud Messaging (push notifications) and WorkManager (downloads, the sync of reading progress, the catch-up of missed notifications) |
| Tests | JUnit, Konsist for the architecture gates, Compose UI tests on a device |

## Run

Start the stack first (`mise stack:up` at the repository root), then:

```bash
mise app:emulator   # start the virtual device and wait for it to boot, if no device is connected
mise app:run        # build the debug app, install it on the device and launch it
mise app:logs       # follow the logs of the app (logcat)
```

`mise app:run` starts the emulator itself when needed, or uses a phone plugged in over USB with debugging on. It runs `adb reverse tcp:8080 tcp:8080`, so that `localhost:8080` on the device is the API of the stack, and builds the app for `http://localhost:8080/`. `mise app:run --api <url>` builds it for another API.

The address of the API is compiled into the app, and a build without one talks to the production API: [The Android app build](../../docs/operations/configuration.md#the-android-app-build) says where the address comes from and lists the addresses for an emulator, a phone over USB and a phone on Wi-Fi. The same section says how the four Firebase values that give the app its push notifications are set and overridden.

## Check

The following table gives the checks of the app, run from the repository root:

| Command | What it runs |
|---|---|
| `mise app:lint` | detekt on the Kotlin of the app, with the Compose rules: `config/detekt/detekt.yml` on top of the defaults. |
| `mise app:test` | The unit tests, the Konsist gates of `app/src/test/` and Android Lint. |

The limits of size and complexity are configured in `config/detekt/detekt.yml`, which the Weaver check `mobile-detekt` runs (rule `mobile-detekt-passes`); `config/detekt/baseline.xml` holds the debt that came before it. The guard `protected-files` keeps both files to the owner, and the reviewer rule `size-and-complexity` judges what detekt has no rule for.

Unit tests live in `app/src/test/`, with the Konsist gates `ArchitectureGateTest`, `ScreenAnatomyGateTest` and `BackupRulesGateTest` at its root, and instrumented tests in `app/src/androidTest/`.

A release build runs from this folder with `./gradlew :app:assembleRelease`. Without a release key in `local.properties` it is signed with the debug key, which serves to measure a release on your own phone; [The Android app build](../../docs/operations/configuration.md#the-android-app-build) says how a distributed build is signed.
