# Novel Realm

Novel Realm is a self-hosted reader of web novels. A Spring Boot API mirrors a catalogue of light novels from a third-party source into PostgreSQL, and an Android app and a web site read them: a personal library, a configurable reader that remembers where you stopped, and, in the app, discussions down to the paragraph. It is also a learning project, built to understand why each engineering decision is made rather than to ship features fast.

## Disclaimer

Novel Realm ships with no content of its own and is affiliated with no source. It fetches novels from a third-party source that the person running it chooses to connect, and that person is responsible for what it caches. Use it for personal use only: respect the copyright of authors and publishers, follow the terms of service of the source, support official releases whenever they exist, and make sure that connecting a source is legal where you live. The author is not responsible for how this software is used.

## Features

### The Android app

The client with every feature, in `apps/mobile` (Kotlin, Jetpack Compose, Material 3; its interface is in French):

- **Accounts.** Sign-up and sign-in with an email and a password; the session renews itself silently while the user is active, and ends after 7 days of inactivity. Profile with avatar and banner, password change, account deletion, public profiles of other readers.
- **Catalogue.** Explore the novels with search and genres, open the detail of a novel, read and write reviews with a rating.
- **Library.** A reading status per novel (plan to read, reading, paused, completed) and custom categories.
- **Reader.** Four reading themes, three font families, size, line height, paragraph spacing, margins, justification, full screen. Progress and scroll position are saved per chapter, and the history lists what was read. Favourite chapters and saved quotes.
- **Discussion.** Comments at the end of a chapter, with one level of replies, mentions, emoji reactions, votes and GIFs; comments and reactions on a single paragraph, shown in the margin of the text. Notifications of replies, mentions, reactions and new chapters, pushed to the phone.
- **Appearance.** Light, dark or system theme, and six accent colours. The settings are stored with the account, so they follow the user.
- **Updates.** When the server runs a newer release, the app offers it, downloads its APK and hands it to the installer of Android.

### The API

`apps/api` (Java 21, Spring Boot 4, Spring Data JPA, Spring Security) serves both clients under `/api/`:

| Prefix | What it serves |
|---|---|
| `/api/auth` | Registration, sign-in and sign-out. The token comes back in the body for the app and in an httpOnly cookie for the web client. Google sign-in goes through Spring's `/oauth2/authorization/google`. |
| `/api/users` | The current user, their profile, password, avatar, banner, statistics and comments; search and public profiles. |
| `/api/novels`, `/api/genres`, `/api/chapters` | The catalogue, the detail of a novel and the text of its chapters. |
| `/api/library`, `/api/categories` | The library of the user and their categories. |
| `/api/progress`, `/api/history`, `/api/favorites` | Reading progress and position, history, favourite chapters. |
| `/api/novels/{novelId}/reviews` | Reviews, ratings and their summary. |
| `/api/chapters/{chapterId}/comments`, `/api/comments`, `/api/chapters/{chapterId}/passages`, `/api/passages` | Chapter comments, paragraph comments and reactions, votes. |
| `/api/chapters/{chapterId}/quotes`, `/api/me/quotes`, `/api/quotes` | Saved quotes. |
| `/api/notifications` | Notifications and their unread count. |
| `/api/gifs` | A proxy to KLIPY, so that its key never leaves the server; off when no key is set. |
| `/api/releases/latest` | The release of the app the server runs and the address of its APK, for the update prompt of the app; open without a session. |
| `/api/admin/ingestion` | Admin endpoints of the ingestion. |

Every route but `/api/auth/**` and `/api/releases/latest` requires a session token; a request without one gets `401`. Uploaded images are served under `/uploads/`.

### Novel ingestion

