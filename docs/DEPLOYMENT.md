# Releases and deployment

A release of Novel Realm is a version number for the three applications at once. The owner starts it by hand on GitHub. The Release workflow then builds the signed APK of the app and the images of the API and the web site, and publishes them as a GitHub release. The self-hosted runner of the server then deploys that release. Everything a server needs is set up by one command, so a new server is up in minutes, and a backup moves the data across.

```mermaid
flowchart LR
  owner[Owner: Run workflow] --> version[Next version and notes]
  version --> apk[Signed APK]
  version --> images[API and web images on GHCR]
  apk --> release[Tag and GitHub release]
  images --> release
  release --> deploy[Deploy on the server]
  deploy --> backup[Backup]
  backup --> migrate[Migrations]
  migrate --> start[New images]
  start --> probe{Site and API answer?}
  probe -->|no| rollback[Previous release started again]
```

## What a release does

The workflow is [.github/workflows/release.yml](../.github/workflows/release.yml); each of its steps is a mise task or a script of the repository, which runs the same way by hand.

1. `mise release:next` computes the version from the Conventional Commits since the last tag `vX.Y.Z`. A breaking change (`feat!:`) bumps the major, a `feat` the minor, and anything else the patch. The owner can force the bump when starting the workflow. The notes list the breaking changes, features, fixes and performance changes. The first release follows 1.2.0, the last APK distributed by hand.
2. `mise app:release <version>` builds the APK, signed with the release key held in the secrets of the repository, as `novel-realm-<version>.apk` with its SHA-256. The version reaches Gradle as a property: `versionName` is the version, and `versionCode` follows from it (1.3.0 gives 10300), so each release installs over the previous one. A build without the property is a development build, `dev`.
3. The images of the API and the web site are pushed to GHCR as `ghcr.io/snubkinkaju/novel-realm-api` and `novel-realm-web`, tagged with the version and `latest`. They are built without the layer cache of CI.
4. Once the APK and both images exist, the tag and the GitHub release are created at the commit they were built from, with the notes, the APK and its checksum.
5. [.github/workflows/deploy.yml](../.github/workflows/deploy.yml) runs on the runner of the server, labelled `novelrealm`. It calls [tools/server/deploy.sh](../tools/server/deploy.sh), which takes these steps:
   - backs up the database and the uploads;
   - pulls the images;
   - moves the clone of the server to the tag;
   - runs the migrations of `db/migrations`;
   - starts the stack over [docker-compose.release.yml](../docker-compose.release.yml), which uses the images of the release and restarts every service after a reboot;
   - waits until the site answers and relays the API.

   When the new release does not answer within three minutes, it starts the previous release again and the job fails.

Nothing is committed: the version lives in the tag alone. The reviewer rule `workflows-no-bot-commits` lets `release.yml` alone publish.

## Setting it up once

### On GitHub

Log `gh` in with the account that owns the repository, then run `mise release:setup` from a clone. It does four things:

- It creates the release key of the app in `~/.config/novelrealm/`, with random passwords that are never printed.
- It points `apps/mobile/local.properties` at that key, so that a release built on this machine is signed like the workflow's.
- It sends the four secrets `NOVELREALM_STORE_BASE64`, `NOVELREALM_STORE_PASSWORD`, `NOVELREALM_KEY_ALIAS` and `NOVELREALM_KEY_PASSWORD`.
- It sets Actions so that the token of the workflows is read-only by default, and so that every pull request from outside the repository waits for approval before a workflow runs.

Run it again at will: it keeps the key it finds.

> [!CAUTION]
> Back up `~/.config/novelrealm/` outside the machine, in a password manager for instance. Android installs an update only when it carries the signature of the installed app: without this key, no release ever installs over the app again, and every user has to uninstall it.

### On a server

The server needs:

- Docker Engine with the Compose plugin, git, curl, openssl and cron;
- a user in the `docker` group, who can run `sudo` without a password, which the service of the runner needs;
- an SSH host for it in `~/.ssh/config`.

From a clone on the owner's machine, with `gh` logged in as the owner, run `mise server:install <host>`. Over SSH, it clones the repository into `~/novelrealm` (or `--dir`), then runs [tools/server/setup.sh](../tools/server/setup.sh) there:

