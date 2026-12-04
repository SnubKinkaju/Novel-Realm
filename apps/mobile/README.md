# Novel Realm for Android

The native Android client of Novel Realm, written in Kotlin with Jetpack Compose and Material 3. It is the client with every feature of the project, beside the web site of `apps/web`: it talks to the Spring Boot API of `apps/api` over `/api/**`, through a client generated from the API's contract, and its interface is in French.

## What it does

- Sign up and sign in with an email and a password; the session token is kept in encrypted preferences and renewed silently while the user is active.
- Explore the catalogue, open the detail of a novel, read and write reviews with a rating.
- Keep a library with a reading status per novel (plan to read, reading, paused, completed) and custom categories.
- Read chapters with a configurable reader: four themes, three font families, size, line height, paragraph spacing, margins, justification, full screen and keep-screen-on. The progress and the scroll position are saved, and the history lists the chapters read.
- Mark favourite chapters, save quotes from the text, and find them again from the profile.
- Discuss: comments at the end of a chapter with replies, mentions, emoji reactions, votes and GIFs; comments and reactions on single paragraphs, inside the text. What other readers post or react appears live while the chapter is open.
- Receive the replies, mentions, reactions and new chapters in the inbox, and as push notifications on the phone, even with the app closed: one Android channel per kind, which the user turns off in the settings of Android.
- Edit the profile (avatar, banner), change the password, delete the account, see other readers' public profiles, and choose the theme mode and the accent colour.

[docs/DESIGN.md](../../docs/DESIGN.md) describes its visual identity.

## Requirements

`mise dev:setup` at the repository root installs what the app needs and asks first: the Android SDK packages (platform 36.1, build tools, platform tools), the emulator with a virtual device named `NovelRealm`, and `local.properties` pointing at the SDK. `mise dev:doctor` says what is still missing. Android Studio is not required; open `apps/mobile` in it if you prefer.

| | |
|---|---|
| Language | Kotlin 2.2, Jetpack Compose, Material 3 |
| Build | Android Gradle Plugin 9.1 with its built-in Kotlin support, Gradle 9.3 through the wrapper |
| SDK | `compileSdk` 36.1, `targetSdk` 36, `minSdk` 26 (Android 8.0) |
| Libraries | Retrofit and OkHttp with kotlinx.serialization, behind the client that openapi-generator writes from `apps/api/openapi.json`; Navigation Compose, Coil (covers, animated GIFs), AndroidX Security (encrypted token storage); Firebase Cloud Messaging (push notifications) and WorkManager (the catch-up of missed notifications, and polling on a phone without Google Play services) |
| Tests | JUnit, Konsist for the architecture gates, Compose UI tests on a device |

The exact versions live in `gradle/libs.versions.toml`.

## Run

Start the stack first (`mise stack:up` at the repository root), then:

```bash
mise app:emulator   # start the virtual device and wait for it to boot, if no device is connected
mise app:run        # build the debug app, install it on the device and launch it
mise app:logs       # follow the logs of the app (logcat)
```

`mise app:run` starts the emulator itself when needed, or uses a phone plugged in over USB with debugging on. It runs `adb reverse tcp:8080 tcp:8080`, so that `localhost:8080` on the device is the API of the stack, and builds the app for `http://localhost:8080/`. `mise app:run --api <url>` builds it for another API.

### Push notifications

Firebase is initialized by hand from four values compiled into the app, without the google-services plugin nor its JSON file: the project id, the application id, the API key and the sender id of the Firebase project of Novel Realm, written as defaults in `app/build.gradle.kts`. They are public by nature, since every APK carries them. The keys `novelrealm.firebase.projectId`, `novelrealm.firebase.applicationId`, `novelrealm.firebase.apiKey` and `novelrealm.firebase.senderId` of `local.properties` override them; a build where one is blank has no push, and works otherwise. The server sends pushes only when it holds the credentials of the same Firebase project.

### The address of the API

