# Novel ingestion

Novel Realm fills its catalogue from [chikari.moe](https://chikari.moe), through the public JSON API of that site. The ingestion runs inside the API, as a scheduled job and as admin endpoints: there is no separate worker, no scraper and no extra dependency. This guide describes how it works today and why it is built this way.

> [!NOTE]
> Novel Realm ships no content of its own. The ingestion mirrors a third-party source that the operator chooses to connect: respect its terms and the rights of authors, as the [README](../README.md#disclaimer) says.

## In short

- A scheduled run, at 03:00 every day by default, first discovers titles that the database does not have yet, then updates the chapters of the titles it already has.
- An admin can import one title at once, follow the import live, or start a full run by hand, through three endpoints under `/api/admin/ingestion`. The admin page of the web client calls them.
- Every step is idempotent: running it again creates no duplicate, and a run interrupted halfway is picked up by the next one.
- A source that fails never brings the API down: the failure is logged, and the next run tries again.

> [!IMPORTANT]
> In the Docker stack the scheduled run is off: `docker-compose.yml` passes `INGESTION_ENABLED=false` unless `.env` says otherwise. The admin endpoints work either way. An API started outside Docker uses the default of `application.yml`, which is `true`.

## The source

chikari.moe is a SvelteKit site with a JSON API. It hosts both webtoons (`/api/series/*`, images) and light novels in text (`/api/novels/*`). Novel Realm is a reader of text novels, so it reads the `/api/novels/*` family only.

| Need | Request | What the ingestion reads |
|---|---|---|
| The catalogue | `GET /api/novels?offset=N&limit=N&sort=added` | `items[]` (id, slug, title, status, cover, NSFW flag, chapter count, last chapter date), `total` |
| One novel | `GET /api/novels/<slug>` | stable numeric `id`, title, description, cover, status, `is_nsfw`, `chapter_count`, `latest_number`, `last_chapter_at`, `genres[]`, `authors[]` with their role |
| Its chapters | `GET /api/novels/<slug>/chapters?offset=N&limit=100` | `items[]` with `number` and `title`, `total` |
| One chapter | `GET /api/novels/<slug>/chapters/<number>/read` | `body` (the text), `title`, `locked` |

The facts of this API that shape the design:

- A novel has a stable numeric `id` and a `slug`: together with the name of the source they make a clean upsert key.
- The detail of a novel carries three freshness signals, `chapter_count`, `latest_number` and `last_chapter_at`. When none of them moved, nothing changed, and the ingestion can tell so without fetching a single chapter.
- Some chapters are `locked` (premium or time-limited): their body is withheld.
- Chapter numbers come as floats. In practice they are integers, with rare exceptions such as `1.5`.
- It is someone else's site. The ingestion waits between chapters, sends a browser User-Agent (bot user agents were blocked by the previous source) and backs off on errors.

## How a run works

```mermaid
flowchart TD
  trigger["Cron (03:00) or POST /api/admin/ingestion/sync"] --> lock{"Advisory lock free?"}
  lock -- no --> skip["Run skipped, logged"]
  lock -- yes --> discover["Discovery: import unknown titles, up to discovery-cap"]
  discover --> maintain["Maintenance: for each stored title, compare the freshness signals"]
  maintain -- unchanged --> touch["Record the sync date only"]
  maintain -- changed --> pull["Fetch the chapters above the highest stored number"]
  admin["POST /api/admin/ingestion/novels/{slug}"] --> queue["Single-thread ingestion queue"]
  queue --> import["Import one title: every missing chapter"]
  discover --> import
```

### Discovery

Discovery walks the catalogue sorted by `added` (most recently added first), page after page of `catalog-page-size` titles. It skips the titles marked NSFW when `skip-nsfw` is on, skips the titles already stored (matched by source and source id), and imports the others until it has added `discovery-cap` titles in this run. If the catalogue does not answer, discovery stops for this run.

There is no cursor to keep between runs: since the titles already stored are skipped, each run reaches further into the catalogue than the previous one. A fresh database is therefore filled in waves, `discovery-cap` titles a night, until the whole catalogue is mirrored; after that, each run only picks up the titles added to the source since the last one.

`discovery-cap` is the throughput of the mirror. A high value catches up faster but crawls the source harder and grows the database faster: a full mirror of the text catalogue weighs several gigabytes of text.

### Importing one title

An import, whether it comes from discovery or from the admin endpoint, does the following:

1. It fetches the detail of the novel, and upserts it. An existing novel with the same source and source id is updated. Otherwise, an older novel with the same slug and no source at all (one stored before this ingestion existed) is adopted: it receives the source identity, and its chapters are completed. Otherwise a new novel is created, under the source slug, or under the slug suffixed with `-chikari` (then `-chikari-2` and so on) when another title already holds it, since the slug is unique and appears in the reader's URLs.
2. On creation it links the genres, reusing a genre of the same name or creating it. The author is the first one whose role is `author`, else the first one listed, else `Inconnu`, since the column is mandatory. A status with a word that starts with `complet` or `finish`, or the word `end` or `ended`, becomes `COMPLETED`; any other, such as `suspended`, becomes `ONGOING`.
3. It records the three freshness signals right away, so that an import interrupted later still leaves consistent signals behind.
4. It lists the chapters by pages of 100 and, for each chapter not stored yet, fetches its body and saves it. A locked or empty chapter is not saved, so a later import tries it again. A chapter whose number is not an integer is skipped and logged, because `chapters.chapter_number` is an integer referenced by the reader, the progress and a unique constraint. A chapter without a title is stored with a blank title, which each client names by its number in its own language. The ingestion waits `delay-ms` after each chapter.
5. At the end it records the signals again and the date of the sync, announces the chapters it stored (see [New chapters reach the readers](#new-chapters-reach-the-readers)), and logs its counters: chapters added, locked or empty, decimal, and failed.

Each chapter is saved in its own transaction, on purpose. A crash at chapter 1800 of 3000 leaves 1799 chapters stored, and the next import resumes from there; a single transaction around thousands of chapters would hold a long write and lose everything at the first error.

### Maintenance

For each stored novel of the source, maintenance fetches the detail once. When the three freshness signals are unchanged, it records the date of the check and moves on, without a single chapter request. Otherwise it fetches the chapters whose number is above the highest number stored, then refreshes the fields of the novel (title, author, description, cover, status, NSFW flag) and its signals, and announces the chapters it stored. Genres are left as they are.

Each novel is handled in its own error boundary: a title that fails is logged and counted, and the run goes on with the next one.

> [!NOTE]
> Maintenance only looks above the highest stored chapter. A chapter that was locked below that number is retried by an import of the title, from the admin endpoint, which checks every missing chapter.

### New chapters reach the readers

Once an import or a maintenance is done with a novel, it hands the numbers of the chapters it stored to the catalogue, which publishes one `ChaptersAddedEvent` for the novel when it held chapters before the run: the first import of a novel announces nothing. The notifications then write one `NEW_CHAPTER` line for each reader whose library entry is `READING` or `PLAN_TO_READ`, which counts the chapters of the run and opens the first of them, and ring their devices at normal priority. An announcement that fails is logged, and fails neither the novel nor the run: the chapters stay stored. Chapters stored by a run that was cut short before the end of the novel are not announced.

## Robustness

- Requests to the source have a connect timeout of 5 seconds and a read timeout of 15 seconds.
- A response 429 or 5xx, or a network error, is retried up to `max-retries` times, after 1, 2, 4 seconds and so on, capped at 10 seconds. Beyond that the source is reported unavailable for that request, and only that title or chapter is given up for this run.
- The scheduled run is handed to the ingestion thread, so that the scheduler of the API stays free for the heartbeat of the streams and the other jobs during the hours of a run. It is wrapped in a last error boundary, so that no exception ever escapes from it.
- The scheduled run and the manual full run take a PostgreSQL advisory lock (`pg_try_advisory_lock`) on a dedicated connection. When the lock is held, by another instance of the API or by a run already going, the new run is skipped, not queued. This needs no table and no extra library.
- Admin imports, manual full runs and the scheduled run execute on a single background thread with a queue of 50 tasks: two of them never run at once, and a run asked for while another goes waits its turn in the queue. When the queue is full, the scheduled run is skipped and logged. An admin import takes the same advisory lock: while another run holds it, the import is skipped, logged and removed from the queue.

## Admin endpoints

The three endpoints sit under `/api/`, so that an unauthenticated call gets a plain `401` like the rest of the API rather than a redirect to the Google sign-in. They require a valid session token, and an email listed in `ADMIN_EMAILS`; any other user gets `403`. The list is compared without regard to case, and empty means that nobody is an admin. It is an interim mechanism: the application has no roles, and the user returned by the API carries an `admin` flag computed from the same list, which the web client uses to show its admin page.

| Request | Answer | What it does |
|---|---|---|
| `POST /api/admin/ingestion/novels/{slug}` | `202 Accepted`, or `503` when 50 tasks already wait | Queues the import of one title. The slug is the one of the source URL: `https://chikari.moe/novels/<slug>/`. NSFW titles are imported too: `skip-nsfw` only applies to discovery. |
| `GET /api/admin/ingestion/status` | `200` | The import running now, with its phase (`fetching-detail`, `listing-chapters`, `downloading`, `finishing`), chapters done, total and skipped, and the imports waiting in the queue. |
| `POST /api/admin/ingestion/sync` | `202 Accepted`, or `503` when 50 tasks already wait | Queues a full run, discovery then maintenance. It is skipped if a run already holds the lock. |

The two `POST` answers have the shape `{"accepted": true, "source": "chikari", "target": "<slug or full-sync>", "message": "..."}`. The progress lives in memory only: a restart of the API forgets it, along with the imports that were waiting.

From a terminal, sign in to get a token, then call an endpoint with it:

```bash
curl -s -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email": "admin@example.com", "password": "..."}'
# The answer holds a "token" field.

curl -i -X POST http://localhost:8080/api/admin/ingestion/novels/shadow-slave \
  -H 'Authorization: Bearer <token>'
```

## Configuration

The block `novelrealm.ingestion` of `apps/api/src/main/resources/application.yml`, and the admin list of `app.admin-emails`. Each value can be overridden by its environment variable, without a rebuild.

| Property | Variable | Default | Role |
|---|---|---|---|
| `enabled` | `INGESTION_ENABLED` | `true` (`false` in the Docker stack) | Turns the scheduled run on or off. The admin endpoints work either way. |
| `cron` | `INGESTION_CRON` | `0 0 3 * * *` | When the scheduled run starts (Spring cron: second, minute, hour, day, month, weekday). |
| `delay-ms` | `INGESTION_DELAY_MS` | `500` | Pause after each chapter, in milliseconds. |
| `catalog-page-size` | `INGESTION_CATALOG_PAGE_SIZE` | `24` | Titles per catalogue page during discovery. |
| `discovery-cap` | `INGESTION_DISCOVERY_CAP` | `100` | New titles imported per run at most. |
| `skip-nsfw` | `INGESTION_SKIP_NSFW` | `true` | Discovery leaves out the titles marked NSFW. |
| `max-retries` | `INGESTION_MAX_RETRIES` | `3` | Retries of a request on 429, 5xx or a network error. |
| `source.base-url` | `INGESTION_SOURCE_BASE_URL` | `https://chikari.moe` | Address of the source. |
| `source.user-agent` | `INGESTION_SOURCE_USER_AGENT` | a desktop Chrome User-Agent | User-Agent sent to the source. |
| `app.admin-emails` | `ADMIN_EMAILS` | empty | Comma-separated emails allowed to call the admin endpoints. |

Operating it:

- To fill the catalogue faster or slower, raise or lower `INGESTION_DISCOVERY_CAP`, keeping in mind the size of the database and the load on the source.
- To pause the nightly run, set `INGESTION_ENABLED=false`; to turn it on in the Docker stack, set `INGESTION_ENABLED=true` in `.env`, then run `mise stack:up` (or `mise stack:prod`) again: Compose recreates the API with the new value, which `mise stack:restart-api` would not do.
- The counters of each run and import are in the API logs: `mise stack:logs api`.

## Schema

The ingestion added these columns, in `db/migrations/2026-08-25_chikari_ingestion.sql` and in `db/init/01_init.sql` alike:

- `novels`: `source`, `source_id`, `source_slug`, the three signals `source_chapter_count`, `source_latest_number` and `source_last_chapter_at`, `last_synced_at`, and `is_nsfw`; plus a unique index on `(source, source_id)` limited to the rows that have a source, so that novels stored before the ingestion are exempt.
- `chapters`: `source_number`, the chapter number as the source gives it (`NUMERIC(10,2)`), and `locked`.

Some data of the source is deliberately not stored: its ratings and view counts (Novel Realm computes its own ratings from its reviews, and two sources of truth would confuse readers), the cover thumbhash, the language and the volume.

## Design choices that still hold

- **One adapter, one interface.** The source is reached through an adapter interface with a single implementation for chikari. It keeps the sync logic free of the source's JSON, and gives the `source` column a meaning the day a second source arrives. There is no registry or factory until then.
- **JSON read by hand.** The adapter reads the responses as a JSON tree and maps the snake_case fields at the call site, rather than through annotated DTOs: the project uses Jackson 3 without `@JsonProperty`, and unknown fields are tolerated for free. Its HTTP client is built from `RestClient.builder()` with explicit timeouts, because Spring Boot 4 no longer provides the `RestClient.Builder` bean with the web starter.
- **An integer chapter number.** Turning `chapter_number` into a decimal would ripple through the reader, the progress and their constraints for a case that barely exists. Decimal chapters are skipped and logged instead.
- **An email allow-list for admins.** The JWT carries no authorities and the principal is the email: a list in configuration is the smallest safe guard until a role model exists, and it fails closed.
- **Work in the background.** An import of 3000 chapters at 500 ms each takes about 25 minutes, far beyond any HTTP timeout: the endpoints answer `202` at once and the work goes on in the background.

## History

The first ingestion scraped the HTML of lightnovelworld.org with Jsoup, from a one-shot container. That site merged into chikari.moe and its pages stopped matching, so the scraper, its Spring profile and the Jsoup dependency were removed, and the ingestion was rebuilt on the JSON API of chikari.moe inside the API. `db/migrations/2026-08-22_chikari_cover_urls.sql` pointed the covers of the novels stored at that time to the CDN of the new site, and the adoption step of the import above completes those novels.