- It writes the `.env` of the stack. With `--env-from <file>`, it copies that file, the `.env` of a former server or clone, from the server. Otherwise it starts from `.env.example`, with a random `JWT_SECRET` and `DB_PASSWORD`, the site on port 80, and the API and the database reachable from the server alone. Later runs keep the `.env` and add the keys of `.env.example` it lacks.
- It registers the self-hosted runner in `~/actions-runner-novelrealm`, with a token that `gh` fetches and that reaches the server through the standard input of SSH. It installs the runner as a service, and tells it where the deployment lies.
- It schedules the daily backup.

Run it again after a change of the setup: each step keeps what is already there. On a new server, fill in `CLOUDFLARE_TUNNEL_TOKEN`, `FRONTEND_URL` and the mail in its `.env` ([CONFIGURATION.md](CONFIGURATION.md) describes each variable). The tunnel starts with the stack when its token is set.

> [!WARNING]
> The runner runs as a user of the `docker` group, which amounts to root on the server, and the repository is public. A workflow of a pull request from a fork could target the runner, which is why `mise release:setup` makes every outside pull request wait for approval: never approve the run of a pull request whose `.github/` you have not read.

## Releasing

On GitHub, open Actions, then Release, then Run workflow on `main`, and pick the bump; `auto` reads the commits. The summary of the first job shows the version and the notes. The release appears under Releases once the APK and the images are built, then the Deploy job runs on the server.

Users install the APK of the release. The APKs distributed before the Release workflow were signed with the debug key. Android refuses an update signed with another key, so the first release asks each user to uninstall the old app once. Their library and progress live on the server; only the settings of the device are lost.

## The update prompt of the app

When the app starts, it asks the API which release the server runs, through `GET /api/releases/latest`. The endpoint is open without a session, so an app too old to sign in still learns that it has to update. The server knows its version from its deployment: `docker-compose.release.yml` passes `NOVELREALM_VERSION` to the API. The APK of that version is attached to the GitHub release of the same tag, which the Release workflow publishes before it deploys. A development stack has no version and advertises no release, and a development build of the app, `dev`, never asks.

When the release is newer than the app, a dialog offers it. Each choice does the following:

- "Nouveautés" opens the page of the release;
- "Plus tard" hides this release until the next one;
- "Mettre à jour" downloads the APK from GitHub into the cache of the app, without the session token, then hands it to the installer of Android.

The first time, Android asks the user to allow the app to install apps. The installer then checks that the APK carries the signature of the installed app.

Set `APP_MINIMUM_VERSION` in the `.env` of the server, such as `1.4.0`, when a release breaks the older apps. An older app then shows a dialog it cannot put off. Then deploy again for the API to read it.

## Deploying again or going back

Open Actions, then Deploy, then Run workflow, with the tag of the release, such as `v1.2.0`. This deploys a release again, or an earlier one to go back. On the server, `bash ~/novelrealm/tools/server/deploy.sh v1.2.0` does the same, and `~/novelrealm/.deployed` names the deployed release.

Going back does not undo the migrations. To restore the data of a backup taken before a deployment, run these from `~/novelrealm` on the server:

- `bash tools/tasks/db/restore db/backups/novelrealm_<stamp>.dump` overwrites the database, after asking to type `restore`.
- `docker compose -p novelrealm exec -T api tar -xzf - -C /app < db/backups/uploads_<stamp>.tar.gz` puts the uploads back.

## Backups

Cron runs [tools/server/backup.sh](../tools/server/backup.sh) every day at 03:17. It backs up the database and the uploads into `~/novelrealm/db/backups/`, like `mise db:backup`, and removes the backups older than 14 days, or `BACKUP_KEEP_DAYS`. Its output goes to `db/backups/backup.log`. Every deployment takes a backup first as well. Copy a backup off the server from time to time: a disk that dies takes its backups with it.

## Moving to a new server

1. On the old server, take a last backup (`bash ~/novelrealm/tools/server/backup.sh`), then stop the stack (`docker compose -p novelrealm down` in `~/novelrealm`): both servers would otherwise serve the same tunnel.
2. Remove the runner of the old server, which would otherwise take deployments too. In its `~/actions-runner-novelrealm`, run `sudo ./svc.sh uninstall`, then `./config.sh remove --token <token>`, with the removal token of Settings, Actions, Runners.
3. Copy the `.env` of the old server to the new one, then run `mise server:install <new-host> --env-from <path of that .env on the new host>` from the owner's machine.
4. Copy the latest `novelrealm_*.dump` and `uploads_*.tar.gz` into `~/novelrealm/db/backups/` of the new server.
5. Deploy the current release there (Deploy workflow, or `deploy.sh`), then restore the database and the uploads as above.
