# Architecture

This guide describes how the code of Novel Realm is organised: the API as a modular monolith of business modules and technical libraries, the OpenAPI contract it publishes, and the two clients built on it, the Android app and the web site. For each part it names the Weaver checks, the reviewer rules and the gate tests that hold its conventions; the conventions themselves are written there, in `.weaver/project/checks.json`, `.weaver/llm/rules.json` and the gate tests, not here. The [README](../README.md) says how the stack runs; [CONFIGURATION.md](CONFIGURATION.md) says how it is configured.

## The API: a modular monolith

The API is one Spring Boot application, one jar and one database, split into modules that [Spring Modulith](https://docs.spring.io/spring-modulith/reference/) verifies. Under `apps/api/src/main/java/com/novelrealm/`, the root holds `ApiApplication.java` and two packages:

| Package | Holds |
|---|---|
| `module/` | One package per business capability: what the product does. |
| `platform/` | The technical libraries the modules use: HTTP conventions, security, file storage, mail. |

A package is a module, or a library, when its `package-info.java` carries `@ApplicationModule` (the application sets `spring.modulith.detection-strategy: explicitly-annotated`). The annotation names the module and lists, in `allowedDependencies`, the modules and named interfaces it uses; the same file carries jSpecify `@NullMarked`.

What holds it: the check `api-packages` (rule `api-modules-and-libraries`), `ModularityGateTest`, and the reviewer rules `backend-modules-and-libraries` and `backend-null-marked`.

### The business modules

| Module | What it owns |
|---|---|
| `account` | Users, registration and sign-in (password and Google), the profile, the admin allow-list. |
| `catalog` | Novels, chapters and their blocks of text, genres, browsing and the rating sort. |
| `library` | The library entries of a reader and the categories they shelve them in. |
| `reading` | Chapter progress, favourite chapters, the reading history and the reading stats. |
| `review` | Reviews and ratings of novels. |
| `discussion` | Chapter comments and their threads, reactions, votes, mentions, the rules of a message (emoji, GIF), the GIF search proxy and the favourite GIFs of the members. |
| `passage` | Passage annotations: comments, reactions and quotes anchored on a block of a chapter. |
| `activity` | The "my comments" page: everything a user wrote, under chapters and on passages, in one feed. |
| `notification` | The notification bell, fed by the events of the discussion and the new chapters of the catalogue, the devices of the users, and the push that rings them. |
| `ingestion` | Fetching novels and chapters from their source, on a schedule and from the admin endpoints. See [INGESTION.md](INGESTION.md). |
| `release` | The release of the app the server runs and the address of its APK, which the update prompt of the app reads. See [DEPLOYMENT.md](DEPLOYMENT.md#the-update-prompt-of-the-app). |

### The platform libraries

| Library | What it provides |
|---|---|
| `platform.web` | The error body and the generic exception handler, the page envelope `PageResponse`, CORS, and the rule on the text of every request: a JSON string or a request parameter that holds a NUL or half of a surrogate pair answers 400 before a module reads it. |
| `platform.security` | The security filter chain, the JWT and its cookie, password hashing. It reads no account: `SessionValidityPort`, which `account.user` implements, says from when the tokens of a subject are accepted. |
| `platform.storage` | The uploaded files on disk (avatars, banners). |
| `platform.mail` | Sending mail. |
| `platform.stream` | The streams of server-sent events open on the instance, grouped by topic, their heartbeat and the threads that write to them. |

The modules use the libraries, and the business decisions that look technical, such as who is an admin, sit in their module (`account.admin`). The rule `api-libraries-never-import-modules` of the check `api-packages`, the test `aPlatformLibraryNeverDependsOnAModule` of `ArchitectureGateTest` and the reviewer rule `backend-modules-and-libraries` hold that direction.

### Dependencies between modules

The graph below is the one the modules declare in their `allowedDependencies`, and the one Spring Modulith reads from the code in `apps/api/build/spring-modulith-docs/` after the tests run. An arrow goes from the module that uses to the module it uses, labelled with the named interfaces it reaches. Every module but `ingestion` and `release` also declares `platform.web`; those arrows are left out, and `release`, which uses no module, has none.

```mermaid
flowchart LR
  subgraph modules["module"]
    account
    catalog
    library
    reading
    review
    discussion
    passage
    activity
    notification
    ingestion
    release
  end
  subgraph platform["platform"]
    web["platform.web"]
    security["platform.security"]
    storage["platform.storage"]
    mail["platform.mail"]
    stream["platform.stream"]
  end
  account --> security
  account --> storage
  account --> mail
  storage --> web
  library -- "directory" --> account
  library -- "novel" --> catalog
  reading -- "entry" --> library
  reading -- "directory" --> account
  reading -- "novel, chapter" --> catalog
  review -- "directory" --> account
  review -- "novel" --> catalog
  discussion -- "directory" --> account
  discussion -- "novel, chapter" --> catalog
  discussion --> stream
  passage -- "message, mention, reaction, vote, live" --> discussion
  passage -- "directory" --> account
  passage -- "novel, chapter" --> catalog
  activity -- "authored" --> discussion
  activity -- "authored" --> passage
  activity -- "directory" --> account
  activity -- "novel, chapter" --> catalog
  notification -- "message" --> discussion
  notification -- "directory" --> account
  notification -- "novel, chapter" --> catalog
  notification -- "entry" --> library
  notification --> stream
  ingestion -- "admin" --> account
  ingestion -- "novel, chapter" --> catalog
```

`catalog` depends on no other module: everything else is built on top of it and of `account`. `ModularityGateTest` compares this graph with the code, cycles included.

### Inside a module

A small module is one package that holds the files of its subject side by side: the controller, the service, the Spring Data repository, the entity, the request and response records, the exceptions and the exception handler. `review` is built this way. A larger module is split into sub-feature packages, one per subject, such as `catalog.novel`, `catalog.chapter`, `discussion.reaction` or `account.profile`; its root then holds only its `package-info.java`.

A file is named after its subject and its role, such as `ReviewController`, `ReviewService`, `ReviewRepository` or `ReviewResponse`, and a response record builds itself with a static factory, such as `ReviewResponse.from(...)`. The source of `ingestion` is the one port and adapter pair (`SourcePort`, `ChikariSourceAdapter`), since it stands for an external system.

What holds it: the check `api-packages` (rules `api-twelve-files-per-package`, `api-files-or-packages-not-both`, `api-no-layer-folder` and `api-no-bucket-package`), the check `jvm-naming` (rule `api-files-name-their-role`, whose list of role words is the `--role-suffixes` option of the check), the tests `noPackageIsALayerFolder`, `noFieldIsInjected` and `aControllerNeverDependsOnARepository` of `ArchitectureGateTest`, and the reviewer rules `backend-profile-fits`, `backend-responsibilities` and `backend-typing-reviewed`.

### Between modules

A module reaches another through what that module exposes: the package of a single-package module, or a sub-feature package that carries `@NamedInterface("<name>")` in its own `package-info.java`, such as `catalog :: novel`, `account :: directory` or `discussion :: authored`. A named interface holds the service others call and the records it returns; other modules refer to rows by their ID.

Each table belongs to one module, which writes it. A query that needs another module's table reads it in SQL, as the rating sort of `catalog` reads the reviews of `review`.

When a fact in one module causes work in another, the owner of the fact publishes an application event and the other module listens, in the transaction of the fact unless the work must wait for its commit:

| Event | Published by | When | Listened to by |
|---|---|---|---|
| `ReplyPostedEvent` | `discussion.message`, from the threads under a chapter and on a passage | A reply is posted: one event for the author of the thread and one for the author of the reply it answers. | `notification.bell`, which writes a `COMMENT_REPLY`. |
| `MentionPostedEvent` | `discussion.message`, likewise | A message mentions someone not already told of it as a reply. | `notification.bell`, which writes a `MENTION`. |
| `ReactionPostedEvent` | `discussion.message`, from the reactions and votes on a message under a chapter or on a passage | A reader puts an emoji, or a vote for, on the message of someone else; removing one, and a vote against, publish nothing. | `notification.bell`, which writes a `REACTION`, or grows the unread one of that message. |
| `ChaptersAddedEvent` | `catalog.chapter`, called by the ingestion once per novel at the end of its run | A run stored chapters of a novel that had some already; never on its first import. | `notification.bell`, which writes a `NEW_CHAPTER` for each reader whose library entry is `READING` or `PLAN_TO_READ`. |
| `NotificationCreatedEvent` | `notification.bell` | A notification is written, or a group of reactions grows. | `notification.push` and `notification.stream`, after the commit. |
| `NotificationReadEvent` | `notification.bell` | A notification, or the whole bell, is marked read. | `notification.stream`, after the commit. |
| `DiscussionChangedEvent` | `discussion.live`, from the messages under a chapter and on a passage, and from their reactions and votes | A message is posted, edited or deleted, or a reaction or vote on one is put, changed or removed. | `discussion.live`, after the commit. |
| `AccountDeletedEvent` | `account.directory`, from the deletion of an account | An account is deleted. | `notification.stream`, after the commit, which closes the streams of its bell. |

A message and its notifications commit together, the messages of a discussion carrying one notification per person: the reply wins over the mention, and nobody is notified of their own gesture. The reactions on a message group into one line while it is unread: each new one increments its `eventCount`, names the latest reader as its actor, and gives it a new `seq`, so that it comes back to the top of the bell and to the clients that read `after=`; once read, the next reaction opens a new line. Every writer of a notification first takes a transaction lock on the bell of the recipient, so that the seqs of one bell commit in their order and a client that reads `after=` never steps over a notification committed late; the writers of several bells take them in the order of the users. `notification.push` waits for the commit to ring the devices of the recipient through FCM, on threads of its own: a message rolled back rings nobody, and the request that posted it never waits for FCM. A reply or a mention is pushed at high priority, a reaction or new chapters at normal priority.

What holds it: `ModularityGateTest` (the named interfaces each module declares), the tests `theApiOfAModuleNeverExposesAnEntityOrARepository` and `theSubFeaturesOfAModuleHaveNoCycle` of `ArchitectureGateTest`, and the reviewer rules `backend-modules-and-libraries` and `backend-profile-fits`.

### Streams of server-sent events

Two endpoints keep a client up to date while it has a page on screen, without polling. `GET /api/notifications/stream` carries an event `notification`, whose data is `{"seq", "unreadCount"}`: the highest seq of the bell and its badge, sent after the commit of every notification written or grown and of every mark as read, so that the client reads `after=` that seq or simply redraws its badge. `GET /api/chapters/{chapterId}/live` carries an event `discussion`, whose data is `{"kind", "blockIndex"}`: `CHAPTER_COMMENT` with a null `blockIndex`, or `PASSAGE_COMMENT` with the block where the passage comment stands today, null when its text is gone, sent after the commit of every change of a message under the chapter or on one of its passages, of its reactions and of its votes. The event only says what changed: the client reads the data again through the usual endpoints. A chapter that does not exist answers 404 without a body.

Both answer `text/event-stream` with `Cache-Control: no-cache` and `X-Accel-Buffering: no`, authenticate with the bearer header of the app or the cookie of the web site, send a comment `:ping` as they open and every 25 seconds, and end after 30 minutes, when the client reconnects. A user holds at most 5 streams of the bell, one per tab or device: a sixth completes the oldest. `platform.stream` keeps the streams in memory, so an instance only reaches the clients connected to it, which is the whole audience while the API runs as one instance; it writes to them on two threads of its own, never on the thread that commits, and a stream that completes, times out, fails, or cannot be written to leaves at once. The security chain lets the async and error dispatches of a stream through, which carry no token of their own, and nothing else. The nginx of the web container passes the two paths through without buffering, cache or compression, with a read timeout above the 30 minutes of a stream.

### Contracts with the clients and the database

The HTTP paths, the JSON bodies (the error body of `platform.web`, not ProblemDetail), the status codes and the SQL schema are contracts with the installed clients and the database in service. The schema lives in `db/`, and Hibernate only maps it ([CONFIGURATION.md](CONFIGURATION.md#database-and-schema)). The reviewer rules `backend-contracts-reviewed`, `backend-sql-reviewed` and `backend-sql-semantics`, the check `api-breaking` and the check `change-scan` (no applied migration edited, every schema change listed for the owner) hold them.

The language of the code, and that of the copy users read, is held by the reviewer rule `code-in-english` and the check `jvm-english`.

### The tests of the API

The tests sit under `apps/api/src/test/` in the package of the class they test. The gate tests, which cover no single class, sit at the root package `com.novelrealm`. `src/testFixtures` holds the shared PostgreSQL container, built from `db/init`, that the `@DataJpaTest` tests run against. The reviewer rule `backend-tests-check-behaviour` says which kind of test covers what, and the checks `jvm-naming` (rule `unit-test-mirrors-source`) and `jvm-test-counts` hold their names and their counts.

### The checks of the API

| Check | What it runs | How to run it |
|---|---|---|
| `ModularityGateTest` | Spring Modulith on the modules, their declared dependencies and named interfaces. It also writes the module documentation to `build/spring-modulith-docs/`. | `./gradlew test` from `apps/api` |
| `ArchitectureGateTest` | ArchUnit on what Spring Modulith does not see: injection, what a module exposes, the direction between libraries and modules, controllers and repositories, cycles between sub-features, layer folders. | `./gradlew test` from `apps/api` |
| `api-packages` | `tools/ci/linters/jvm/check-folders.mjs` on the packages of the API, with the options of the check. | `node ../../tools/ci/linters/jvm/check-folders.mjs` from `apps/api`, with the options of the check in `.weaver/project/checks.json` |
| `jvm-naming` | `tools/ci/linters/jvm/check-naming.mjs` on the names of files, packages and tests. | `node tools/ci/linters/jvm/check-naming.mjs --base HEAD` with the options of the check |
| `jvm-english` | `tools/ci/linters/jvm/check-english.mjs` on comments, log messages and test names. | `node tools/ci/linters/jvm/check-english.mjs --base HEAD` |

`-PgateModule=<module>` narrows both gate tests to one module, such as `./gradlew test --tests '*GateTest' -PgateModule=review`. Weaver runs the checks at the end of an agent's task; [AGENTS.md](../AGENTS.md) lists the commands of the others.

## The contract

The API describes itself: springdoc reads the controllers and their request and response records and builds an OpenAPI 3.0 description, which both clients are generated from: the endpoints and the bodies the clients use come from it.

```mermaid
flowchart LR
  controllers["Controllers and records of apps/api"] -- "springdoc, OpenApiConfig" --> docs["/v3/api-docs<br>dev profile and tests"]
  docs -- "OpenApiContractGateTest" --> spec["apps/api/openapi.json<br>committed"]
  spec -- "openapi-generator, at every build" --> kotlin["com.novelrealm.client<br>app/build/generated"]
  spec -- "openapi-typescript, mise web:api-types" --> types["src/lib/api/schema.d.ts<br>committed"]
  kotlin --> app["Android app"]
  types --> web["Web site"]
```

| Piece | Where it lives | What it does |
|---|---|---|
| The description | `platform.web.OpenApiConfig`, `springdoc` in `application.yml` | Names each tag after its controller and each operation after its tag and method, declares the cookie and bearer security and the error bodies, and writes a record component as `nullable` only when it carries jSpecify `@Nullable`. `/v3/api-docs` answers in the `dev` profile (`application-dev.yml`) and in the tests only: production serves no description. |
| The committed contract | `apps/api/openapi.json` | The description as the controllers produce it, keys sorted, so that its diff is the change of the contract. `mise api:openapi` rewrites it; `mise api:breaking --base <commit>` lists, with oasdiff, what a change breaks for the installed apps. |
| The Kotlin client | `apps/mobile/app/build.gradle.kts`, task `generateApiClient` | Retrofit interfaces in `com.novelrealm.client.api` and kotlinx.serialization models in `com.novelrealm.client.model`, generated under `app/build/generated` before each compilation and never committed. |
| The TypeScript types | `apps/web/src/lib/api/schema.d.ts` | The paths, operations and schemas of the contract as types, generated by `scripts/generate-api-types.mjs` and committed, which the transport of `src/lib/api/` reads. |

A change to a controller or a record therefore shows in three places: the diff of `openapi.json`, the build of the app wherever it uses what changed, and the type check of the web site.

What holds it: `OpenApiContractGateTest` fails when `openapi.json` is not what `/v3/api-docs` answers, and `OpenApiConfigTest` covers the customizers; the Weaver checks `api-contract` (the gate test), `api-breaking` (the breaking changes, as a warning for the owner) and `web-api-types` (the generated types against the contract); and the reviewer rules `external-data-parsed` and `web-api-from-contract`.

## The Android app

The app in `apps/mobile` keeps its sources in `app/src/main/java/com/novelrealm/mobile/`, in four layers, with `MainActivity` and `NovelRealmApp`, the entry points of the manifest, at the root:

| Layer | Holds |
|---|---|
| `app` | The shell: the root and its navigation hosts, the tab bar, the notification bell. |
| `feature/<name>` | One package per product capability (`account`, `appearance`, `auth`, `explore`, `history`, `inbox`, `library`, `member`, `novel`, `profile`, `quote`, `reader`, `review`), split by screen or panel: `feature/review/overview`, `feature/library/shelf`. |
| `core/<concern>` | What several features share, in four concerns: `network` (`ApiResult`, the authentication interceptor, the image URLs), `data/<subject>` (the repositories and local stores, one package per API module plus `session` and `preferences`), `designsystem/<subject>` (the theme and the components that know nothing of the product) and `ui/<subject>` (the product's composables that several features share, such as the comment threads and the novel covers). |
| `di` | `AppContainer`, the object graph built by hand: the HTTP client, the generated APIs, the repositories and the stores. |

```mermaid
flowchart LR
  app --> feature
  app --> core
  feature --> core
  di --> core
  feature -. "ViewModel factory" .-> di
  app -. "ViewModel factory" .-> di
  subgraph core["core"]
    ui["core/ui"] --> designsystem["core/designsystem"]
    data["core/data"] --> network["core/network"]
  end
  data --> client["com.novelrealm.client"]
  di --> client
```

A screen is a set of files beside each other in its feature package: `XxxRoute` (its serializable navigation route), `XxxScreen` (the composable that collects the state), `XxxViewModel`, `XxxUiState` and the sealed `XxxAction` its ViewModel receives. A panel, `XxxPanel` such as `ChapterCommentsPanel`, is a part of a screen with a ViewModel of its own. A ViewModel reaches the repositories it needs through its companion `Factory` and `CreationExtras.appContainer()`; a repository calls a generated API and returns an `ApiResult`.

What holds it: the Konsist tests `ArchitectureGateTest` (the layers and their imports) and `ScreenAnatomyGateTest` (the files of a screen) in `app/src/test/`; the Weaver checks `mobile-folders` (rules `closed-layer-list`, `layers-hold-what-they-name`, `six-files-per-folder`, `files-or-folders-not-both`, `no-layer-folder` and `no-bucket-folder`), `jvm-naming`, `mobile-detekt` (detekt with the Compose rules, `config/detekt/`) and `mobile-gradle`; and the reviewer rules `mobile-features-and-core`, `mobile-screen-anatomy`, `mobile-data-layer`, `mobile-di`, `folders-name-a-subject`, `external-data-parsed`, `state-hoisted-to-screens` and `effects-only-synchronize`. [apps/mobile/README.md](../apps/mobile/README.md) says how to run and check it.

## The web site

The web site in `apps/web` is a React 19 application built by Vite, in TypeScript. TanStack Query holds the server state, React Router 7 in data mode routes it, nuqs keeps the state of the URL, zod parses the data the contract leaves untyped (the error bodies, the reader settings stored with the account), and Tailwind CSS 4 with the shadcn primitives styles it. Its sources live in `src/`, in these layers, with `main.tsx`, the entry `index.html` loads, at the root:

| Layer | Holds |
|---|---|
| `app` | The start of the application (`bootstrap/`: the query client, the providers), the router (`router/`: the route tree, the session middleware, the error boundaries) and the shell (`shell/`: the layout, the navigation bar, the footer), which `main.tsx` starts. |
| `pages/<domain>` | One route module per page, `<name>.page.tsx`, which the router loads lazily and which composes features. |
| `features/<domain>/<feature>` | The screens and their parts, grouped by domain, where a domain is a business module of the API: `account`, `catalog`, `library`, `reading`, `review`, `discussion`, `passage`, `activity`, `notification`, `ingestion`. `features/catalog/novel-detail` and `features/reading/reader` are examples. |
| `modules/<subject>` | What no domain owns and several need, each with an `index.ts` entry: `session` (the current user and sign-out), `login` (the sign-in and sign-up forms), `preferences` (the accent, the theme and the reader settings stored with the account), `shelving` (a novel's place in the library), `reading-progress` (progress, favourites, history and stats of reading) and `reviews`. |
| `components/<subject>` | Presentational components, such as `async-region`, `novel-cover`, `poster-card`, `popover-panel`, `select-menu`, `star-rating` or `view-toggle`; `components/primitives/` holds the shadcn primitives as its generator writes them. |
| `hooks` | Hooks of the interface, such as `use-dismiss`. |
| `lib/<subject>` | Code outside React: the API transport (`api/`), the queries several domains read (`queries/`), the route paths (`routing/`), dates, storage, styling and DOM helpers. |
| `styles`, `assets` | The stylesheet and its tokens, and static files. |

Inside a feature or a module, files are grouped in kind folders, `ui/` for components, `hooks/` for hooks, queries and mutations, `lib/` for helpers and mappers, then `types/`, `constants/` and `state/`, and the suffix of a file names its kind, such as `catalog.queries.ts` in `hooks/` or `novel-filter.helpers.ts` in `lib/`. The check `web-folders` holds the layers and the folders (rules `web-closed-layer-list`, `web-layers-hold-what-they-name`, `web-one-name-per-folder-kind`, `web-index-only-as-module-entry`, `web-six-files-per-folder`, `web-files-or-folders-not-both` and `web-no-bucket-folder`), the check `web-naming` the names (rules `web-kebab-case-file-names`, `web-file-suffix-table` and `web-unit-test-mirrors-source`; the suffixes of each kind folder are listed in `tools/ci/linters/web/check-naming.mjs`), and the reviewer rules `web-folders-name-a-subject` and `files-name-their-role` judge what they cannot.

```mermaid
flowchart LR
  main["main.tsx"] --> app
  app --> pages
  pages --> features
  pages --> modules
  features --> modules
  features --> lib
  features --> components
  modules --> lib
  modules --> components
  components --> hooks
  components --> lib
  lib --> schema["lib/api/schema.d.ts"]
```

The arrows are the imports each layer makes, held by the rules `web-app-imported-by-main-only`, `web-shared-layers-import-no-feature`, `web-modules-imported-by-their-entry`, `web-module-boundaries`, `web-layers-read-what-they-name` and `web-no-cross-domain-imports` of the check `web-lint`, and by `web-no-import-cycle` of the check `web-cycles`.

The contract reaches a screen in three steps. `src/lib/api/` is a thin typed transport: `call(method, path, options)` checks the path, the parameters and the body against `schema.d.ts`, sends the request with the session cookie and turns a failure into an `ApiError`; `readOptions(path, options)` builds the TanStack Query definition of a GET, keyed on the path and its parameters. A feature or a module declares its queries in a `*.queries.ts` beside the operations it calls and its writes in a `*.mutations.ts`, which update or invalidate the queries they change. A component reads them through a hook and renders through `AsyncRegion` for its loading and error states. The rules `web-query-keys-beside-fetchers` (check `web-lint`), `web-api-from-contract`, `web-external-data-parsed` and `web-no-server-state-copies` hold this path.

The paths of the routes are those the site has always had (`/profil`, `/historique`, `/novels/:id`), listed in `src/lib/routing/paths.constants.ts`; the reviewer rule `web-routes-keep-their-paths` keeps them.

What holds it: the ESLint configuration of `apps/web` (`eslint.config.js` and the local plugin of `eslint/`), its ast-grep rules (`ast-grep/`), dependency-cruiser, knip, jscpd and the bundle budget, all run by the Weaver checks `web-format`, `web-types`, `web-lint`, `web-lint-rules`, `web-unused`, `web-cycles`, `web-tests`, `web-coverage`, `web-api-types`, `web-build`, `web-ast-grep`, `web-naming`, `web-folders`, `web-test-counts`, `web-comments`, `web-english`, `web-assertions` and `web-duplication`; and the reviewer rules whose name starts with `web-`, with the shared rules whose scope includes `apps/web`. [apps/web/README.md](../apps/web/README.md) says how to run and check it.
