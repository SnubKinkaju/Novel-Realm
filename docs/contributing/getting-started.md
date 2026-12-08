# Get started with Novel Realm

In this tutorial you take a fresh clone of Novel Realm to a running stack, import a novel from its source, read it in the Android app on an emulator and run the checks of the three applications. It takes about an hour, most of it spent in downloads and first builds. Every command runs from the root of the repository, and each step says what you should see before you go on.

## Before you start

You need a Linux or macOS machine with a few gigabytes of free disk space for the Docker images, the Android SDK and the emulator. Install the following first:

- git.
- [Docker](https://docs.docker.com/get-docker/) with Docker Compose, running.
- [mise](https://mise.jdx.dev), which installs every other tool the repository pins.
- On Linux, hardware virtualisation turned on and your user in the `kvm` group, so that the emulator starts; an Android phone with USB debugging on serves instead.

The API also needs the OAuth client of a Google Cloud project, an ID and a secret, because the web site offers Google sign-in and the API refuses to start without them. [Configuration](../operations/configuration.md) says how to create one. If you do not need Google sign-in yet, any two non-empty values let the API start, and only the Google sign-in of the web site fails.

## Get the code and the tools

1. Clone the repository and enter it:

   ```bash
   git clone https://github.com/SnubKinkaju/Novel-Realm.git
   cd Novel-Realm
   ```

2. Trust the configuration of mise and install the pinned tools, the JDK 21, Node 24 and the tools of the checks:

   ```bash
   mise trust && mise install
   ```

3. Set the clone up with `mise dev:setup` and answer yes to each step. It creates `.env` with a random `JWT_SECRET`, turns on the commit hooks, installs the Android SDK and creates the virtual device `NovelRealm`. It ends with a report that still lacks the Google client, which the next step fills.

4. Open `.env` in an editor. Fill `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET`, then uncomment `ADMIN_EMAILS` and set it to the email you will sign up with, such as `ADMIN_EMAILS=you@example.com`. That email makes your account an administrator, which the import of a novel needs.

5. Check the machine:

   ```bash
   mise dev:doctor
   ```

   Each line starts with `ok`, `MISSING` or `optional`, and the last two say how to get what they name. Fix every `MISSING` line and run the doctor again until none is left. An `optional` line names what only one part of the work needs: the one about `apps/web/node_modules` is settled in [Run the checks](#run-the-checks).

## Start the stack

1. Start the database, the API and the web site:

   ```bash
   mise stack:up
   ```

   The first start builds the images and takes a few minutes. The task returns once the containers run and prints their addresses: the web site at http://localhost:5173 and the API at http://localhost:8080.

2. Follow the log of the API with `mise stack:logs api`. It compiles the API, then logs `Started ApiApplication` once the API answers. Stop following with Ctrl+C.

3. Open http://localhost:5173/register in a browser and create an account with the email of `ADMIN_EMAILS`. The site then shows the sign-in form: sign in with **Se connecter**. The menu of your avatar should now offer **Admin**.

## Import a novel

The stack starts with an empty catalogue, and its nightly ingestion is off. You import one novel by hand from the admin page of the web site.

1. On [chikari.moe](https://chikari.moe), pick a short novel and note the end of its address, its slug: for `https://chikari.moe/novels/<slug>/`, the slug is `<slug>`.

2. Open http://localhost:5173/admin, type the slug in the field of the **Ingestion** section and choose **Importer**.

3. Watch the **Extraction en direct** panel. It shows the phase of the import and the chapters it has downloaded, then goes back to **AU REPOS** when the import ends. The ingestion waits between two chapters to spare the source, so a novel of a few hundred chapters takes several minutes.

4. Open **Explorer**. The novel you imported is in the catalogue: open it and read its first chapter in the browser.

## Run the app

1. Build the app, install it and launch it:

   ```bash
   mise app:run
   ```

   The task starts the emulator `NovelRealm` when no device is connected, points the device at the API of the stack, and builds the debug app. The first build takes several minutes. You should see the sign-in screen of Novel Realm on the emulator.

2. Sign in with the email and the password of your account and choose **Se connecter**. The app opens on the **Bibliothèque** tab.

3. Open the **Explorer** tab, find your novel, open it and choose a chapter. The reader shows its text, and the chapter you read appears under **Historique** in the **Récents** tab.

When something goes wrong, `mise app:logs` follows the logs of the app.

## Run the checks

Every change runs the checks of the parts it touches. Run the main check of each application once now, so that you know they pass on your machine before you change anything.

1. Run the tests of the API, which start their own PostgreSQL in Docker:

   ```bash
   mise api:test
   ```

2. Run the unit tests of the app, its architecture tests and Android Lint:

   ```bash
   mise app:test
   ```

3. Install the dependencies of the web site, which its checks run from:

   ```bash
   cd apps/web && npm install && cd ../..
   ```

4. Run the types, the linters and the structure checks of the web site:

   ```bash
   mise web:lint
   ```

Each command ends without an error. The table of [AGENTS.md](../../AGENTS.md) lists the other checks with their commands, and `mise tasks` lists every task of the repository.

## Stop what you started

The builds and the emulator hold several gigabytes of memory after they finish. Free them when you are done:

```bash
mise dev:free --emulator
mise stack:down
```

`mise dev:free --emulator` stops the Gradle and Kotlin daemons and the emulator. `mise stack:down` removes the containers and keeps the database and the uploads, so the novel you imported is still there at the next `mise stack:up`.

## Next steps

You have run every part of Novel Realm and its checks. [System overview](../architecture/overview.md) explains how the parts fit together, and the [Glossary](../architecture/glossary.md) maps the labels you saw in the app to the names of the code. Before your first change, read the architecture guide of the part you touch: [The API and its modules](../architecture/api.md), [The Android app](../architecture/mobile.md) or [The web site](../architecture/web.md). [Add an endpoint](add-an-endpoint.md) then carries a typical change through the API and both clients, and the [index of the documentation](../README.md) lists every other guide.
