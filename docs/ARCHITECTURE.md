# Architecture

This guide describes how the code of Novel Realm is organised: the API as a modular monolith of business modules and technical libraries, the rules that keep it that way and the checks that enforce them, then the layers of the Android app. The [README](../README.md) says how the stack runs; [CONFIGURATION.md](CONFIGURATION.md) says how it is configured.

## The API: a modular monolith

The API is one Spring Boot application, one jar and one database, split into modules that [Spring Modulith](https://docs.spring.io/spring-modulith/reference/) verifies. Under `apps/api/src/main/java/com/novelrealm/`, the root holds `ApiApplication.java` alone and two packages, a closed list:

| Package | Holds |
|---|---|
| `module/` | One package per business capability: what the product does. |
| `platform/` | The technical libraries the modules use: HTTP conventions, security, file storage, mail. |

A package is a module, or a library, when its `package-info.java` carries `@ApplicationModule`: the application sets `spring.modulith.detection-strategy: explicitly-annotated`, so no package becomes a module by accident. The annotation names the module and lists, in `allowedDependencies`, the only modules and named interfaces it may use. Every module and library is also `@NullMarked`.

### The business modules

| Module | What it owns |
|---|---|
| `account` | Users, registration and sign-in (password and Google), the profile, the admin allow-list. |
| `catalog` | Novels, chapters and their blocks of text, genres, browsing and the rating sort. |
| `library` | The library entries of a reader and the categories they shelve them in. |
| `reading` | Chapter progress, favourite chapters, the reading history and the reading stats. |
| `review` | Reviews and ratings of novels. |
| `discussion` | Chapter comments and their threads, reactions, votes, mentions, the rules of a message (emoji, GIF) and the GIF search proxy. |
| `passage` | Passage annotations: comments, reactions and quotes anchored on a block of a chapter. |
| `activity` | The "my comments" page: everything a user wrote, under chapters and on passages, in one feed. |
| `notification` | The notification bell, fed by the events of the discussion. |
| `ingestion` | Fetching novels and chapters from their source, on a schedule and from the admin endpoints. See [INGESTION.md](INGESTION.md). |

### The platform libraries

| Library | What it provides |
|---|---|
| `platform.web` | The error body and the generic exception handler, the page envelope `PageResponse`, CORS. |
| `platform.security` | The security filter chain, the JWT and its cookie, password hashing. |
| `platform.storage` | The uploaded files on disk (avatars, banners). |
| `platform.mail` | Sending mail. |

A library never imports a module. Business rules, such as who is an admin or what a user may do, stay in their module even when they look technical.

### Dependencies between modules

The graph below is the one the modules declare in their `allowedDependencies`, and the one Spring Modulith reads from the code in `apps/api/build/spring-modulith-docs/` after the tests run. An arrow goes from the module that uses to the module it uses, labelled with the named interfaces it reaches. Every module but `ingestion` also declares `platform.web`; those arrows are left out.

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
  end
  subgraph platform["platform"]
    web["platform.web"]
    security["platform.security"]
    storage["platform.storage"]
    mail["platform.mail"]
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
  passage -- "message, mention, reaction, vote" --> discussion
  passage -- "directory" --> account
  passage -- "novel, chapter" --> catalog
  activity -- "authored" --> discussion
  activity -- "authored" --> passage
  activity -- "directory" --> account
  activity -- "novel, chapter" --> catalog
  notification -- "message" --> discussion
  notification -- "directory" --> account
  notification -- "novel, chapter" --> catalog
  ingestion -- "admin" --> account
  ingestion -- "novel, chapter" --> catalog
```

The graph has no cycle, and Spring Modulith fails the build if one appears. `catalog` depends on no other module: everything else is built on top of it and of `account`.

## The rules of the API

### Inside a module

- **Flat feature packages.** The controller, the service, the Spring Data repository, the entity, the request and response records, the exceptions and the exception handler of one subject live together in one package, up to twelve source files. A small module is a single package: `review` and `notification` hold their files at their root.
- **Sub-features, never layers.** A module that outgrows one package splits by subject, such as `catalog.novel`, `catalog.chapter`, `discussion.reaction` or `account.profile`. Folders named after a layer (`controller`, `service`, `repository`, `dto`, `entity`, `model`, `application`, `persistence`, `api`, `internal`) are forbidden, and so are bucket folders (`util`, `common`, `shared`, `helper`, `misc`).
- **Files or subpackages, not both.** A package holds source files or subpackages, never both, module roots included: the root of a split module holds only its `package-info.java` and its sub-feature packages.
- **Every file names its role.** A main source file is named `<Subject><Role>`, with one role of a closed list: `Controller`, `Service`, `Repository`, `Entity`, `Id`, `Request`, `Response`, `Projection`, `Event`, `Listener`, `Exception`, `ExceptionHandler`, `Config`, `Properties`, `Filter`, `Validator`, `Client`, `Port`, `Adapter`, `Job`, `Scheduler`, `Status`, `Kind`, `Type`, `Role`, `Sort`, and `Application` for `ApiApplication` alone. A file that fits none merges into the class it serves.
- **Package-private by default.** A class is public only when another sub-feature or module calls it, or when Spring or Jackson needs it.
- **No ceremony without a reason.** No interface with a single implementation, no mapper class where a static factory on the record does (`ReviewResponse.from(...)`), no domain model beside the entities. The one port and adapter pair is the source of `ingestion` (`SourcePort`, `ChikariSourceAdapter`), which stands for a real external system.

### Between modules

- **Named interfaces.** A module reaches another only through what that module exposes: the package of a single-package module, or a sub-feature package that carries `@NamedInterface("<name>")` in its own `package-info.java`, such as `catalog :: novel`, `account :: directory` or `discussion :: authored`. A named interface holds the service others call and the records it returns.
- **Entities never cross modules.** No entity and no Spring Data repository appears in what a module exposes: other modules get records and refer to rows by their ID.
- **One writer per table.** Each table is written by the module that owns it. A module may read another's table in SQL for a query that needs it, such as the rating sort of `catalog` reading `review`, but never writes it.
- **Events for side effects.** When a fact in one module causes work in another, the owner of the fact publishes an application event and the other module listens: `discussion.message` publishes `MessagePostedEvent`, `ReplyPostedEvent` and `MentionPostedEvent`, and `notification` turns them into notifications in the same transaction as the message, so that one never exists without the other.

### Behaviour that does not move

The HTTP paths, the JSON bodies (error bodies included: the API does not use ProblemDetail), the status codes and the SQL schema are contracts with the clients and the database. The schema belongs to `db/`, never to Hibernate (`ddl-auto: none`), and `open-in-view` is off.

### Language

The code is in English: identifiers, comments, log messages, test names and exception messages that only reach the logs. The error messages the app shows to its users are the product's copy and stay in French.

### Tests

Tests mirror the main package and are named after the class they test, `FooTest` for `Foo`; a test that covers no single class is a `*GateTest`. A controller is tested with `@WebMvcTest` and `MockMvcTester` (status, JSON, authentication); a query that Spring Data does not derive is tested with `@DataJpaTest` against the shared PostgreSQL container of `src/testFixtures`, built from `db/init`; a service rule is tested with plain JUnit, and Mockito where a collaborator is needed.

## How the rules are enforced

| Check | What it verifies | How to run it |
|---|---|---|
| `ModularityGateTest` | Spring Modulith: each module uses only the modules and named interfaces it declares, never in a cycle. It also writes the module documentation to `build/spring-modulith-docs/`. | `./gradlew test` from `apps/api` |
| `ArchitectureGateTest` | ArchUnit: no field injection, no entity or repository in the public methods a module exposes, no platform library depending on a module, no controller depending on a repository, no cycle between the sub-features of a module, no layer folder. | `./gradlew test` from `apps/api` |
| `api-packages` | The package rules: `module` and `platform` only, twelve files per package at most, files or subpackages, no layer or bucket folder, no module import in `platform`. | `node ../../tools/ci/linters/jvm/check-folders.mjs` from `apps/api`, with the options of the check in `.weaver/project/checks.json` |
| `jvm-naming` | File names, the role suffixes of the API, tests named after what they test. | `node tools/ci/linters/jvm/check-naming.mjs --base HEAD` with the options of the check |
| `jvm-english` | Comments, log messages and test names in English. | `node tools/ci/linters/jvm/check-english.mjs --base HEAD` |

`-PgateModule=<module>` narrows both gates to one module, such as `./gradlew test --tests '*GateTest' -PgateModule=review`. Weaver runs the checks at the end of an agent's task; [AGENTS.md](../AGENTS.md) lists the commands of the others.

## The Android app

The app in `apps/mobile` keeps its sources in `app/src/main/java/com/novelrealm/mobile/`, in three layers and nothing else:

| Layer | Holds | Never imports |
|---|---|---|
| `data` | Local storage, the remote API (Retrofit interfaces, DTOs, the authentication interceptor) and the repositories the screens call. | Compose, `ui` |
| `di` | The hand-written service locator that builds the HTTP client, the APIs and the repositories once. | |
| `ui` | The Compose screens and their view models, by feature, with the shared components and the theme. | Retrofit, OkHttp, `data.remote.api` |

A screen reaches the network only through a repository, which returns a result instead of throwing. A package holds at most six source files, and files or subpackages, not both; the `mobile-folders` check enforces it, and detekt enforces the size and complexity limits described in [apps/mobile/README.md](../apps/mobile/README.md).
