# Run the ingestion

This guide shows you how to import one title from the source, start a full run, follow a run, and turn the nightly run on or off. The same steps work in the development stack and on the server; where they differ, the guide gives both. [Novel ingestion](../features/ingestion.md) explains what a run does, and [Configuration](../operations/configuration.md#ingestion-settings) lists its settings.

## Before you start

The ingestion endpoints and the admin page of the web site answer only to the accounts whose email `ADMIN_EMAILS` lists, so make yourself an administrator first:

1. Add your email to `ADMIN_EMAILS` in `.env`, comma-separated from the others. The list is compared without regard to case.
2. Recreate the API so that it reads the list: run `mise stack:up` again in the development stack, which `mise stack:restart-api` would not do, or deploy the running release again on the server, as [Rotate the secrets](rotate-the-secrets.md#before-you-start) shows.
3. Sign in to the web site with that account and open `/admin`, such as http://localhost:5173/admin in the development stack. You should see the ingestion page, with its import form, the launcher of a full run and the live state of the runs.

An account that is not listed gets `403` from the endpoints, and the web site does not show it the admin page.

## Import one title

On the admin page, enter the slug of the title and start the import. The slug is the last part of its address on the source: `https://chikari.moe/novels/<slug>/`. The API answers at once and queues the import, which then appears as the running import or in the queue. Titles marked NSFW are imported too, since the NSFW filter applies to discovery only.

From a terminal, sign in with an account that has a password to get a token, then call the endpoint with it. In the development stack the API answers on http://localhost:8080; on the server, use `http://127.0.0.1:8080` from the server itself:

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "admin@example.com", "password": "..."}'
# The answer holds a "token" field.

curl -i -X POST http://localhost:8080/api/admin/ingestion/novels/shadow-slave \
  -H 'Authorization: Bearer <token>'
```

The answer is `202 Accepted` with a body such as `{"accepted": true, "source": "chikari", "target": "shadow-slave", "message": "..."}`, or `503` when 50 tasks already wait in the queue.

## Start a full run

On the admin page, launch a full run, or call `POST /api/admin/ingestion/sync` with the token. A full run is discovery, which imports the titles the catalogue lacks up to the cap of a run, then maintenance, which fetches the new chapters of the titles already there. The API answers `202 Accepted`, or `503` when the queue is full, and the run is skipped when another one already holds the lock of the ingestion, so two runs never overlap.

## Follow a run

The admin page refreshes the state of the runs on its own. From a terminal, `GET /api/admin/ingestion/status` with the token returns the import running now, with its phase (`fetching-detail`, `listing-chapters`, `downloading`, `finishing`), the chapters done, the total and the chapters skipped, and the imports waiting in the queue. That progress lives in the memory of the API, so a restart forgets it, along with the imports that were waiting.

The counters of each run and import are in the logs of the API: `mise stack:logs api` in the development stack, or `docker compose -p novelrealm logs -f api` from `~/novelrealm` on the server.

## Turn the nightly run on or off

The nightly run starts at 03:00 when `INGESTION_ENABLED` is `true`. The base Compose file sets it to `false`, so a stack imports nothing on its own until you turn it on:

1. Set `INGESTION_ENABLED=true` in `.env` to turn the nightly run on, or `false` to pause it.
2. Recreate the API, as in [Before you start](#before-you-start).
3. Check the logs of the API the next night, or the admin page, for the counters of the run.

The admin endpoints work whatever the value. The other settings of a run, such as `INGESTION_DISCOVERY_CAP` or `INGESTION_CRON`, are not passed by the base Compose file: changing one means adding it to the `environment` of `api` in `docker-compose.yml`. On the server, that is a change of the repository that a release carries, since `tools/server/deploy.sh` refuses to deploy over a clone with local changes.

## Check the result

Once an import ends, the title appears in Explore in the app and in the catalogue of the web site, with its chapters, and each later maintenance adds the chapters the source publishes after it.