The API mirrors the text light novels of [chikari.moe](https://chikari.moe) through its JSON API: a nightly job discovers new titles and fetches new chapters, and admins can import a title at once from the admin endpoints. Every step is idempotent, polite to the source, and unable to bring the API down. [docs/INGESTION.md](docs/INGESTION.md) describes it.

### The web site

The second client, in `apps/web` (React 19, TypeScript, Vite, TanStack Query, Tailwind CSS; its interface is in French too):

- **Accounts.** Sign-up and sign-in with an email and a password or with Google, in the same session as the app. Profile with avatar, banner and reading statistics, password change, account deletion.
- **Catalogue.** A home page of featured novels and shelves, an explorer with search, genres and sorts, the detail of a novel with its chapters, and its reviews with a rating.
- **Library.** A shelf board with a reading status per novel, custom categories, and a grid or list view.
- **Reader.** The chapter text with the reading themes and typography of the account, progress and position saved per chapter, favourite chapters, and the reading history.
- **Appearance.** The theme and the accent colour, stored with the account like in the app.
- **Administration.** The admin page of the ingestion: import a novel from its source, follow the imports live.

## Architecture

```mermaid
flowchart LR
  app["Android app"]
  web["Web site"]
  cloudflare["Cloudflare"]
  subgraph stack["Docker Compose stack"]
    tunnel["cloudflared"]
    api["Spring Boot API"]
    db[("PostgreSQL 16")]
    uploads[("Uploaded images")]
  end
  app -- "production: HTTPS" --> cloudflare --> tunnel --> api
  app -- "development: adb reverse to localhost:8080" --> api
  web --> api
  api --> db
  api --> uploads
  api -- "ingestion" --> chikari["chikari.moe"]
  api -- "GIF proxy" --> klipy["KLIPY"]
  api -- "sign-in" --> google["Google OAuth"]
  api -- "welcome email" --> smtp["Gmail SMTP"]
```

The decisions that shape it:

- **The schema belongs to SQL, not to the ORM.** Hibernate runs with `ddl-auto: none` and only maps the tables. The schema is plain SQL in `db/`, where every change is a reviewed file.
- **A modular API.** The API is a modular monolith: business modules under `module/` (`account`, `catalog`, `library`, `reading`, `review`, `discussion`, `passage`, `activity`, `notification`, `ingestion`) and technical libraries under `platform/` (`web`, `security`, `storage`, `mail`). A module is split by feature and reaches another through the named interfaces it declares, which Spring Modulith and ArchUnit verify at each test run. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) describes the modules and names the checks and rules that hold them.
- **One contract, two clients.** The API publishes an OpenAPI description of its controllers, committed as `apps/api/openapi.json`; the app generates its Retrofit client from it at every build, and the web site its TypeScript types. A change of an endpoint shows in the diff of the contract and fails the client that uses what changed.
- **Layered clients.** The Android app has an `app` shell, `feature` packages and shared `core` concerns, with `di` building the objects by hand; the web site has an `app` shell, `pages`, `features` grouped by the domains of the API, shared `modules`, and the layers below them. [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) describes both.
- **One token, two transports.** A single signed JWT authenticates both clients: an `Authorization: Bearer` header for the app, an httpOnly cookie for the web client. Renewal is sliding, so an active user is never signed out.
- **Two Docker modes.** Development mounts the sources and hot-reloads; production runs small multi-stage images (a JRE and a jar for the API, nginx and static files for the web client).
- **No port to open.** In production the Cloudflare tunnel is an outbound connection: the app reaches the API over HTTPS from anywhere, with no port forwarded and no public IP.

## Repository layout

