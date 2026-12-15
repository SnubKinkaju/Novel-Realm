# The API and its modules

This guide explains how the API in `apps/api` is organised. It is a modular monolith of business modules and technical libraries, whose modules depend on each other along declared lines and tell each other of their facts through events. The guide then covers the streams of server-sent events, HTTP caching, the scheduled jobs and the tests that hold the structure. For each convention it names the Weaver check, the reviewer rule or the gate test that holds it; the conventions themselves live in `.weaver/project/checks.json`, `.weaver/llm/rules.json` and the gate tests. [The API contract](contract.md) covers the OpenAPI description, [The data model](data.md) the schema and [apps/api/README.md](../../apps/api/README.md) the commands.

## Modules and libraries

The API is one Spring Boot application, built into one jar and backed by one database, and split into modules that [Spring Modulith](https://docs.spring.io/spring-modulith/reference/) verifies. Under `apps/api/src/main/java/com/novelrealm/`, the root holds `ApiApplication.java` and two packages: `module/`, with one package per business capability, and `platform/`, with the technical libraries the modules share. The record [Build the API as a modular monolith](../decisions/0001-build-the-api-as-a-modular-monolith.md) explains why the API took this shape rather than layered packages or separate services.

A package is a module, or a library, when its `package-info.java` carries `@ApplicationModule`, since the application sets `spring.modulith.detection-strategy: explicitly-annotated`. The annotation lists in `allowedDependencies` the modules, named interfaces and libraries the package uses. The same file carries jSpecify `@NullMarked`, so that nothing in the package is nullable unless it says so. The check `api-packages` (rule `api-modules-and-libraries`), `ModularityGateTest` and the reviewer rules `backend-modules-and-libraries` and `backend-null-marked` hold this layout.

The following table lists the thirteen business modules and what each owns, as their sub-packages show it:

| Module | What it owns |
|---|---|
| `account` | Accounts, registration and sign-in with a password or Google, the profile and its images, the sign-in limits, the admin allow-list and the directory through which other modules read members. |
| `activity` | The "my comments" page: everything a member wrote under chapters and on passages, in one list. |
| `catalog` | Novels, the editions that publish them, chapters and their blocks of text, genres, the browsing and search of the catalogue, the rating sort, the sheets members report from the sources and the server copy of the index of the extensions. [Sheet reports](../features/sheets.md) describes the last two. |
| `discussion` | Chapter comments and their threads, reactions, votes, mentions and their suggestions, the GIF search proxy and the favourite GIFs, and the live stream of a chapter. |
| `ingestion` | The mirror of novels and chapters from their source, on a schedule and from the admin endpoints. [Novel ingestion](../features/ingestion.md) describes it. |
| `library` | Library entries and their reading statuses, shelves with their order, memberships and preferences, the batch actions on a selection, what is new for the editions of a library before the app reads their sources, and the move of an entry to another edition. |
| `messaging` | Direct conversations, requests and their settings, sending and history, reactions and mentions, sharing a novel, a chapter, a quote or a post, reports, the stream of the messages and the push it hands over. |
| `notification` | The bell and its read state, the notices of follows, the push devices and the push through FCM, and the stream of the bell. |
| `passage` | Passage annotations anchored on a block of a chapter: comments, reactions, quotes and quote cards. |
| `reading` | Chapter progress, marks and reading dates, favourite chapters, the history, the stats, the Updates list and the place to resume a novel. |
| `release` | The release the server runs and the address of its APK, which the update prompt of the app reads. |
| `review` | Reviews and ratings of novels. |
| `social` | The feed and its posts, replies and reactions, the composer, follows and suggestions, public profiles with their stats and comments, media and their purge, privacy, blocks and reports. |

The following table lists the five libraries:

| Library | What it provides |
|---|---|
| `platform.web` | The error bodies and the generic exception handler, the page envelopes `PageResponse` and `CursorPageResponse`, CORS, the check of the text of every request, the `RevalidationFilter` of HTTP caching and the configuration of the OpenAPI description. |
| `platform.security` | The security filter chain, the JWT and its cookie, password hashing and `SessionValidityPort`, through which `account.user` says from when the tokens of a subject are accepted. |
| `platform.storage` | The uploaded images on disk: their format read from their bytes, their re-encoding, their public path under `/uploads/` and their cleanup when a transaction ends. |
| `platform.mail` | Sending mail. |
| `platform.stream` | The streams of server-sent events open on the instance, grouped by topic, with their heartbeat and the threads that write to them. |

The modules use the libraries and a library imports no module, so the business decisions that look technical sit in their module: who is an administrator in `account.admin`, how many sign-in attempts pass in `account.throttle`. The rule `api-libraries-never-import-modules` of the check `api-packages`, the test `aPlatformLibraryNeverDependsOnAModule` of `ArchitectureGateTest` and the reviewer rule `backend-modules-and-libraries` hold that direction.

## Dependencies between modules

The following graph shows the dependencies that the modules and libraries declare in their `allowedDependencies`:

<!-- module-graph:start -->
```mermaid
flowchart LR
  accTitle: Dependencies between the modules of the API
  accDescr: Each arrow goes from a module to a module or library it declares in allowedDependencies, labelled with the named interfaces it reaches; arrows to platform.web are left out.
  subgraph modules["module"]
    module_account["account"]
    module_activity["activity"]
    module_catalog["catalog"]
    module_discussion["discussion"]
    module_ingestion["ingestion"]
    module_library["library"]
    module_messaging["messaging"]
    module_notification["notification"]
    module_passage["passage"]
    module_reading["reading"]
    module_release["release"]
    module_review["review"]
    module_social["social"]
  end
  subgraph libraries["platform"]
    platform_mail["platform.mail"]
    platform_security["platform.security"]
    platform_storage["platform.storage"]
    platform_stream["platform.stream"]
    platform_web["platform.web"]
  end
  module_account --> platform_mail
  module_account --> platform_security
  module_account --> platform_storage
  module_activity -- "directory" --> module_account
  module_activity -- "chapter, novel" --> module_catalog
  module_activity -- "authored" --> module_discussion
  module_activity -- "authored" --> module_passage
  module_catalog -- "admin, directory, throttle" --> module_account
  module_discussion -- "directory" --> module_account
  module_discussion -- "chapter, novel" --> module_catalog
  module_discussion --> platform_stream
  module_ingestion -- "admin" --> module_account
  module_ingestion -- "chapter, edition, novel" --> module_catalog
  module_library -- "directory" --> module_account
  module_library -- "edition, merge, novel" --> module_catalog
  module_messaging -- "admin, directory" --> module_account
  module_messaging -- "chapter, novel" --> module_catalog
  module_messaging -- "message" --> module_discussion
  module_messaging -- "quote, quotecard" --> module_passage
  module_messaging -- "feed" --> module_social
  module_messaging --> platform_stream
  module_notification -- "directory" --> module_account
  module_notification -- "chapter, merge, novel, sheet" --> module_catalog
  module_notification -- "message" --> module_discussion
  module_notification -- "entry" --> module_library
  module_notification -- "delivery" --> module_messaging
  module_notification -- "follow" --> module_social
  module_notification --> platform_stream
  module_passage -- "directory" --> module_account
  module_passage -- "chapter, novel" --> module_catalog
  module_passage -- "live, mention, message, reaction, vote" --> module_discussion
  module_passage --> platform_storage
  module_reading -- "directory" --> module_account
  module_reading -- "chapter, edition, merge, novel" --> module_catalog
  module_reading -- "entry, migration" --> module_library
  module_review -- "directory" --> module_account
  module_review -- "merge, novel" --> module_catalog
  module_social -- "admin, directory" --> module_account
  module_social -- "chapter, merge" --> module_catalog
  module_social -- "quote, quotecard" --> module_passage
  module_social --> platform_storage
```
<!-- module-graph:end -->

An arrow goes from the module that uses to the module or library it uses, labelled with the named interfaces it reaches; an arrow without a label reaches a whole library. Every module but `ingestion` and `release` also declares `platform.web`, and so does `platform.storage`: those arrows are left out to keep the graph readable. `account` depends on no other module and `catalog` on `account` alone, for the directory of members and the limits of the sheet reports; every other module but `release` reaches both and `release` depends on nothing at all. With eighteen nodes the graph is larger than the other diagrams of the guides, since it is the component view of the whole API.

The graph is the one the code declares, not a drawing. `ModuleGraphGateTest` reads the modules with Spring Modulith and fails when the block between the two `module-graph` markers of this page differs from their declarations, and `mise api:module-graph` writes the block again. `ModularityGateTest` fails when the code reaches beyond what a module declares, cycles included. Both tests run with every test of the API, in `mise api:test` and in the API job of CI.

> [!NOTE]
> The lines between the `module-graph` markers belong to `ModuleGraphGateTest`: a hand edit fails the test, and a change of `allowedDependencies` is followed by `mise api:module-graph` in the same change.

## Inside a module

A small module is one package that holds the files of its subject side by side: the controller, the service, the Spring Data repository, the entity, the request and response records, the exceptions and the exception handler. `review` and `release` are built this way. A larger module is split into sub-feature packages, one per subject, such as `catalog.novel`, `catalog.chapter`, `discussion.reaction` or `account.profile`, and its root then holds only its `package-info.java`.

A file is named after its subject and its role, such as `ReviewController`, `ReviewService`, `ReviewRepository` or `ReviewResponse`, and a response record builds itself with a static factory, such as `ReviewResponse.from(...)`. Two external systems sit behind a port and an adapter, so that their module never reads their protocol: the source of the novels behind `SourcePort` and `ChikariSourceAdapter`, and the push behind `PushPort` and `FcmPushAdapter`, or `NoopPushAdapter` when the server has no Firebase key. `SessionValidityPort` of `platform.security`, implemented by `SessionValidityAdapter` of `account.user`, uses the same shape to let a library ask a module.

The check `api-packages` (rules `api-twelve-files-per-package`, `api-files-or-packages-not-both`, `api-no-layer-folder` and `api-no-bucket-package`) and the check `jvm-naming` (rule `api-files-name-their-role`, whose role words are the `--role-suffixes` option of the check) hold this structure. So do the tests `noPackageIsALayerFolder`, `noFieldIsInjected` and `aControllerNeverDependsOnARepository` of `ArchitectureGateTest`, and the reviewer rules `backend-profile-fits`, `backend-responsibilities` and `backend-typing-reviewed`.

Nullness is checked when the code compiles. Error Prone runs inside javac with NullAway in JSpecify mode, set up in `apps/api/build.gradle`, and NullAway treats every package under `com.novelrealm` as null-marked, subpackages included, whether or not their `package-info.java` says so. A field, a parameter or a return value that may be null is declared `@Nullable`, and a value that may be absent from a lookup is an `Optional`; a possible null dereference, or a null where none is declared, fails `mise api:build` rather than a request in production. The other checks of Error Prone run at their default severities: an error fails the build, a warning is printed by it.

## Between modules

A module reaches another through what that module exposes: the package of a single-package module, or a sub-feature package that carries `@NamedInterface("<name>")` in its own `package-info.java`, such as `catalog :: novel`, `account :: directory` or `discussion :: authored`. A named interface holds the service others call and the records it returns, and other modules refer to rows by their ID. Each table is written by one module; a query that needs the table of another module reads it in SQL, as the rating sort of `catalog` reads the reviews of `review`. `ModularityGateTest` holds the named interfaces each module declares, the tests `theApiOfAModuleNeverExposesAnEntityOrARepository` and `theSubFeaturesOfAModuleHaveNoCycle` of `ArchitectureGateTest` what they expose and the reviewer rules `backend-modules-and-libraries` and `backend-profile-fits` the rest.

When a fact of one module causes work in another, the module that owns the fact publishes a Spring application event and the other module listens. The events stay in memory: there is no registry of publications, and a listener that waits for the commit runs once the transaction of the fact succeeds. The record [Publish events in memory and keep outboxes on the client](../decisions/0009-publish-events-in-memory-and-keep-outboxes-on-the-client.md) explains why the reliability of delivery sits in the outboxes of the app instead.

The following table lists every event, who publishes it and when, who listens and whether the listener waits for the commit:

| Event | Published by | When | Listened to by | Moment |
|---|---|---|---|---|
| `ReplyPostedEvent` | `discussion.thread` and `passage.comment` | A reply is posted: one event for the author of the thread and one for the author of the message it answers. | `notification.bell`, which writes a `COMMENT_REPLY`. | In the transaction |
| `MentionPostedEvent` | `discussion.thread` and `passage.comment` | A message mentions someone not already told of it as a reply. | `notification.bell`, which writes a `MENTION`. | In the transaction |
| `ReactionPostedEvent` | `discussion.comment` and `passage.comment` | A reader puts an emoji, or a vote for, on the message of someone else; removing one, and a vote against, publish nothing. | `notification.bell`, which writes a `REACTION` or grows the unread one of that message. | In the transaction |
| `ChaptersAddedEvent` | `catalog.chapter`, called once per novel at the end of its import by the ingestion | A run stored chapters of a novel that had some already, never on its first import. | `notification.bell`, which writes a `NEW_CHAPTER` for each reader whose library entry is `READING` or `PLAN_TO_READ` and who turned the automatic update of the library on. | In the transaction |
| `ChaptersReportedEvent` | `catalog.sheet` | A sheet report added chapters past the latest one of an edition that had chapters, 20 at most, with the member who reported them. | `notification.bell`, which writes a `NEW_CHAPTER` for each reader of that edition whose library entry is `READING` or `PLAN_TO_READ` and who turned the automatic update of the library on, the reporter excepted. | In the transaction |
| `NotificationCreatedEvent` | `notification.bell` | A notification is written, or a group of reactions grows. | `notification.push`, which rings the devices, and `notification.stream`. | After the commit |
| `NotificationReadEvent` | `notification.bell` | A notification, or the whole bell, is marked read. | `notification.stream`, and `notification.push`, which sends the devices a silent message so that they clear the notifications read elsewhere. | After the commit |
| `DiscussionChangedEvent` | `discussion.thread`, `discussion.comment` and `passage.comment` | A message under a chapter or on a passage is posted, edited or deleted, or a reaction or vote on one changes. | `discussion.live`, which tells the readers of the chapter. | After the commit |
| `MemberFollowEvent` | `social.follow` | A member follows someone, asks to follow a private profile or has a request accepted. | `notification.social`, which writes a notice of the follow. | In the transaction |
| `ProfileOpenedEvent` | `social.member` | A member makes their profile public. | `social.follow`, which accepts the requests waiting for them. | In the transaction |
| `DirectPushEvent` | `messaging.sending` | A direct message is sent. | `notification.push`, which rings the devices of the recipient with the payload of `messaging.delivery`. | After the commit |
| `MessagingEvent` | `messaging.stream`, for the sending, the interactions and the conversations of `messaging` | A message is sent, changed or read, a member types, or a conversation changes. | `messaging.stream` itself, which writes to the streams of the members. | After the commit |
| `AccountDeletedEvent` | `account.profile` | An account is deleted. | `notification.stream` and `messaging.stream`, which close the streams of the account. | After the commit |

`MessagePostedEvent` of `discussion.message` is the message that the reply, mention and reaction events carry, never published alone. A listener that writes in the transaction of the fact makes the fact and its notification commit together, so a message never exists without its notifications nor the reverse; a listener that rings a device or writes to a stream waits for the commit, so a fact rolled back rings nobody. How the bell groups reactions and orders its notifications belongs to [Notifications](../features/notifications.md).

## Streams of server-sent events

Three endpoints keep a client up to date while a screen is open, without polling. Each event says only what changed, and the client reads the data again through the usual endpoints; a chapter that does not exist answers `404` without a body. The following table describes them:

| Endpoint | Event and its data | Sent after | Streams kept open |
|---|---|---|---|
| `GET /api/notifications/stream` | `notification`, with `seq` and `unreadCount`: the highest seq of the bell and its badge | The commit of every notification written or grown and of every mark as read | 5 per member, the oldest completed when a sixth opens |
| `GET /api/chapters/{chapterId}/live` | `discussion`, with `kind` and `blockIndex`: `CHAPTER_COMMENT` with no block, or `PASSAGE_COMMENT` with the block where the passage comment stands, null when its text is gone | The commit of every change of a message under the chapter or on one of its passages, of its reactions and of its votes | Any number per chapter |
| `GET /api/messaging/stream` | `messaging`, with `conversationId`, `messageId`, `kind` (`MESSAGE`, `UPDATED`, `RECEIPT`, `CONVERSATION`, `TYPING` or `REFRESH`), `typing` and `expiresAt` | The commit of every change of a conversation of the member; a conversation the member can no longer see is sent as `REFRESH` | One per device of the member, named by its `device` parameter, for up to 10 devices |

The three share the rules of `platform.stream`. Each answers `text/event-stream` with `Cache-Control: no-cache` and `X-Accel-Buffering: no`, and authenticates with the bearer header of the app or the cookie of the web site. It sends a comment `:ping` as it opens and every 25 seconds, and ends after 30 minutes, when the client reconnects. The streams live in memory, so an instance only reaches the clients connected to it, which is the whole audience while the API runs as one instance. Two threads of their own write to them, never the thread that commits, through a queue of 1,000 sends that drops an event when it is full. A client then misses one hint to read again, which the next event or its reconnection makes up for. A stream that completes, times out, fails or cannot be written to leaves its topic at once, and every stream completes when the application stops.

The security chain lets every async and error dispatch through without a token of its own: the request that started it was authorised already, and a refusal could not be written on a stream that is already sending. `EventStreamGateTest` follows a stream on a real server, with the bearer token and with the cookie, from the request that opens it to the dispatch that ends it.

In the production stack, the nginx of the web container passes `/api/notifications/stream` and `/api/chapters/{chapterId}/live` through a location of their own, without buffering, cache or compression and with a read timeout of one hour. `/api/messaging/stream` goes through the generic `/api/` location, whose settings are those of ordinary requests. The web site opens the stream of the bell only, and the app reaches the API through the tunnel rather than through nginx.

## HTTP caching

Most responses of the API leave with the `no-store` that the security chain writes, but the chapters and the page of a novel are kept by the clients and revalidated. `RevalidationFilter` of `platform.web` gives the responses of the paths it is built with a weak ETag and `Cache-Control: max-age=0, private`, and answers `304` without a body to a request whose `If-None-Match` names that ETag. The server still builds the response; only the transfer is saved. A response stale from the start is revalidated at each use. Yet a client that cannot reach the server may still show it, which is how the app shows a novel and its chapters offline.

Two configurations of `catalog` build the filter. `ChapterRevalidationConfig` covers `GET /api/chapters/{id}` and the chapter lists `GET /api/chapters/novel/{novelId}` and `GET /api/editions/{editionId}/chapters`, which weigh hundreds of kilobytes for a long novel. The list of an edition is cut from the list of its novel and carries the ETag of that list, which changes whenever a chapter of the novel does. `NovelRevalidationConfig` covers `GET /api/novels/{id}`, whose numeric path keeps the searches beside it out of the cache. The filter leaves alone a response that sets a cookie, such as one that renews the token, since a client that revalidated it later would receive a stale token. It also leaves alone every path it was not built with, because it holds the whole body until it is written and would stop the events of a stream. `RevalidationFilterTest` covers these cases.

## Scheduled work

`ApiApplication` enables scheduling for every module, and the jobs share the scheduler of `spring.task.scheduling`, whose pool holds two threads so that one slow job never holds back the heartbeat of the streams. The following table lists the jobs:

| Job | Where | When | What it does |
|---|---|---|---|
| Heartbeat of the streams | `platform.stream`, `EventStreamService` | Every 25 seconds | Sends `:ping` to every open stream, from the threads of the streams. |
| Nightly ingestion | `ingestion.job`, `IngestionScheduler` | `novelrealm.ingestion.cron`, 03:00 by default, when `novelrealm.ingestion.enabled` is true | Hands a full run to the single thread of the ingestion, whose queue holds 50 tasks; the run is skipped when the queue is full. |
| Purge of push devices | `notification.device`, `PushDeviceJob` | 04:40 every day | Forgets the devices that have not opened the app for 60 days. |
| Purge of orphan media | `social.media`, `MediaOrphanJob` | Minute 20 of every hour | Deletes the images no post carries a day after their upload, and their files once the deletion commits. |

The Compose stack turns the nightly ingestion off unless `INGESTION_ENABLED` is true, as [Configuration](../operations/configuration.md#ingestion-settings) explains. The pushes run on two threads of their own, apart from the scheduler, so the request that posts a message never waits for FCM.

## Contracts with the clients and the database

The HTTP paths, the JSON bodies (the error body of `platform.web`, not ProblemDetail), the status codes and the SQL schema are contracts with the installed clients and the database in service. [The API contract](contract.md) explains how the description of the API is produced and checked, and the schema lives in `db/`, which Hibernate only maps, as [Schema and migrations](data.md#schema-and-migrations) describes. The reviewer rules `backend-contracts-reviewed`, `backend-sql-reviewed` and `backend-sql-semantics`, the check `api-breaking` and the check `change-scan` hold them; `change-scan` refuses the edit of an applied migration and lists every schema change for the owner.

The language of the code, and that of the text users read, is held by the reviewer rule `code-in-english` and the check `jvm-english`.

### HTTP errors

The `ErrorResponse` body carries the HTTP `status`, a stable string `code`, its named string `args`, a readable `message` and a `timestamp`. A validation failure also carries `errors`, a map from field name to message, and `violations`, a list with the field, code, arguments and message of each failed constraint. A field can appear several times in the list. Spring Security handles authentication and access failures directly.

The shared codes live in `platform.web`. Modules declare their own in enums implementing `ErrorKind`. Each code describes its HTTP status and the order of its arguments. The OpenAPI description publishes those declarations in `x-error-codes` on the string property. `ApiExceptionHandler` resolves a code through the English and French bundles under `apps/api/src/main/resources/i18n/<module>/`, with shared messages in `i18n/platform/`. The request’s `Accept-Language` selects French or English. A request without the header gets French, and a request naming only other languages gets English. `ErrorCatalogGateTest` checks the bundles and `LegacyMessagesGateTest` records the French messages that installed clients display.

## Tests of the API

The tests sit under `apps/api/src/test/`, in the package of the class they test. `src/testFixtures` holds the shared PostgreSQL container, built from `db/init`, that the `@DataJpaTest` tests and the tests of a whole application run against, so `mise api:test` needs Docker. The reviewer rule `backend-tests-check-behaviour` says which kind of test covers what, and the checks `jvm-naming` (rule `unit-test-mirrors-source`) and `jvm-test-counts` hold their names and their counts.

A gate test covers no single class. The five that hold the structure of the API sit at the root package `com.novelrealm`, and the following table says what each one holds:

| Gate test | What it holds |
|---|---|
| `ModularityGateTest` | Each module reaches another only through its root package or a named interface it declares, never in a cycle, as Spring Modulith reads them; it also writes the documentation of Spring Modulith to `build/spring-modulith-docs/`. |
| `ArchitectureGateTest` | What Spring Modulith does not see, with ArchUnit: no injected field, no entity or repository in what a module exposes, no library that depends on a module, no controller that depends on a repository, no cycle between the sub-features of a module, no layer folder. |
| `ModuleGraphGateTest` | The graph of [Dependencies between modules](#dependencies-between-modules), against the declarations of the modules. |
| `OpenApiContractGateTest` | The committed `apps/api/openapi.json` is what the controllers produce, every route is described and every operation id is unique and names its controller. |
| `EventStreamGateTest` | A stream of server-sent events, on a real server, sends its headers at once, delivers its event and ends without a security error, with the token of the app and with the cookie of the web site. |

The gate tests of one subject sit in the package of their module and run a whole flow on the database: `AuthenticationGateTest` and `EmailCaseGateTest` in `account.auth`, `DiscussionRestrictionGateTest` in `discussion.thread`, `ShelfWorkflowGateTest` in `library`, `NovelReadingGateTest` in `reading.progress` and `MediaFilesGateTest` in `social.media`. [apps/api/README.md](../../apps/api/README.md#tests) gives the commands that run them, one module at a time included. The Weaver check `api-contract` runs `OpenApiContractGateTest` when an agent ends a task that changed the API; the other gate tests run with every test, in `mise api:test` and in CI.