The address is compiled into the app. It comes from the first of: the Gradle property `-Pnovelrealm.baseUrl=<url>`, then `novelrealm.baseUrl` in `local.properties`, then the production API, `https://novel-api.iap.software/`, reached through the Cloudflare tunnel. A build from Android Studio without either setting therefore talks to production. [docs/CONFIGURATION.md](../../docs/CONFIGURATION.md#the-android-app-build) lists the addresses for an emulator, a phone over USB and a phone on Wi-Fi, and how a release is signed.

## Check

From the repository root:

| Command | What it runs |
|---|---|
| `mise app:lint` | detekt on the Kotlin of the app, with the Compose rules: `config/detekt/detekt.yml` on top of the defaults. |
| `mise app:test` | The unit tests, the Konsist gates of `app/src/test/` and Android Lint. |

The limits of size and complexity are configured in `config/detekt/detekt.yml`, which the Weaver check `mobile-detekt` runs (rule `mobile-detekt-passes`); `config/detekt/baseline.xml` holds the debt that came before it. The guard `protected-files` keeps both files to the owner, and the reviewer rule `size-and-complexity` judges what detekt has no rule for.

A release build runs from this folder with `./gradlew :app:assembleRelease`; without a release key in `local.properties` it is signed with the debug key, which serves to measure a release on your own phone; [docs/CONFIGURATION.md](../../docs/CONFIGURATION.md#the-android-app-build) says how a distributed build is signed.

## Structure

The sources live in `app/src/main/java/com/novelrealm/mobile/`, in these layers. `MainActivity` and `NovelRealmApp` sit at the root of the package.

| Layer | Content |
|---|---|
| `app` | The shell: the root, the NavHosts, the tab bar and the bell; `app/notify`, the push notifications: the messaging service, the channels, the catch-up workers and the request of the permission. |
| `feature/<name>` | One package per product capability: its screens, their ViewModels, states and actions, and the components only they use. |
| `core/network` | `ApiResult` and `safeApiCall`, the authentication interceptor, the image URLs. |
| `core/data/<subject>` | The repositories and the local stores, one package per API module (`account`, `activity`, `catalog`, `library`, `reading`, `review`, `discussion`, `passage`, `notification`), plus `session` (the encrypted token) and `preferences`. |
| `core/designsystem/<subject>` | The theme and the components that know nothing of the product: placeholders, banners, the sheet scrim, the settings rows, the selection style. |
| `core/ui/<subject>` | The composables of the product that several features share: novel covers and grid items, comment threads, mentions, emoji, GIF images, paging, dates, the profile card. They take values and lambdas. |
| `di` | `AppContainer`, the object graph built by hand: the HTTP client, the APIs, the repositories and the stores. A ViewModel factory reaches it with `CreationExtras.appContainer()`. |

A screen reaches the network through the repositories of `core/data`, which return their results wrapped in `ApiResult`. A screen is its `Route`, `Screen`, `ViewModel`, `UiState` and `Action` side by side in its feature package; [docs/ARCHITECTURE.md](../../docs/ARCHITECTURE.md#the-android-app) draws how the layers depend on each other.

The client of the API is generated at every build from the contract the API commits, `apps/api/openapi.json`: the Retrofit interfaces land in `com.novelrealm.client.api` and the kotlinx.serialization models in `com.novelrealm.client.model`, under `app/build/generated`, never committed. `AppContainer` creates the interfaces, the repositories of `core/data` call them, and the features read the generated models. A breaking change of the contract therefore fails the build of the app wherever the app uses what changed.

`ArchitectureGateTest` (the layers and their imports) and `ScreenAnatomyGateTest` (the files of a screen), Konsist tests in `app/src/test/`, hold this structure with the Weaver checks `mobile-folders` and `jvm-naming` and the reviewer rules `mobile-features-and-core`, `mobile-screen-anatomy`, `mobile-data-layer`, `mobile-di` and `folders-name-a-subject`.

Unit tests live in `app/src/test/`, instrumented tests in `app/src/androidTest/`.
