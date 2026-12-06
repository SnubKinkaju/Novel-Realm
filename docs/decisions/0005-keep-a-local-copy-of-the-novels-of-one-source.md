---
status: proposed
date: 2026-08-25
decision-makers: the owner
---

# Keep a local copy of the novels of one source

## Context and problem statement

Novel Realm ships no content of its own: its catalogue comes from a third-party site that the operator chooses to connect. Reading, progress, passage anchors and discussions all need the text of a chapter at hand, at any hour, whatever the state of that site. The first ingestion, in July 2026, scraped the HTML of lightnovelworld.org with Jsoup from a one-shot container. That site then merged into chikari.moe, its pages stopped matching and the scraper broke with them. The question was how to fill and refresh the catalogue so that reading never depends on the source being up.

## Considered options

- Read each chapter from the source when a member opens it.
- Keep scraping HTML, in a worker of its own.
- Mirror one source inside the API, through its JSON API, as a scheduled job and admin endpoints.

## Decision outcome

Chosen option: "mirror one source inside the API", because a local copy keeps reading independent of the source, and a JSON API is a contract where a page layout is not.

The ingestion is the `ingestion` module of the API, with no separate worker and no extra dependency. It reaches chikari.moe through one port and one adapter, `SourcePort` and `ChikariSourceAdapter`. They keep the sync free of the source's JSON and give the `source` column a meaning if a second source ever comes. The adapter reads each answer as a JSON tree and maps its snake_case fields at the call site, which tolerates unknown fields. A chapter number stays an integer, since a decimal would ripple through the reader, the progress and their constraints, so chapters with a decimal number are skipped and counted.

The work runs in the background, on one thread with a queue of 50 tasks: an import of thousands of chapters outlasts any HTTP timeout, so the admin endpoints answer `202 Accepted` at once. A PostgreSQL advisory lock keeps two runs from overlapping, on one instance or several.

### Consequences

- Good, because the reader, the anchors and the discussions keep working while the source is slow or down.
- Good, because the operator sets the pace of a run (`INGESTION_DELAY_MS`, `INGESTION_DISCOVERY_CAP`) and can pause the nightly run.
- Good, because the scraper, its Spring profile and the Jsoup dependency are gone.
- Bad, because the database holds the text of every chapter mirrored, and the operator answers for the terms of the source and the rights of the authors.
- Bad, because the catalogue depends on one site: a change of its JSON API stops the ingestion until the adapter follows.
- Bad, because chapters with a decimal number, such as a side story numbered 10.5, are missing from the catalogue.

### Confirmation

The tests of the `ingestion` module cover the adapter, the import and the lock, such as `ChikariSourceAdapterTest`, `NovelImportServiceTest` and `IngestionLockServiceTest`. Who may call the admin endpoints is settled by [record 0008](0008-grant-admin-rights-by-an-email-allow-list.md).

## More information

The Jsoup scraper arrived on 2026-07-10. `db/migrations/2026-08-22_chikari_cover_urls.sql` pointed the covers of the novels stored then to the new site, and the ingestion was rebuilt on chikari.moe on 2026-08-25, with `db/migrations/2026-08-25_chikari_ingestion.sql`. [Novel ingestion](../features/ingestion.md) describes how a run works, and [Run the ingestion](../runbooks/run-the-ingestion.md) how to operate it.
