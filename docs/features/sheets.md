# Sheet reports

The app reads the novels of a source on the phone, through the extensions, and tells the server what it found: the sheet of a novel and its list of chapters. This report is how a novel read on a source joins the catalogue, so that members can add it to their library, review it and talk about it. The server keeps the catalogue and what members do with it; it never reads the source itself for a report. The API side lives in `catalog.sheet`, the copy of the index of the extensions in `catalog.extension`. [Novel ingestion](ingestion.md) describes the other way novels enter the catalogue, and [The data model](../architecture/data.md#catalogue) the tables.

## The report of a sheet

`POST /api/sheets` (operation `Sheet_report`) carries the key of the source in the index, the `address` of the novel at the source, the `language` it is published in, its `title`, and optionally its `author`, `description`, `coverUrl`, `status` and `genres`. It also carries `chapters`, each with its `address`, and optionally its `name`, the `number` the source gives it and `publishedAt`. The server stores no alternative title. A report may carry the whole list of chapters or a slice of it: each call adds what the edition does not hold yet.

The pair of the source and the address names an edition. The first report of a page creates its work, a row of `novels` without the source columns of the ingestion, and its edition, which records the member as `reported_by`, then answers `201`. A later report of the same page finds the edition and answers `200`. Two reports of one page wait for each other, through an advisory lock of PostgreSQL held until their transaction ends, so two members reporting a new page together create one work. The answer gives the id of the work and of the edition, whether the report created them, how many chapters it added, and every chapter of the report with the id the server knows it by: the reader, the downloads, the progress and the comments all use that id.

```mermaid
sequenceDiagram
  accTitle: The report of a sheet
  accDescr: The app sends the sheet and its chapters, the API checks the member, the source and the addresses, then finds or creates the edition and adds the chapters it lacks.
  participant App
  participant API as catalog.sheet
  participant Index as catalog.extension
  participant DB as PostgreSQL
  App->>API: POST /api/sheets
  API->>API: count the report of the member
  API->>Index: the site of the source
  Index-->>API: its language and hosts
  API->>DB: lock the page, find the edition, or count the creation and create the work and edition
  API->>API: count the chapters the report adds
  API->>DB: add the chapters the edition lacks, confirm or revise those another member added
  API-->>App: 201 or 200, with the ids of the chapters
```

## Who may report and how much

A report needs a signed-in member. `account.throttle` counts three things for each member within an hour, as [Security and privacy](../architecture/security.md#sign-in-limits) explains, and answers `429 TOO_MANY_ATTEMPTS` with `Retry-After` past a limit. It counts every report, 1,000 of them, before anything else: a library update reports each novel it checks, most of them adding nothing, so this limit stands well above a library. It counts the works the reports create, 30 of them, before the work is created, and the chapters the reports add, 60,000 of them, before they are stored. A report carries at most 2,000 chapters. An edition holds at most 20,000 chapters, those another member alone vouches for left out, and a member adds at most 2,000 chapters on their word alone to an edition another member created, as [Chapters](#chapters) explains: a report that would take either past its limit answers `422 EDITION_FULL` and stores nothing. The record of the request bounds every field: a source key of lowercase letters, digits and dashes, up to 32 characters; an address up to 512; a title up to 255; a description up to 10,000; a cover address in https; at most 30 genres; a chapter number between 0 and 99,999,999.99. A name of chapter longer than its column is cut to 255 characters, and a number with more than two decimals is rounded to two.

## The source and its addresses

The source must be listed in the index of the extensions, or the API answers `422 SOURCE_UNKNOWN`; the reserved source `legacy` never is. Its site file must publish in the language reported, or declare `all`, or the API answers `422 SOURCE_LANGUAGE_MISMATCH`. Every address, that of the novel and that of each chapter, must stay on the site of the source: an `http` or `https` address on the host of `baseUrl` or of one of the `mirrors` is kept as its path, query and fragment, so that both forms name the same page, and an address without a scheme or a host is kept as it is. Either way the address kept must be a path from the root of the site: one slash, then neither a second slash nor a backslash, and no control character. The app reads an address after the `baseUrl` of the source, as the sources of Mihon do, and `@evil.example/x` after `https://site.example` names the host `evil.example`: such an address, like `.evil.example/x`, `roman/saga` or `https://site.example//evil.example/x`, answers `422 ADDRESS_NOT_ON_SOURCE`, as any address on another site does. The answer gives each chapter under its stored address.

## Chapters

A report only ever adds chapters. The address of a chapter is its key within the edition, which the partial unique index `chapters_edition_address_uq` holds: the first writer of an address keeps its place, and a report that names an address twice keeps its first chapter. A chapter stored before the reports, such as one the ingestion mirrored, has no address: a reported chapter of the same number gives it its address and, when it had none, its publication date, rather than being stored twice. A publication date to come is taken as the time of the report.

The server numbers the new chapters. It gives them the next values of `chapter_number` after the last one of the edition, in the order the report lists them, which is the order of the site, oldest first, as Mihon keeps it, while `source_number` keeps the number of the source with its decimals. Decimal chapters, such as 12.5, are therefore stored, and a prologue the site lists first comes first, number or not. A new chapter the report lists before chapters the edition held, such as a chapter put back at a new address or a locked one opened later, still takes the next ordinal: `listed_late` marks it, so that reading it opens nothing of the chapters it precedes, as [Spoilers](#spoilers) explains. The chapters of a novel are listed in the order of `source_number`, else of `chapter_number`, then by `chapter_number` and `id`. A reported chapter is stored without its text, which the app reads from the source; its `content` is empty. After a report that changed the chapters, the cached list of the novel is dropped once the transaction commits.

### Chapters one member alone vouches for

A member may lie, and a chapter a report adds reaches every reader of the edition, so the word of one member stands alone only for the edition that member created. A chapter another member adds is stored with `unconfirmed_by`, the id of that member, until a second member lists the same address under the same name and number: the chapter is then confirmed, and `unconfirmed_by` goes back to null. A second member who lists it under another name or number makes it theirs, as they listed it, until a third one agrees, so that a member who took the address of a chapter to come first cannot hold it. Until it is confirmed, a chapter announces nothing, counts neither in the number of chapters nor in the highest number of its edition, is left out of the news of the library and of Updates for every member but its own, and counts against the 2,000 chapters its member may add alone to that edition. Its member still sees it, as the reports of a novel only one member reads stay theirs. The deletion of the account of its member removes it.

A chapter the ingestion stored, one the member who created the edition reported, and one a link gave its address need no second member. Two accounts that agree on a made-up chapter confirm it: the registration limits of each client bound how many accounts one person holds.

An administrator removes the chapters of an edition that one member alone vouches for with `DELETE /api/admin/editions/{editionId}/unconfirmed-chapters` (operation `UnconfirmedChapter_remove`), as [Remove unconfirmed chapters](../runbooks/remove-unconfirmed-chapters.md) describes: a chapter that exists at the source comes back with the next report.

### What a report records of the edition

A report records what it showed of the edition: the number of its confirmed chapters, the highest number among them and the latest publication date of those it lists, which only moves forward. It also records that its member checked the site now, in `reported_check_at` and `reported_check_by`. `last_checked_at`, which the library update of every member trusts to leave the site alone for an hour, as [The library](library.md) explains, moves only when another member checked the edition less than an hour before: it then takes the earlier of the two checks, so that a member alone, who could hide what the site lists, never holds the others off it.

### Spoilers

The spoiler gate of the database, `spoiler_open`, opens what is said of a chapter to a member who read that chapter or a later one of its edition. A later chapter is one of a higher `chapter_number` that was not listed late and whose `source_number`, when both have one, is not lower: a chapter listed late opens nothing but itself, and a chapter numbered 1.5 at the site opens nothing of chapter 3 whatever its ordinal. The gate errs on the side of a closed spoiler.

## A source the ingestion imports

The ingestion of the server also imports a source, `chikari` until the switch, as [Novel ingestion](ingestion.md#addresses) explains. Who stores the chapters of an edition is decided per edition, not per source: each edition has one author of its chapters, since the ingestion numbers them by their number at the source and the reports by their order on the site, and the two numberings cannot share an edition. `CatalogImportService.ingestedParts` tells what the ingestion keeps of an edition a member reports:

- The fields of the work, when the ingestion imports the work from the source of the edition: the work holds that source in `novels.source` and the edition is its edition at that source. A report then leaves the fields as the ingestion wrote them.
- The chapters too, unless reports stored some in the edition, which a chapter without text shows: a report stores its chapters without their text, the ingestion never does. A report of such an edition answers the work, the edition and the chapters the edition holds, but adds no chapter, so that it never gives out a `chapter_number`, and writes neither the freshness of the edition nor the date of its check, which maintenance reads. It still gives its address to a chapter of the same number stored without one.

Every other edition takes its chapters from the reports like the edition of any source: a page of `chikari` the ingestion has not imported, whatever else it imports from that source, an adult novel its discovery leaves out, and a novel members reported with its chapters before the ingestion adopted it. The first report of a page the ingestion has not stored creates its work and its edition with the chapters of the report, and the ingestion adopts that work when it imports the novel, so the two meet on one work whichever came first. Once reports stored chapters there, the ingestion writes the fields of the work and stores none of its chapters, nor the freshness or the check of its edition, which follow the reports; a work reported without chapters is filled by the ingestion as any work it imports. The import of a novel takes the lock of its page that reports take, so a report and an import of the same page agree on who stores its chapters.

## The fields of a sheet

The first report writes the fields of the work. A later report writes them again only for the default edition of the work, the first one stored with it, whose fields are those of the work, only when they would change, and only when the last write is more than 6 hours old, as `last_reported_at` of the edition records. Every member reads those fields, so one member alone does not rewrite them: the member who created the edition may, and anyone else's change waits in `pending_sheet_change`, a SHA-256 of the fields it would write, with its member in `pending_sheet_by`, until a second member reports the same change. A different change from another member replaces the one waiting. A blank or missing author, description, cover or status keeps the stored one. A cover may be any https address, as the site files declare no hosts for images.

The genres of a sheet are those of the catalogue it names, whatever their case: a name the catalogue does not know is left out, and a report never adds a genre, so that a report cannot fill the list of genres every member sees. A sheet that names no genre the catalogue knows keeps the stored genres. Whether a work is for adults is not the app's to say, and a report never changes it.

## News of a report

A report that confirms chapters past the latest confirmed one of an edition that had some publishes one `ChaptersReportedEvent`, with the work, the edition, the lowest new chapter, the numbers of the new chapters in reading order and the member who reported them. A chapter is confirmed by the report that adds it when its member created the edition, else by the report of a second member, as [Chapters one member alone vouches for](#chapters-one-member-alone-vouches-for) explains. A report adds no news when the edition had no confirmed chapter before, when its new chapters all fall below the latest one or were listed late, or when more than 20 of them pass it, which fills a list rather than follows it. The bell listens to it: each reader of that edition whose entry awaits chapters and who turned the automatic update of the library on gets one `NEW_CHAPTER` line, the member who reported the chapters excepted, as [Notifications](notifications.md#the-bell) explains.

## Known novels

`POST /api/sheets/lookup` (operation `Sheet_lookup`) takes up to 50 pairs of a source and an address, one page of results of a source, and answers those known here, with the id of their work and edition, the average rating and the number of reviews of the work, and the number of members who keep it in their library. An unknown pair is left out of the answer; the lookup writes nothing.

## Adding a reported novel to the library

`POST /api/library` accepts the `editionId` the member reads, which the report answered, as [The library](library.md#library-entries-and-statuses) explains. The app reports the sheet first, then adds the novel: Updates shows the chapters stored after a novel joined the library, so adding it before its chapters are stored would show the whole list as new.

## How the app reports

The app sends its reports through `SheetReportRepository` in `core/data/sheetreport`, the `SheetReporter` the rest of the app knows. It turns the sheet of a source into the calls of the API: its chapters from the oldest, at most 20,000, by slices of 2,000, each call with the fields of the novel cut to the limits above, a cover kept only in https and a number rounded to two decimals. The calls go in order, and the answers together give the work, the edition and the id of each chapter by its address.

A slice that cannot reach the server, or that the server answers with a `5xx`, a `408`, a `401` or a `429`, keeps the slices left in `PendingSheetStore`, one file per account in the storage the backup leaves out, at most 20 sheets, a later sheet of the same page replacing the one waiting. `SheetReportWorker` in `app/sheetsync` sends them through WorkManager once the phone is online, and tries again later while the server does not answer. A report the server refuses for good, such as `422 SOURCE_UNKNOWN`, is dropped. A sign-out keeps the waiting sheets of the account, and the deletion of the account removes them.

The first use of a novel, as [Explore](explore.md#the-page-of-a-novel-of-a-site) explains, reports it before anything else: its first chapter opened, its add to the library, its rating, and a chapter marked read or bookmarked. A library add reports the novel, then adds it with the edition the report answered, then files it on its shelves. New chapters of a reported novel are reported too: pulling down the page of a novel on the server reads the list of chapters of each of its editions on its source, and reports the chapters whose address the server does not hold, through `SiteChapterSync` in `core/data/source/sheet`. The editions are those whose chapters the list of the server shows; when the server lists none, the default edition of the novel reports every chapter of its site, which the page of the novel also does once when it opens on an empty list. An edition whose chapters were stored before the reports, without an address, is left out.

## What the app asks of the lookup

`SheetLookupRepository` in `core/data/sheetreport` asks the lookup for each page of a browse and each row of the global search. It gathers the pages asked within 50 milliseconds into calls of 50, asks each page at most once in five minutes, and keeps what the server knows of each in one flow that the screens read. A report adds its novel to it at once, so the browse marks a novel as soon as the member reported it. The app compares addresses as the server stores them, the path of an address on the host of the source.

## The index of the extensions on the server

`ExtensionIndexService` keeps a copy of the index of the extensions, `index.json`, and of the site files it lists, the same files the app reads. `ExtensionIndexClient` reads them through the resource loader of Spring from `novelrealm.extensions.index-url`, each site file relative to the index, as [Extensions index settings](../operations/configuration.md#extensions-index-settings) describes. It reads them leniently: a key it does not know is ignored, an entry without a key or with a path outside `sites/` is skipped, and a site file whose SHA-256 differs from the digest the index gives, or without an https `baseUrl`, is refused.

The copy is read at the first report and kept for an hour; the request that finds it older reads it again while the others keep the copy they have. A site file whose digest did not change is not read again. When the index cannot be read, the last good copy stays and the reading is tried again five minutes later; when one site file cannot, the last good copy of that site stays. Until the index was read once, a report answers `503 SERVICE_UNAVAILABLE`.

## Errors

The following table lists the answers of a report beyond the validation of its fields:

| Code | Status | When |
|---|---|---|
| `SOURCE_UNKNOWN` | 422 | The index of the extensions does not list the source. |
| `SOURCE_LANGUAGE_MISMATCH` | 422 | The source does not publish in the language reported. |
| `ADDRESS_NOT_ON_SOURCE` | 422 | The address of the novel or of a chapter is on another site, or is not a path from the root of the site. |
| `EDITION_FULL` | 422 | The edition would hold more than 20,000 confirmed chapters, or the member more than 2,000 chapters on their word alone. |
| `TOO_MANY_ATTEMPTS` | 429 | The member sent 1,000 reports, created 30 works or added 60,000 chapters within the hour. |
| `SERVICE_UNAVAILABLE` | 503 | The server could not read the index of the extensions yet. |

The messages are in English and French, in `i18n/catalog/messages*.properties`, and the app shows its own text for each code.

## Tests

`SheetControllerTest` holds the HTTP contract: the statuses, the answer and the validation of the fields. `SheetServiceTest` holds the report end to end on PostgreSQL: the creation and the genres of the catalogue, the idempotence, the first writer, the 6 hours of the fields and the second member who agrees on them, the limits of the member, the room of the edition and the share of a member alone. `SheetChapterServiceTest` holds the numbering in the order of the report, the chapters listed late, the decimals, the chapters stored before the reports, a source the ingestion imports, the chapters one member alone vouches for, their confirmation and their revision, the news and the check two members make, `SheetEditionServiceTest` the slug of a new work, the creator of an edition, the fields of a work the ingestion imports, a page it has not imported and an edition reports filled before it adopted the work, and the lookup, `SheetSpoilerGateTest` the spoiler gate on an edition the reports filled, `IngestedSheetGateTest` a novel of chikari the ingestion stores and the app reports, in both orders, a page the ingestion has not imported, a page reported without chapters and an adult novel the discovery leaves out, and `SheetValidatorTest` the source, the language and the addresses that would leave the site. `EditionServiceTest` holds the agreement on the fields and the check of two members, `EditionChapterServiceTest` the news of each member, and `UnconfirmedChapterServiceTest` and `UnconfirmedChapterControllerTest` the removal by an administrator. `ExtensionIndexClientTest` reads the fixtures of `apps/api/src/test/resources/extensions`, and `ExtensionIndexServiceTest` holds the cache, the digests and the last good copy.

In the app, `SheetReportRepositoryTest` holds the report, its slices, the sheets that wait and those the server refuses, `SheetRequestsTest` the fields cut to the limits, `PendingSheetStoreTest` the file of each account, `SheetLookupRepositoryTest` the batches and the cache of the lookup, and `SiteChapterSyncTest` the report of new chapters, an edition without chapters included. `SourceNovelViewModelTest` holds each first use of the page of a site and the chapter that opens on its site, and `NovelDetailViewModelTest` the page of the server that reads the sites of a novel it lists no chapter of.
