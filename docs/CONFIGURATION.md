# Configuration

This is the reference of how the Novel Realm stack is configured: its services and ports, the two Compose files, every environment variable, the volumes, the Spring settings of the API and the build settings of the Android app and of the web site. The [README](../README.md) says how to start; this guide says what each setting does and, where it is not obvious, why.

## The stack at a glance

```mermaid
flowchart LR
  subgraph host["Host machine"]
    subgraph compose["Compose project novelrealm"]
      postgres[("postgres<br>PostgreSQL 16")]
      api["api<br>Spring Boot"]
      web["web<br>Vite (dev) or nginx (prod)"]
      tunnel["cloudflared<br>profile tunnel"]
    end
  end
  web -- "/api/ and /uploads/ (prod)" --> api
  api -- "postgres:5432" --> postgres
  tunnel -- "http://api:8080" --> api
  tunnel -- "outbound connection" --> cloudflare["Cloudflare"]
```

Inside the Compose network, services reach each other by their service name: the API reaches the database at `postgres:5432`, nginx and the tunnel reach the API at `api:8080`. The host reaches them through the published ports below.

## Services and ports

| Service | Container | Image | Host port (default) | Container port | Publication variable |
|---|---|---|---|---|---|
| `postgres` | `novelrealm-postgres` | `postgres:16` | `5433` | `5432` | `DB_PUBLISH` |
| `api` | `novelrealm-api` | built from `apps/api` | `8080` | `8080` | `API_PUBLISH` |
| `api`, debugger (development only) | `novelrealm-api` | | `127.0.0.1:5005` | `5005` | none |
| `web` | `novelrealm-web` | built from `apps/web` | `5173` | `80` | `WEB_PUBLISH` |
| `cloudflared` (profile `tunnel`) | `novelrealm-tunnel` | `cloudflare/cloudflared:latest` | none | none | none |

- PostgreSQL is published on 5433 rather than 5432, so that it does not clash with another PostgreSQL already running on the host.
- The web client listens on port 80 inside its container in both modes (the Vite dev server is started with `--port 80`), so the host port stays 5173 whatever the mode.
- The debugger port is bound to `127.0.0.1` only, since a debugger runs the code it is sent; the reviewer rule `stack-debugger-local-only` keeps it there.
- Each `*_PUBLISH` variable takes either a port or `address:port`. On a server, `127.0.0.1:8080` keeps the API reachable from the machine itself only, and `WEB_PUBLISH=80` serves the web client without a port in its address.

## Compose files

| File | Role |
|---|---|
| `docker-compose.yml` | The base, and the production mode on its own: images built by the multi-stage `Dockerfile` of each app, no source mounted. |
| `docker-compose.dev.yml` | The development override, applied on top of the base: the `Dockerfile.dev` of each app, the sources mounted as volumes, the API debugger and the Spring profile `dev`. |

The tasks always run Compose with the project name `novelrealm` and the repository root as project directory, so that containers and volumes do not take the name of the clone's folder. `mise stack:up`, `mise stack:down`, `mise stack:logs`, `mise stack:ps`, `mise stack:restart-api`, `mise stack:rebuild` and `mise stack:clean` use both files; `mise stack:prod`, the tunnel tasks and the database tasks use the base alone.

What the two modes build:

- **API, production** (`apps/api/Dockerfile`): a first stage with the JDK 21 resolves the dependencies (a layer cached as long as the build files do not change), copies the sources and runs `./gradlew bootJar`; the final stage holds only a JRE 21 and the jar.
- **API, development** (`apps/api/Dockerfile.dev`): a JDK 21 image that copies nothing. The override mounts `apps/api` on `/app` and runs `./gradlew bootRun --no-daemon -PdebugPort=5005`; `apps/api/build.gradle` turns `debugPort` into a JDWP agent that listens without waiting for a debugger. A code change applies with `mise stack:restart-api`, which recompiles on start.
- **Web, production** (`apps/web/Dockerfile`): a Node 22 stage runs `npm run build`, and nginx serves the result. `apps/web/nginx.conf` relays `/api/` and `/uploads/` to `api:8080`, so the browser calls its own origin and needs no CORS, and falls back to `index.html` for client-side routes.
- **Web, development** (`apps/web/Dockerfile.dev`): the Vite dev server with hot reload, the sources mounted on `/app`.

## Start order and healthchecks

