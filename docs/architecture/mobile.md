# The Android app

The app in `apps/mobile` is one Gradle module, `app`, written in Kotlin with Jetpack Compose and built on the foundations of Mihon, as [decision record 0012](../decisions/0012-build-the-android-app-on-mihon.md) explains. This page describes how its code is organised: the layers, the features, the shared core, the anatomy of a screen, the container that wires them and how the app keeps data on the device for reading offline and for each account. [apps/mobile/README.md](../../apps/mobile/README.md) says how to run and check it, [Navigation](../design/navigation.md) maps its screens and [Design system](../design/design-system.md) describes its components.

## Layers

The sources live in `app/src/main/java/com/novelrealm/mobile/`, in four layers, with the two entry points of the manifest, `MainActivity` and `NovelRealmApp`, at the root. The following table gives what each layer holds:

| Layer | Holds |
|---|---|
| `app` | The shell, which assembles the features: the root and its navigation host (`root`), the bar or rail of the five tabs (`shell`), the Recents tab that holds Updates and History (`recents`), the routes that features open in each other (`navigation`), the push notifications (`notify`), the work for reading offline (`offline`, `downloadedonly`, `statebanner`), the update prompt (`update`), the work deferred past the first frame (`startup`), the sheet that sends an item in a message (`sendto`) and the printer of quote cards that the composer and the feed share (`cardprinter`). |
| `feature/<name>` | One package per product capability, eighteen of them, each split by screen or panel, such as `feature/review/overview` or `feature/library/shelves`. |
| `core/<concern>` | What several features share, in four concerns: `network`, `data`, `designsystem` and `ui`, described in [The shared core](#the-shared-core). |
| `di` | `AppContainer`, the object graph built by hand, and the four graphs it delegates to, described in [The dependency container](#the-dependency-container). |

The following diagram shows which layer imports which. A solid arrow is an import; a dotted arrow is the one place where a feature or the shell reaches the container, the factory of a ViewModel.

```mermaid
flowchart LR
  accTitle: Layers of the Android app
  accDescr: The shell imports the features and the core. A feature imports the core. The container imports the core. Features and shell reach the container only from a ViewModel factory. Inside the core, ui uses the design system and data uses the network. Data and the container use the generated client.
  subgraph core["core"]
    ui["core/ui"] --> designsystem["core/designsystem"]
    data["core/data"] --> network["core/network"]
  end
  app["app"] --> feature["feature"]
  app --> core
  feature --> core
  di["di"] --> core
  feature -. "ViewModel factory" .-> di
  app -. "ViewModel factory" .-> di
  data --> client["com.novelrealm.client"]
  di --> client
```

`ArchitectureGateTest`, a Konsist test in `app/src/test/`, reads the sources and holds these arrows: it fails when a layer imports a layer the drawing gives it no arrow to, when a feature imports another feature, when the shell imports more of a feature than its `Route`, `Navigation` and `Screen`, when `core` holds a concern outside its four, when a file outside `core/data` and `di` uses the generated APIs or when one outside `core/network`, `core/data` and `di` uses Retrofit or OkHttp. The Weaver check `mobile-gradle` runs it with the other unit tests, and `mobile-folders` holds the packages themselves (rules `closed-layer-list`, `layers-hold-what-they-name`, `six-files-per-folder`, `files-or-folders-not-both`, `no-layer-folder` and `no-bucket-folder`). The reviewer rules `mobile-features-and-core` and `folders-name-a-subject` judge what no test reads, such as whether a package names a subject.

## Features

A feature is named after what the reader does, and the features never import each other: a screen exposes callbacks, and the shell turns them into navigation. The following table gives each feature and the guide that explains what it does:

| Feature | What it holds | Explained in |
|---|---|---|
| `account` | The account settings: the password and the deletion of the account | [Security and privacy](security.md) |
| `appearance` | The theme, the accent and the date format of the app | [Design system](../design/design-system.md) |
| `auth` | Sign-in and sign-up with an email and a password | [Security and privacy](security.md) |
| `download` | The queue of chapter downloads | [Reading](../features/reading.md) |
| `explore` | The **Explorer** tab: the catalogue, its filters and search, and adding a result to the library | [Navigation](../design/navigation.md) |
| `history` | The **Historique** page of the Recents tab | [The library](../features/library.md) |
| `inbox` | The bell: the notifications and the social notices | [Notifications](../features/notifications.md) |
| `library` | The **Bibliothèque** tab: shelves, selection and batch actions, downloads from the library | [The library](../features/library.md) |
| `member` | The lists of followers and followed members, and the search for readers | [The feed and members](../features/social.md) |
| `messages` | The mailbox, conversations, requests, sharing into a message and the messaging settings | [Direct messages](../features/messaging.md) |
| `novel` | The page of a novel: its details, its chapter list with filters and order, its place in the library and its downloads | [Reading](../features/reading.md) |
| `profile` | The **Profil** tab and the public profile of another member: shelves, showcase, quotes, comments, statistics, editing and reports | [The feed and members](../features/social.md) |
| `quote` | The quotes of a member and La Forge, the editor of quote cards | [Comments, reviews and quotes](../features/community.md) |
| `reader` | The reader: the text, passages and their threads, chapter comments, reactions, quotes and the reader settings | [Reading](../features/reading.md) |
| `review` | The reviews of a novel and their rating | [Comments, reviews and quotes](../features/community.md) |
| `settings` | The settings hub and its pages: library, downloads, notifications, privacy, blocked members, storage, advanced settings, search, about | [Navigation](../design/navigation.md) |
| `socialfeed` | The **Fil** tab: the timeline, a post and its replies, the composer and the suggested readers | [The feed and members](../features/social.md) |
| `updates` | The **Nouveautés** page of the Recents tab: the new chapters of the library | [The library](../features/library.md) |

The [Glossary](glossary.md) gives the French label of each tab and page with the name the code uses for it.

## The shared core

`core/network` is the edge of the app towards the API. `safeApiCall` runs a call of the generated client and turns its failures into an `ApiResult.Error` whose kind says whether the server answered with an error, no answer arrived or the answer did not decode. The client of the API runs four interceptors, in this order: `UncaughtExceptionInterceptor`, adapted from Mihon, turns any exception of the chain into an `IOException`, so that a failure inside an interceptor reaches the caller instead of killing the process; `AuthInterceptor` adds the session token, ends the session on a `401` and adopts the token the server renews in `X-Refreshed-Token`; `CacheFallbackInterceptor` answers a `GET` from the HTTP cache when the network fails, as [Offline and cache](#offline-and-cache) explains; and the logging interceptor writes one line per call in a debug build. `resolveImageUrl` turns the image paths of the API into addresses.

`core/data` holds the repositories and the local stores, thirty packages named after their subject rather than after a module of the API. They fall into a few families. The session and the account (`session`, `account`, `preferences`, `profile`, `membership`) know who is signed in and what they set. The catalogue and reading (`catalog`, `library`, `reading`, `chapteractivity`, `history`, `updates`, `review`, `readersearch`) carry what the reader browses and reads. The discussion (`discussion`, `passage`, `emoji`, `live`) and the quote cards (`quotecard`, `carddesign`, `cardprint`) carry what members write about the text, `live` being the client of the chapter's stream of server-sent events. The social side (`composer`, `publication`, `messages`, `messagecache`, `inbox`, `notification`) carries the feed, the messages and the bell. The device side (`offline`, `download`, `freshness`, `release`) keeps chapters, waiting progress and the update of the app. A repository calls the generated API and returns an `ApiResult` of the generated models; a store reads and writes the device. The reviewer rule `mobile-data-layer` holds that shape.

`core/designsystem` is the Nr kit: the theme and every component that knows nothing of the product, from buttons and rows to sheets, app bars and the screen frame. `ArchitectureGateTest` fails when it imports `core/data`, `core/network`, `core/ui` or the generated client, and [Design system](../design/design-system.md) describes its families. `core/ui` holds the composables of the product that several features share, such as novel covers, comment threads, mentions, GIF images and the profile card; they take values and lambdas, and `ArchitectureGateTest` fails when one imports a repository or a generated API.

The repositories call the client that the Gradle task `generateApiClient` writes from `apps/api/openapi.json` at every build, into `com.novelrealm.client.api` and `com.novelrealm.client.model`; [The two clients](contract.md#the-two-clients) explains how it is generated and what a change of the contract does to the app.

## Screens and panels

A screen is a set of files beside each other in its feature package: `XxxRoute`, its serializable navigation route with the `XxxNavigation` callbacks the shell wires; `XxxScreen`, the composable that collects the state; `XxxViewModel`; `XxxUiState`; and the sealed `XxxAction` its ViewModel receives. A panel, `XxxPanel` such as `ChapterCommentsPanel` or `OrphanedCommentsPanel`, is a part of a screen with a ViewModel of its own, which it obtains itself. A ViewModel reaches the repositories it needs through its companion `Factory` and `CreationExtras.appContainer()`, the only door from a feature to the container.

`ScreenAnatomyGateTest`, a Konsist test beside `ArchitectureGateTest`, holds the files of a screen and the shape of each, and the Compose rules of detekt that `config/detekt/detekt.yml` pins, run by the Weaver check `mobile-detekt`, hold the rest: no ViewModel forwarded, a modifier on every public composable, the composition locals the theme allows. The reviewer rules `mobile-screen-anatomy`, `state-hoisted-to-screens` and `effects-only-synchronize` judge what neither reads, and `jvm-naming` holds the names of the files.

## The dependency container

`NovelRealmApp` creates one `AppContainer` when the process starts, and every object in it is built lazily, the first time a screen or a worker asks for it. The container builds the generated APIs from one Retrofit instance, the repositories and the stores, and holds `appScope`, the scope of the work that has to outlive the ViewModel that started it, such as the progress saved when the reader closes. The reviewer rule `mobile-di` judges how ViewModels receive their dependencies.

The container delegates four groups of objects to graphs of their own in `di`:

- `AppNetwork` builds the HTTP clients from one shared OkHttp transport: the client of the API with its cache and interceptors, a download client without the session token for the APK of an update and external images and a client for the streams of server-sent events without logging or cache, whose read timeout of 60 seconds outlasts the heartbeat of a stream.
- `OfflineGraph` builds what reading offline needs: the downloaded chapters and their queue, the download settings and the progress waiting for the network.
- `PublishingGraph` builds what the posts of the feed need: the composer, its drafts and images on the device, the feed tabs and the outbox of posts.
- `ReaderDiscussions` shares one composer of comments between the panels of a reader screen and releases it when the last of them closes.

Beside the container, `NovelRealmApp` holds the components that run outside any screen: `PushComponents` for the push notifications, `OfflineComponents` for the download and progress workers and `DeferredStart`, which starts them once the first frame is drawn so that a launch draws before it builds them.

## Offline and cache

The app keeps data on the device at several levels, so that a screen draws before the network answers and a title read online opens offline. The first level is HTTP. The API lets clients keep the chapters and the page of a novel on condition that they revalidate them by their ETag, as [The API and its modules](api.md#http-caching) explains: the client of the API keeps those answers in a cache of 5 MB, a revalidation costs a `304` instead of the body and `CacheFallbackInterceptor` serves the kept answer, however old, when the network fails.

The second level is the snapshots of a few screens, kept as files in a folder per account: the library tabs (`LibrarySnapshotStore`), the updates (`UpdatesSnapshotStore`), the history (`HistorySnapshotStore`) and the messages (`MessagingCacheStore` in `core/data/messagecache`, the inbox and the latest page of the conversations opened most recently). A cold start draws them at once, the way Mihon draws from its database, and the screen then asks the server. `Freshness` in `core/data/freshness` lets the library and the updates skip their requests when the user comes back to them within a minute of a load, unless something marked them stale.

Downloads are the third level. `DownloadRepository` in `core/data/download`, adapted from Mihon's download manager, keeps a queue in a journal and the chapters as files, both in the folder of the account (`AccountFolders` in `core/data/offline`). `DownloadWorker` in `app/offline` runs the queue in WorkManager with a progress notification, checking the network itself so that a queue held back by it says why. The catalogue repositories read the downloaded chapters before or instead of the network, and the **Téléchargés uniquement** mode of `app/downloadedonly` shows only them. [Reading](../features/reading.md) explains downloads from the reader's side.

Writes that fail for want of a network wait on the device rather than being lost. The reading progress goes to `PendingProgressStore`, one list per account, and `ProgressSyncWorker` sends it once the network is back. A post waits in the outbox of `PostOutboxRepository` (`core/data/composer`) and a message in `ConversationOutbox` (`feature/messages/draft`); each keeps its draft until the server confirms it and sends it again under the same key, which the server uses to create it once. [The feed and members](../features/social.md) and [Direct messages](../features/messaging.md) follow each outbox step by step. `BackupRulesGateTest` holds that downloads, their queues, the messages and the waiting progress stay out of the cloud backup of Android.

## Data of each account

Everything the app keeps for a member is kept under the member's account, so that the next person to sign in on the same phone never sees it. `core/data/session` holds the pieces. `SessionStore` is the single source of truth of the session, which the sign-in screens and the network share. `TokenStore` keeps the session token sealed by an AES-GCM key of the Android Keystore, through the `SealedTokenVault` of `core/data/vault`, and the identity of the member apart in plain preferences, so that a launch knows who is signed in without opening the Keystore. The first read after the update from a version that kept the token in androidx.security's encrypted preferences moves it to the vault, then deletes that file and its key: `LegacySecureFile` reads the file without the library. `AccountKey` is the name the data of an account is kept under, its user id, or its pseudo for a session opened before the app kept the id. `InstallationStore` keeps an id drawn once per installation, which tells the server the devices of one account apart and stays out of the backups.

A holder of account data implements `SessionScoped` and registers with `SessionStore` when the container builds it, so that no sign-out depends on remembering it. It hears when a session starts and ends and when the account is deleted. A sign-out or a token expired after a week without the app switches what the account keeps on the disk (its downloads, its progress waiting for the network, its outboxes, its snapshots) and forgets only what lives in memory; the member finds it again at the next sign-in. A deleted account loses what the device kept of it. A store whose switch reads the disk runs it through `SessionSwitches`, one change at a time and in order, off the thread that ended the session. [Security and privacy](security.md#sessions-and-tokens) explains the token and its renewal on the server side.