| Directory | Content |
|---|---|
| `apps/mobile` | The Android app: Gradle project, detekt configuration in `config/detekt/`. |
| `apps/api` | The Spring Boot API: Gradle project, production and development Dockerfiles. |
| `apps/web` | The React web site: Vite project, its lint, test and build configuration, and its Playwright tests. |
| `db/init` | The SQL that creates the schema of a new database. |
| `db/migrations` | The dated, idempotent SQL changes for a database in service. |
| `db/backups` | Where `mise db:backup` writes; ignored by git. |
| `docs` | The guides listed under [Documentation](#documentation). |
| `tools/tasks` | The mise tasks: one script per command, in a folder per subject. |
| `tools/ci` | The commit checks and the linters of Kotlin, Java and Markdown. |
| `tools/weaver` | The checks that Weaver runs at the end of an agent's task. |
| `.weaver` | What Weaver enforces: guards, checks and review rules. |
| `.agents/skills` | Shared workflows for coding agents. |
| `.github` | The CI workflows and their setup actions, Dependabot, the pull request template and the code owners ([docs/CI.md](docs/CI.md)). |
| `.vscode` | Recommended extensions, tasks and the debugger launch configuration. |

At the root, `mise.toml` pins the tools and declares the tasks, `docker-compose.yml` and `docker-compose.dev.yml` describe the stack, `.env.example` is the template of its settings, and `AGENTS.md` holds the instructions for coding agents.

## Getting started

The repository pins its tools and declares its commands with [mise](https://mise.jdx.dev): one tool to install, and every command is listed by `mise tasks`. Docker runs the stack; the JDK, Node and the Android SDK are needed only to build the app or run the checks on the host, and `mise dev:setup` brings them.

```bash
# Once per machine: install mise (https://mise.jdx.dev/getting-started.html), then hook it into your shell.
curl https://mise.run | sh

git clone <repo-url> && cd Novel-Realm
mise trust            # allow the mise.toml of this repository
mise install          # the JDK 21 and Node that mise.toml pins
mise dev:setup        # recommends each step and asks first: .env, commit hooks, Android SDK, emulator
mise dev:doctor       # what this machine still lacks, and how to get it

mise stack:up         # database + API + web client, with hot reload, in the background
```

The API answers at http://localhost:8080 and the web client at http://localhost:5173. `curl -i http://localhost:8080/api/novels` answers `401 Unauthorized` once the API is up, since every route but sign-in needs a session; `mise stack:ps` shows the state of the containers and `mise stack:logs api` the logs of the API.

> [!IMPORTANT]
> The API does not start without `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in `.env`: `.env.example` says where to get them, and `mise dev:doctor` reports them missing. It needs `JWT_SECRET` too, which `mise dev:setup` generates.

Then run the app: `mise app:run`, described under [The Android app](#the-android-app).

## Development workflow

Every command is a mise task, written as one script under [tools/tasks/](tools/tasks/) in a folder per subject: `mise tasks` lists them with their description, and `mise <task> --help` gives the options of one. `mise stack:up` and `mise run stack:up` are the same command.

| Subject | Task | What it does |
|---|---|---|
| The stack | `mise stack:up` | Start the stack in development mode (hot reload, API debugger on port 5005), in the background. |
| | `mise stack:wait` | Wait until the API of the stack answers, after `mise stack:up`. |
| | `mise stack:down` | Stop and remove the containers; the database and the uploads are kept. |
| | `mise stack:logs` | Follow the logs of the stack, or of the services named (`postgres`, `api`, `web`, `cloudflared`); `--no-follow` prints them and stops. |
| | `mise stack:ps` | Show the state of the containers. |
| | `mise stack:restart-api` | Restart the API, which recompiles the code changed since it started. |
| | `mise stack:rebuild` | Rebuild the development images from scratch, without cache. |
| | `mise stack:prod` | Start the stack from its production images, in the background. |
| | `mise stack:clean` | Stop everything and delete the volumes, after asking: the database and the production uploads are erased; the development uploads in `apps/api/uploads/` are kept. |
| The tunnel | `mise stack:tunnel` | Start the production stack with the Cloudflare tunnel. |
| | `mise stack:tunnel-logs` | Follow the logs of the tunnel. |
| | `mise stack:tunnel-quick` | Open a throwaway public address to the API (`*.trycloudflare.com`) until Ctrl+C. |
| The database | `mise db:up` | Start PostgreSQL alone. |
| | `mise db:backup` | Back up the database and the uploaded files into `db/backups/`. |
| | `mise db:backups` | List the backups, the most recent first. |
| | `mise db:restore` | Restore a backup over the current database, after asking. |
| | `mise db:migrate` | Apply `db/migrations/` to the database, after a backup. |
| | `mise db:check-schema` | Check that `db/init/` and `db/migrations/` describe the same schema. |
| The API | `mise api:build` | Compile the API and its tests. |
| | `mise api:test` | Compile the API and run all its tests, the contract gate included (Docker must run). |
| | `mise api:openapi` | Rewrite `apps/api/openapi.json` from the controllers (Docker must run). |
| | `mise api:breaking` | List the breaking changes of `apps/api/openapi.json` since a commit (`--base`), with oasdiff. |
| | `mise api:debugger` | Wait until the API of the stack accepts a debugger on port 5005. |
| The Android app | `mise app:emulator` | Start the Android emulator and wait until it has booted. |
| | `mise app:run` | Install the debug app on the emulator or the phone plugged in, pointed at the local API, and launch it. |
| | `mise app:logs` | Follow the logs of the app (logcat). |
| | `mise app:lint` | Run detekt on the Kotlin of the app. |
| | `mise app:test` | Run the unit tests of the app, its Konsist gates and Android Lint. |
| The web site | `mise web:lint` | Type-check and lint the web site: ESLint and its rule tests, the ast-grep rules, the folder and naming checks of the change, import cycles, unused code. |
| | `mise web:test` | Run the unit tests of the web site with their coverage. |
| | `mise web:build` | Check the API types against the contract, build the web site and check its bundle budget. |
| | `mise web:format` | Format the web site with Prettier; `--check` only lists the files. |
| | `mise web:api-types` | Generate the TypeScript types of the API from the contract; `--check` only tells whether they are current. |
| | `mise web:e2e` | Run the Playwright tests of the web site against the running stack. |
| This machine | `mise dev:setup` | Set up this clone: each step is recommended, and asked for first. |
| | `mise dev:doctor` | Tell what this machine lacks to run the stack, the app and the checks. |
| | `mise dev:hooks` | Point git at the versioned commit hooks of this clone. |
| | `mise dev:free` | Free the memory the builds hold once they are done: the Gradle and Kotlin daemons, and the emulator with `--emulator`. |
| | `mise tools:test` | Run the tests of the repository tooling: Weaver checks, linters, commit checks, tasks. |
| The checks | `mise tools:lint` | Run the diff checks of Weaver on a range of commits (`--base`, `--head`), as CI does. |
| | `mise tools:commits` | Run the per-commit checks over every commit of a range, as CI does for a pull request. |
| | `mise tools:pr-description` | Fail when the description of a pull request, read from the standard input, mentions the agent that wrote it, as CI does. |
| | `mise lint:shell` | Lint the shell scripts a change touches with ShellCheck and shfmt (the `shell` check of Weaver). |
| | `mise format:shell` | Format the shell scripts with shfmt; `--check` only lists them. |
| | `mise format:spacing` | Add the blank lines between the steps of the Kotlin and Java code, as the `jvm-spacing` check asks. |
| | `mise lint:workflows` | Lint the GitHub Actions workflows with jactionlint and zizmor ([docs/CI.md](docs/CI.md)). |

In development the web client reloads by itself, and a change of the API applies with `mise stack:restart-api`. VS Code is set up in [.vscode/](.vscode/): it recommends its extensions on opening, and its tasks run the mise tasks above.

## The Android app

`mise app:run` starts the emulator when no device is connected (`mise dev:setup` creates the virtual device `NovelRealm`), or uses a phone plugged in over USB with debugging on. It runs `adb reverse tcp:8080 tcp:8080`, so that `localhost:8080` on the device is the API of the stack, then builds the debug app for `http://localhost:8080/`, installs it and launches it. `mise app:logs` follows its logs.

The address of the API is compiled into the app and comes from the first of:

1. the Gradle property `-Pnovelrealm.baseUrl=<url>`, which `mise app:run` passes (`mise app:run --api <url>` changes it);
2. `novelrealm.baseUrl` in `apps/mobile/local.properties`, which git ignores;
3. the production API, `https://novel-api.iap.software/`, behind the Cloudflare tunnel.

Production is the default so that an app installed on a phone works away from home; a development build has to say where its API is. [apps/mobile/README.md](apps/mobile/README.md) covers the structure and the checks of the app, and [docs/CONFIGURATION.md](docs/CONFIGURATION.md#the-android-app-build) the rest of its build: addresses for each kind of device, release signing.

## The web site

`mise stack:up` serves the web site at http://localhost:5173 with hot reload: the Vite dev server runs in the `web` container on the mounted sources and calls the API at http://localhost:8080 with the session cookie. Its checks and tests run on the host, from the `node_modules` that `npm install` writes in `apps/web`: a `web:` task stops and says so when they are missing. [apps/web/README.md](apps/web/README.md) covers its commands, its structure and its tests.

## The API

| Service | Address on the host | Address in the stack |
|---|---|---|
| API | `localhost:8080` | `api:8080` |
| API debugger (development only) | `127.0.0.1:5005` | |
| PostgreSQL | `localhost:5433` | `postgres:5432` |
| Web client | `localhost:5173` | `web:80` |

PostgreSQL is published on 5433 so that it does not clash with another PostgreSQL on the host. In development the API runs `./gradlew bootRun` on the mounted sources and opens a debugger port without waiting for it. In VS Code, the launch configuration "API: attach (stack)" starts the stack, waits with `mise api:debugger` until the debugger answers, and attaches; any IDE can attach to `localhost:5005` the same way.

`mise api:build` compiles the API and its tests on the host. The API reads its settings from `apps/api/src/main/resources/application.yml`, where each value comes from an environment variable with a default; [docs/CONFIGURATION.md](docs/CONFIGURATION.md) lists every one.

## Database and schema

There is no migration tool such as Flyway or Liquibase: the schema is plain SQL, in two paths that describe the same schema.

- **A new database** gets its schema from `db/init/01_init.sql`. PostgreSQL plays the files of `db/init/` once, when it creates an empty data volume, and never again.
- **A database in service** gets its changes from `db/migrations/`, one dated file per change. Every migration is idempotent, so `mise db:migrate` replays all of them, after a backup, and only the missing ones take effect.
- A structural change is therefore written twice, as a new migration and in `db/init/01_init.sql`, and `mise db:check-schema` checks that both paths build the same columns and indexes.
- A database in service has played `db/init/` and the migrations already applied: the guard `protected-files` of Weaver leaves them to the owner, and the reviewer rules `backend-sql-semantics` and `backend-migrations-idempotent` judge a new migration ([docs/CONFIGURATION.md](docs/CONFIGURATION.md#database-and-schema)).

Backups: `mise db:backup` writes a compressed dump of the database and an archive of the uploaded images into `db/backups/`; take one before a migration on data that matters. `mise db:backups` lists them and `mise db:restore <file>` restores one over the current database. To start again from an empty database, `mise stack:clean` deletes the volumes after asking, then `mise stack:up` creates the schema again.

## Production and the Cloudflare tunnel

A server runs the releases that the Release workflow publishes: the owner starts a release by hand on GitHub, which builds the signed APK and the images, publishes them as a GitHub release, and deploys them on the server through its self-hosted runner. `mise server:install <host>` sets a server up in one command, and a daily backup keeps its data. [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) covers releasing, setting up and moving a server, and going back to an earlier release.

`mise stack:prod` runs the same three services from their production images, built on the machine: the API as a jar on a JRE, the web client built and served by nginx, which also relays `/api/` and `/uploads/` to the API. On a server, set in `.env` before the first start:

- `DB_PASSWORD`, which PostgreSQL reads only when it creates its volume;
- `FRONTEND_URL`, the public address of the web client, used by the emails and the Google sign-in;
- `WEB_PUBLISH=80`, `API_PUBLISH=127.0.0.1:8080` and `DB_PUBLISH=127.0.0.1:5433`, so that only the web client is reachable from the network.

The Android app reaches the API from anywhere through a Cloudflare tunnel: the `cloudflared` container opens an outbound connection to Cloudflare, which serves `https://novel-api.iap.software` with its own certificate, so nothing is opened on the router. Create the tunnel in the Cloudflare dashboard (Zero Trust, Networks, Tunnels) with a public hostname pointing to `api:8080`, put its token in `CLOUDFLARE_TUNNEL_TOKEN` in `.env`, and start everything with `mise stack:tunnel`. `mise stack:tunnel-logs` shows `Registered tunnel connection` once it is connected. `mise stack:tunnel-quick` opens a throwaway address instead, with no account. [docs/CONFIGURATION.md](docs/CONFIGURATION.md#the-cloudflare-tunnel) gives the details.

## Working with agents and commits

Coding agents work here under [AGENTS.md](AGENTS.md), and [Weaver](.weaver/settings.json) supervises them through the hooks of Claude Code and Codex: it refuses some actions before they run, and runs the checks of the repository when a task ends. Shared workflows live in [.agents/skills/](.agents/skills/).

Every commit, by a person or for an agent, goes through the per-commit checks of `tools/ci/commits/commit-checks.sh`: `mise dev:hooks` installs them as git hooks, `mise tools:commits` runs them over a range as CI does for a pull request, and an agent's commit script previews its commits through them with `tools/ci/commits/commit-lib.sh`. The header of `commit-checks.sh` lists what they check: the form of the message, the size of a commit, a test with every fix, moves kept apart from changes, and the suppressions of the web site.

## Documentation

| Guide | What it covers |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | How the code is organised: the modules and libraries of the API, their dependencies and rules, the OpenAPI contract, the layers of the app and of the web site, and the checks that hold them. |
| [docs/CONFIGURATION.md](docs/CONFIGURATION.md) | The reference of the configuration: services, ports, Compose files, environment variables, volumes, Spring settings, the build of the app, the tunnel. |
| [docs/INGESTION.md](docs/INGESTION.md) | How novels are fetched from their source and kept up to date, and its admin endpoints. |
| [docs/DESIGN.md](docs/DESIGN.md) | The visual identity of the Android app: theme, accents, navigation, reader. |
| [docs/CI.md](docs/CI.md) | The GitHub Actions workflows: what runs on a pull request, the conventions of the workflows, what the owner sets on GitHub. |
| [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) | Releases and deployment: the Release workflow, the signed APK and the images, setting a server up, deploying, going back, backups, moving to a new server. |
| [apps/mobile/README.md](apps/mobile/README.md) | The Android app: running it, checking it, its structure. |
| [apps/web/README.md](apps/web/README.md) | The web site: running it, checking it, its structure and its tests. |
| [apps/web/ROADMAP.md](apps/web/ROADMAP.md) | Ideas for the web site, by theme and priority. |
| [tools/README.md](tools/README.md) | The tooling of the repository: tasks, commit checks, linters, Weaver checks. |
| [AGENTS.md](AGENTS.md) | The instructions for coding agents. |
| [docs/novel-realm-plan.excalidraw](docs/novel-realm-plan.excalidraw) | The original architecture and feature plan, to open with [Excalidraw](https://excalidraw.com). |

## Status

An active solo project, built to learn. Issues and suggestions are welcome; pull requests are not accepted for now.

## License

No open-source license has been chosen yet, so the default applies: all rights reserved. If that changes, a `LICENSE` file will be added here.