- `postgres` has a healthcheck: `pg_isready -U novelrealm -d novelrealm` every 5 seconds, with a timeout of 5 seconds, 5 retries and a start period of 30 seconds.
- `api` waits for `postgres` to be healthy (`condition: service_healthy`), so that it never starts against a database that does not answer yet.
- `web` and `cloudflared` wait for `api` to be started, not healthy: the API has no healthcheck. nginx resolves the name `api` at each request (through the Docker resolver `127.0.0.11`) rather than at startup, so it starts even while the API is still booting.
- `cloudflared` restarts `unless-stopped`, so that the tunnel survives network cuts and reboots of the machine.

## Volumes

| Volume | Mounted at | Mode | What it keeps |
|---|---|---|---|
| `postgres_data` | `/var/lib/postgresql/data` in `postgres` | both | The database. |
| `./db/init` (bind) | `/docker-entrypoint-initdb.d` in `postgres` | both | The schema scripts, played once on an empty data volume. |
| `uploads_data` | `/app/uploads` in `api` | production | The uploaded avatars and banners, which must survive a redeploy that recreates the container. |
| `./apps/api/uploads` (bind) | `/app/uploads` in `api` | development | The same files, visible on the host to open or delete by hand; it replaces `uploads_data`. |
| `./apps/api` (bind) | `/app` in `api` | development | The API sources. |
| `gradle_cache` | `/root/.gradle` in `api` | development | The Gradle dependency cache, so that a restart does not download everything again. |
| anonymous | `/app/.gradle` and `/app/build` in `api` | development | A Gradle project cache and a build output of the container's own, so that the container (which writes as root) and the Gradle of the host do not fight over the same lock or files. |
| `./apps/web` (bind) | `/app` in `web` | development | The web sources, for hot reload. |
| anonymous | `/app/node_modules` in `web` | development | The `node_modules` of the image, not the host's. |

`mise stack:down` keeps the volumes; `mise stack:clean` deletes them after asking, which erases the database. `mise db:backup` saves both the database and the uploads into `db/backups/`, which git ignores.

## Environment variables

Compose reads `.env` at the repository root, which git ignores, and substitutes its values in the compose files. `.env.example` is the template: `mise dev:setup` copies it to `.env` with a random `JWT_SECRET`, and `mise dev:doctor` reports what is still missing.

