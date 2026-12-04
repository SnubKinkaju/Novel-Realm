# Novel Realm for Android

The native Android client of Novel Realm, written in Kotlin with Jetpack Compose and Material 3. It is the primary client of the project: it talks to the Spring Boot API of `apps/api` over `/api/**`, and its interface is in French.

## What it does

- Sign up and sign in with an email and a password; the session token is kept in encrypted preferences and renewed silently while the user is active.
- Explore the catalogue, open the detail of a novel, read and write reviews with a rating.
- Keep a library with a reading status per novel (plan to read, reading, paused, completed) and custom categories.
- Read chapters with a configurable reader: four themes, three font families, size, line height, paragraph spacing, margins, justification, full screen and keep-screen-on. The progress and the scroll position are saved, and the history lists the chapters read.
- Mark favourite chapters, save quotes from the text, and find them again from the profile.
- Discuss: comments at the end of a chapter with replies, mentions, emoji reactions, votes and GIFs; comments and reactions on single paragraphs, inside the text.
- Receive notifications of replies and mentions.
- Edit the profile (avatar, banner), change the password, delete the account, see other readers' public profiles, and choose the theme mode and the accent colour.

[docs/DESIGN.md](../../docs/DESIGN.md) describes its visual identity.

## Requirements

`mise dev:setup` at the repository root installs what the app needs and asks first: the Android SDK packages (platform 36.1, build tools, platform tools), the emulator with a virtual device named `NovelRealm`, and `local.properties` pointing at the SDK. `mise dev:doctor` says what is still missing. Android Studio is not required; open `apps/mobile` in it if you prefer.

| | |
|---|---|
| Language | Kotlin 2.2, Jetpack Compose, Material 3 |
| Build | Android Gradle Plugin 9.1 with its built-in Kotlin support, Gradle 9.3 through the wrapper |
| SDK | `compileSdk` 36.1, `targetSdk` 36, `minSdk` 26 (Android 8.0) |
| Libraries | Retrofit and OkHttp with kotlinx.serialization, Navigation Compose, Coil (covers, animated GIFs), AndroidX Security (encrypted token storage) |

The exact versions live in `gradle/libs.versions.toml`.

## Run

Start the stack first (`mise stack:up` at the repository root), then:

```bash
mise app:emulator   # start the virtual device and wait for it to boot, if no device is connected
mise app:run        # build the debug app, install it on the device and launch it
mise app:logs       # follow the logs of the app (logcat)
```

`mise app:run` starts the emulator itself when needed, or uses a phone plugged in over USB with debugging on. It runs `adb reverse tcp:8080 tcp:8080`, so that `localhost:8080` on the device is the API of the stack, and builds the app for `http://localhost:8080/`. `mise app:run --api <url>` builds it for another API.

### The address of the API

The address is compiled into the app. It comes from the first of: the Gradle property `-Pnovelrealm.baseUrl=<url>`, then `novelrealm.baseUrl` in `local.properties`, then the production API, `https://novel-api.iap.software/`, reached through the Cloudflare tunnel. A build from Android Studio without either setting therefore talks to production. [docs/CONFIGURATION.md](../../docs/CONFIGURATION.md#the-android-app-build) lists the addresses for an emulator, a phone over USB and a phone on Wi-Fi, and how a release is signed.

## Check

From the repository root:

| Command | What it runs |
|---|---|
| `mise app:lint` | detekt on the Kotlin of the app, with the Compose rules: `config/detekt/detekt.yml` on top of the defaults. |
| `mise app:test` | The unit tests and Android Lint. |

detekt enforces a function of at most 50 lines (composables apart, their layout not being logic) and 4 parameters, a class of at most 300 lines, a nesting depth of 3 and a cognitive complexity of 12. The reviewer judges what detekt has no rule for: at most 15 statements in a function and 300 lines in a file. A new violation is fixed, never added to `config/detekt/baseline.xml`.

A release build runs from this folder with `./gradlew :app:assembleRelease`; without a release key in `local.properties` it is signed with the debug key, which is fine for your own phone and never for distribution.

## Structure

The sources live in `app/src/main/java/com/novelrealm/mobile/`, in three layers and nothing else:

| Layer | Content | May not import |
|---|---|---|
| `data` | Local storage (the encrypted token, the preferences, the favourite GIFs), the remote API (Retrofit interfaces, DTOs, the authentication interceptor) and the repositories that the screens call. | Compose, `ui` |
| `di` | A hand-written service locator that builds the HTTP client, the APIs and the repositories once, at application start. | |
| `ui` | The Compose screens and their view models, grouped by feature, with the shared components and the theme. | Retrofit, OkHttp, the remote API interfaces |

`MainActivity` and the `Application` class sit at the root of the package. A screen reaches the network only through a repository, and a repository returns its results wrapped in a result type rather than throwing.

Unit tests live in `app/src/test/`, instrumented tests in `app/src/androidTest/`.