> [!IMPORTANT]
> The compose file passes `JWT_SECRET`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` to the API as they are in `.env`. A value missing from `.env` reaches Spring as an empty string, which wins over the default of `application.yml`. That is why the API does not start in the stack without `JWT_SECRET` and the Google client.

### Set in `.env`

| Variable | Default | Read by | What it does |
|---|---|---|---|
| `JWT_SECRET` | none | API (`app.jwt.secret`) | Key that signs the session tokens (HMAC SHA-256), 32 bytes or more. Generate one with `openssl rand -base64 48`. Required. |
| `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | none | API (`spring.security.oauth2.client.registration.google`) | The OAuth client of the Google sign-in, created in the Google Cloud console with the scopes `email` and `profile`. Its authorised redirect URI is Spring's default, `<API address>/login/oauth2/code/google`. Required: the API stops at startup without them. |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | empty | API (`spring.mail`) | The SMTP account (Gmail, `smtp.gmail.com:587` with STARTTLS) that sends the welcome email on registration. Optional: when sending fails, the registration still succeeds. |
| `ADMIN_EMAILS` | empty | API (`app.admin-emails`) | Comma-separated emails allowed to use the ingestion endpoints and the admin page of the web client. Empty means nobody. See [INGESTION.md](INGESTION.md). |
| `INGESTION_ENABLED` | `false` in Compose, `true` in `application.yml` | API | Turns the nightly ingestion on or off. See [INGESTION.md](INGESTION.md). |
| `APP_MINIMUM_VERSION` | empty | API (`app.release.minimum-version`) | The oldest version of the app the server still serves, such as `1.3.0`: an older app asks its user to update before going on. Empty means every version, and the app only suggests the update. See [DEPLOYMENT.md](DEPLOYMENT.md#the-update-prompt-of-the-app). |
| `FIREBASE_CREDENTIALS_BASE64` | empty | API (`app.push.credentials-base64`) | The JSON key of the service account of the Firebase project, in base64 on one line, with which the API sends push notifications through FCM. Empty sends none, as in a development stack without it, and the bell works as before. The key comes from the Firebase console, under Project settings, Service accounts, Generate new private key; `base64 -w0 <key>.json` encodes it. |
| `KLIPY_API_KEY` | empty | API (`app.klipy.api-key`) | Key of the KLIPY API, which the API proxies to offer GIFs in comments, so the key never leaves the server. Empty turns the feature off, and the clients hide the GIF button. A free key comes from partner.klipy.com. |
| `FRONTEND_URL` | `http://localhost:5173` | API (`app.frontend-url`) | The public address of the web client, without a trailing slash: the links of the emails point to it, and the Google sign-in redirects to its `/profil` page. |
| `DB_PASSWORD` | `novelrealm` | `postgres` and API | Password of the database user `novelrealm`. PostgreSQL reads it only when it creates its data volume: changing it later takes an `ALTER USER novelrealm PASSWORD '...'` in psql. Set it before the first start on a server. |
| `DB_PUBLISH`, `API_PUBLISH`, `WEB_PUBLISH` | `5433`, `8080`, `5173` | Compose | Where the database, the API and the web client are published on the host. |
| `CLOUDFLARE_TUNNEL_TOKEN` | empty | `cloudflared` | Token of the Cloudflare tunnel; see [The Cloudflare tunnel](#the-cloudflare-tunnel). |

The recommended server values, commented out at the end of `.env.example`, are `WEB_PUBLISH=80`, `API_PUBLISH=127.0.0.1:8080` and `DB_PUBLISH=127.0.0.1:5433`: users reach the web client, which relays `/api/` internally, and the API and the database are reachable from the server itself only.

### Set by Compose or left to their defaults

| Variable | Default | What it does |
|---|---|---|
| `DB_HOST`, `DB_PORT`, `DB_USER` | `localhost`, `5433`, `novelrealm` | Where the API finds the database. Compose sets `postgres`, `5432` and `novelrealm`; the defaults serve an API run on the host against the published port. |
| `SPRING_PROFILES_ACTIVE` | none | Set to `dev` by the development override. The `dev` profile reads `application-dev.yml`, which serves the OpenAPI description of the API at `/v3/api-docs` and raises the sign-in limits per address. |
| `JWT_EXPIRATION_SECONDS` | `604800` | Compose passes the four `JWT_*` variables below from `.env` when they are set there, with these defaults otherwise. Lifetime of a session token: 7 days. Renewal is sliding: past half its life, a token is issued again on the next request, so this is 7 days of complete inactivity rather than the length of a session. |
| `JWT_COOKIE_NAME` | `access_token` | Name of the httpOnly cookie that carries the token for the web client. |
| `JWT_COOKIE_SECURE` | `true` in Compose, `false` in the development override and in `application.yml` | Marks the cookie `Secure`, sent over HTTPS only. A server's web client opened over plain `http://`, on the local network, needs `JWT_COOKIE_SECURE=false` in `.env` to sign in. |
| `JWT_COOKIE_SAMESITE` | `Lax` | `SameSite` attribute of the cookie. nginx serves the web client and relays its `/api/` on one origin, so `Lax` suits every stack. |
| `UPLOAD_DIR` | `uploads` | Folder of the uploaded files, relative to the working directory of the API (`/app` in the container). |
| `INGESTION_CRON`, `INGESTION_DELAY_MS`, `INGESTION_CATALOG_PAGE_SIZE`, `INGESTION_DISCOVERY_CAP`, `INGESTION_SKIP_NSFW`, `INGESTION_MAX_RETRIES`, `INGESTION_SOURCE_BASE_URL`, `INGESTION_SOURCE_USER_AGENT` | see [INGESTION.md](INGESTION.md#configuration) | The pace and the source of the ingestion. Compose does not pass them: to change one in the stack, add it to the `environment` of `api`. |
| `VITE_USE_POLLING` | `true` in development | Makes Vite poll the files, since file events do not always cross a Docker bind mount. |
| `VITE_API_URL` | `http://localhost:8080` in `apps/web/.env.development`, empty in `apps/web/.env.production` | Base address of the API for the web client. Empty in production, so that the bundle calls `/api/` on its own origin and nginx relays it: the same bundle works from any address. |

### Read by the tasks

| Variable | Default | What it does |
|---|---|---|
| `BACKUP_DIR` | `db/backups` | Where `mise db:backup` writes and `mise db:backups` lists. |
| `DEBUG_PORT` | `5005` | The port `mise api:debugger` waits on. |
| `ANDROID_HOME` | `~/Android/Sdk` on Linux, `~/Library/Android/sdk` on macOS | The Android SDK of the app tasks and of `mise dev:setup`. |
| `AVD` | `NovelRealm` | The virtual device that `mise app:emulator` starts and `mise dev:setup` creates. |

## The API configuration

`apps/api/src/main/resources/application.yml` is the configuration of the API. `application-dev.yml` adds the settings of the `dev` profile, which the development stack runs: it turns on `/v3/api-docs` and raises the sign-in limits per address. `apps/api/src/main/resources/META-INF/additional-spring-configuration-metadata.json` describes the custom `app.*` and `novelrealm.*` properties for the IDE.

- **`spring.jpa.hibernate.ddl-auto: none`.** Hibernate creates and alters no table: the schema is the SQL of `db/`, where every change is a reviewed file; see [Database and schema](#database-and-schema). The reviewer rule `backend-sql-reviewed` holds this setting and the next.
- **`spring.jpa.open-in-view: false`.** No database session stays open while the response is written: the services load what a response needs inside their transactions, and a lazy relation touched outside one fails loudly instead of firing hidden queries.
- **SQL logging.** `hibernate.format_sql` is on and `org.hibernate.SQL` logs at `debug`: every statement appears, formatted, in the API logs.
- **Uploads.** Multipart requests are capped at 5 MB per file and 6 MB per request; the API then applies its own limits, 2 MB for an avatar and 4 MB for a banner. The files are served publicly under `/uploads/**`, cached one hour; their names contain a UUID, so they cannot be guessed.
- **Sign-in limits** (`app.auth.throttle`). The sign-in, the registration and the check of the current password on a password change are limited per email, per client address or per account, within a window opened by the first attempt; over a limit the API answers `429` with `Retry-After`. The client address is the `CF-Connecting-IP` header that Cloudflare writes, and the socket address without it. `application-dev.yml` raises the limits per address for the web e2e specs, and the tests raise them all.
- **Security.** `/api/auth/**`, the OAuth endpoints (`/oauth2/**`, `/login/**`), `/uploads/**` and, where it is served, `/v3/api-docs/**` are public; everything else needs a session token. A request under `/api/` without one gets a plain `401` instead of a redirect to Google. The token is read from the `Authorization: Bearer` header first (the Android app), then from the cookie (the web client); a renewed token comes back as a refreshed cookie for the web client and in the `X-Refreshed-Token` header for the app. A token whose account is gone, or issued before the last password change of its account (`users.sessions_valid_from`), is refused: a password change signs the other devices out and hands the caller a new token. CSRF protection is off; the `SameSite` attribute of the cookie is what limits cross-site requests. A server session exists only for the round trip of the Google sign-in.
- **CORS.** `/api/**` accepts the origin `http://localhost:5173` with credentials: the web client in development, which calls the API on port 8080 directly. In production nginx serves both from one origin, and the Android app is not subject to CORS.
- **`server.forward-headers-strategy: framework`.** Behind the tunnel or nginx, requests reach Spring at its internal address `http://api:8080`. This setting trusts the `X-Forwarded-*` headers of the proxy and rebuilds the public address, without which the Google sign-in fails with `redirect_uri_mismatch`.
- **Scheduling.** `ApiApplication` enables `@Scheduled` for every module: the heartbeat of the streams, the purges of orphan media and stale push devices, and the nightly ingestion share the scheduler of `spring.task.scheduling`, whose `pool.size` is `2` so that one slow job never holds back the heartbeat. The ingestion enables `@Async` for its own single-thread executor, and its nightly run only hands the work to that executor.
- **The OpenAPI description** (`springdoc`). `springdoc.api-docs.enabled` is `false` in `application.yml`, so production serves no description of its API; `application-dev.yml` and the test configuration (`src/test/resources/application.properties`) turn it on. The other settings keep the committed `apps/api/openapi.json` stable: OpenAPI 3.0, keys sorted and pretty-printed, the records of query parameters flattened into parameters, `application/json` as the default media type. There is no Swagger UI.
- **Port.** `server.port: 8080`.
- **The KLIPY address** (`app.klipy.base-url`, `https://api.klipy.com/api/v1`) and the SMTP server are fixed in the file, not variables.

## Database and schema

- `db/init/01_init.sql` creates the whole schema. PostgreSQL plays the files of `db/init/` once, in alphabetical order, when it creates an empty data volume; it never plays them again on an existing database.
- `db/migrations/` holds the changes for a database already in service, one dated file each. The migrations are idempotent (`IF NOT EXISTS`, or a `WHERE` that matches only the old data), so `mise db:migrate` plays all of them every time, after a backup, and only the missing ones take effect.
- A structural change therefore appears twice: as a new migration, and in `db/init/01_init.sql`. `mise db:check-schema` builds a throwaway database from each path and compares their columns and indexes through `db/schema_snapshot.sql`.
- A database in service has played `db/init/` and the migrations already applied, so a migration once written is never edited: the check `change-scan` refuses a change to a migration that existed before the task and lists every change of the schema for the owner, who plays it with `mise db:migrate`. The reviewer rules `backend-sql-semantics` and `backend-migrations-idempotent` judge a new migration.

## The Android app build

`apps/mobile/app/build.gradle.kts` reads machine settings from `apps/mobile/local.properties`, which git ignores; `mise dev:setup` writes its `sdk.dir`.

The address of the API is compiled into the app as `BuildConfig.BASE_URL`. It comes from the first of:

1. the Gradle property `-Pnovelrealm.baseUrl=<url>`, which describes one build; `mise app:run` passes it;
2. `novelrealm.baseUrl` in `local.properties`, which describes a habit of the machine;
3. the default, `https://novel-api.iap.software/`, the production API behind the Cloudflare tunnel.

The flag wins over the file so that a forgotten local address never ships in a release build. The default is production because an installed app leaves the home network: a local address there would give an app that connects to nothing. The build refuses an address without `http://` or `https://`, and adds the trailing slash Retrofit requires. Common addresses in development:

| Device | Address |
|---|---|
| Emulator or phone over USB, with `adb reverse tcp:8080 tcp:8080` (what `mise app:run` does) | `http://localhost:8080/` |
| Emulator without `adb reverse` | `http://10.0.2.2:8080/` |
| Phone on the same Wi-Fi | `http://<LAN address of the host>:8080/`, with the host's firewall open |

Those addresses are plain HTTP, which the manifest allows (`usesCleartextTraffic`); production is HTTPS, with the certificate of Cloudflare.

The rest of the build:

- `compileSdk` 36.1, `targetSdk` 36, `minSdk` 26 (Android 8.0), Java 11 bytecode; `mise dev:setup` installs the matching SDK packages.
- The release build runs R8 (`isMinifyEnabled` and `isShrinkResources`).
- Release signing reads `novelrealm.storeFile` (relative to `apps/mobile`, or absolute), `novelrealm.storePassword`, `novelrealm.keyAlias` and `novelrealm.keyPassword` from `local.properties`, else the variables `NOVELREALM_STORE_FILE`, `NOVELREALM_STORE_PASSWORD`, `NOVELREALM_KEY_ALIAS` and `NOVELREALM_KEY_PASSWORD`, which the Release workflow sets. `mise release:setup` creates the key and writes the four lines. Without them the release build is signed with the debug key and Gradle warns: good to measure a release on your own phone, never to distribute, and `mise app:release` refuses such an APK. Keep the release key safe: Android installs an update only when it carries the signature of the installed version.
- The version comes from `-Pnovelrealm.version=1.3.0`, which `mise app:release` passes: `versionName` is the version, and `versionCode` follows from it (1.3.0 gives 10300), because Android installs an update only over a lower `versionCode`. Without the property, the build is a development build, `dev`. [DEPLOYMENT.md](DEPLOYMENT.md) describes the releases.
- Push notifications need the four values of the Firebase project, written as defaults in `app/build.gradle.kts` and public by nature, since every APK carries them. `novelrealm.firebase.projectId`, `novelrealm.firebase.applicationId`, `novelrealm.firebase.apiKey` and `novelrealm.firebase.senderId` in `local.properties` override them, for a build against another Firebase project. A build where one of them is blank has no push, and works otherwise. The API rings the phones only with the key of the same project, `FIREBASE_CREDENTIALS_BASE64`.
- The client of the API is generated before every compilation by the task `generateApiClient` (the openapi-generator plugin) from `apps/api/openapi.json`, into `app/build/generated`; it is never committed, and detekt and Android Lint leave it out. A change of the contract therefore needs no step in the app: the next build uses it.
- detekt reads `apps/mobile/config/detekt/detekt.yml` on top of its defaults, with the Compose rules, and `apps/mobile/config/detekt/baseline.xml`; the check `mobile-detekt` runs it.

## The web site build

The configuration of `apps/web` sits at the root of the folder, one file per tool:

| File | What it sets |
|---|---|
| `vite.config.ts` | The React and Tailwind plugins, the alias `@` for `src/`, a dev server that listens on every interface and polls the files when `VITE_USE_POLLING` is set. |
| `.env.development`, `.env.production` | `VITE_API_URL`, compiled into the bundle: the API on port 8080 in development, empty in production so that the bundle calls its own origin. |
| `tsconfig.json`, `tsconfig.app.json`, `tsconfig.node.json`, `tsconfig.test.json` | The TypeScript projects of the sources, the tool configurations and the tests, all strict. |
| `eslint.config.js`, `eslint/` | ESLint and the local plugin of the site. |
| `ast-grep/` | The ast-grep rules and their tests. |
| `.prettierrc`, `.prettierignore` | Prettier, which the check `web-format` applies (rule `web-prettier-formats`). |
| `vitest.config.ts` | The unit tests in jsdom, from `__tests__/unit/`, and the coverage floor of the whole suite. |
| `playwright.config.ts` | The end-to-end tests of `__tests__/e2e/`, one worker, against http://localhost:5173 or `E2E_BASE_URL`. |
| `knip.jsonc`, `.dependency-cruiser.cjs`, `.jscpd.json` | Unused code, import cycles, duplicated code. |
| `bundle-budget.json` | The gzipped ceilings of the bundle that `scripts/check-bundle-budget.mjs` checks after a build. |
| `components.json` | Where the shadcn CLI writes its primitives, `src/components/primitives/`. |
| `scripts/generate-api-types.mjs` | Writes `src/lib/api/schema.d.ts` from `../api/openapi.json`, or checks it with `--check`. |

## The Cloudflare tunnel

The `cloudflared` service opens an outbound connection to Cloudflare and keeps it open; public traffic comes back down through it. Nothing is opened on the router, no public IP is needed, and Cloudflare provides the HTTPS certificate. The Android app reaches `https://novel-api.iap.software/api/...` from anywhere.

- The service sits in the Compose profile `tunnel`, so `mise stack:prod` ignores it; `mise stack:tunnel` starts the production stack with it.
- Its token goes in `CLOUDFLARE_TUNNEL_TOKEN` in `.env`: it carries the identity and the keys of the tunnel, so it is a secret. Create it in the Cloudflare dashboard, under Zero Trust, Networks, Tunnels, with a public hostname of type HTTP pointing to `api:8080`, the service name on the Compose network. Where the tunnel sends traffic is set in that dashboard, not in the compose file.
- The compose file gives the token an empty default rather than requiring it, because Compose substitutes variables before it filters profiles: a required token would make `mise stack:prod` fail too. `mise stack:tunnel` checks it instead.
- `--no-autoupdate`: the image is updated by pulling a new one, not silently.
- A running container does not mean a connected tunnel, since it also runs with an invalid token: `mise stack:tunnel-logs` shows `Registered tunnel connection` once it is connected.
- With the tunnel, keep `API_PUBLISH=127.0.0.1:8080`: the tunnel reaches the API on the Compose network, so Cloudflare becomes the only way in.
- `mise stack:tunnel-quick` opens a throwaway `*.trycloudflare.com` address to the API until Ctrl+C, with no token and no account: the address changes every time.

## Tooling

`mise.toml` pins the JDK (Temurin 21) and Node 24 that run the builds and the checks on the host, the tools of the checks (oasdiff for the breaking changes of the contract, ShellCheck, shfmt and bats for the shell scripts, jactionlint and zizmor for the workflows), and declares `tools/tasks/` as the folder of the tasks. VS Code is configured in `.vscode/`: recommended extensions, tasks that run the mise tasks, and the launch configuration "API: attach (stack)", which starts the stack, waits for the debugger with `mise api:debugger` and attaches to port 5005.

## Known pitfalls

- **The API and the stack cannot both run on the host.** An API started on the host with `./gradlew bootRun` and the stack both want port 8080; stop one before starting the other.
- **False errors in the IDE.** Red "package does not exist" errors in VS Code came from several Java language servers installed together, which do not read the Gradle classpath. `.vscode/extensions.json` recommends the Java extension pack and the Kotlin extension of JetBrains, and marks the older Kotlin extensions as unwanted; when such errors appear, check that no other Java language server is installed before suspecting Gradle.
- **WSL2.** The Vite dev server listens on every interface (`--host`), without which a browser on Windows cannot reach it.
