# Migration

The migration moves a novel of the library to another source, as Mihon's migration does: the member picks the target sources, the app searches them on the device for the same novel by its title and its alternative titles, shows each match beside the novel, and then the server moves the entry of the library, with the chapters read and the shelves, to the edition of the match. This page explains the screens of the app, the search on the device and the move on the server. [Explore](explore.md) describes the tab the migration starts from, and [Sheet reports](sheets.md) the report a match goes through before the move.

> [!NOTE]
> The move needs the novel of the match on the server, so it reports the sheet of that novel first, through `SheetReporter`, which `SheetReportRepository` of `core/data/sheetreport` implements. When that report waits for the connection or the server refuses it, the move stops on the reason "The server could not keep this novel yet" and the entry stays where it was.

## Where it starts

The **Migrer** (Migrate) tab of Explorer, `MigrateSourcesPanel` in `feature/explore/migratesources`, lists the sources the library reads its novels through, with the count of novels of each, as Mihon's tab does: the sources whose extension is not added first, then by name or by count, ascending or descending, the choice kept for the next visit. A source opens `MigrateNovelsScreen` in `feature/explore/migratenovels`, the novels of the library read through it, to select; a tap on a cover opens the novel. The list is read again each time the member comes back to it, so that the novels a migration moved leave it, and the error of a screen of the migration offers a retry. The page of a novel of the library offers **Migrer** in its menu, and the selection of the library offers it in its bar, before **Retirer de la bibliothèque**. All three lead to the choice of the target sources with the novels chosen.

## The target sources

`MigrationConfigScreen` in `feature/explore/migrationconfig` is Mihon's choice of the target sources. It lists the sources of the added extensions in the enabled languages, the hidden ones included: those selected first, in the order the member drags them to, then the others by name. A first migration selects the pinned sources, or every visible source when none is pinned; the next ones start from the sources chosen last. The bar selects all of them or none, and its menu the visible or the pinned ones. `MigrationPreferencesStore` in `core/data/migration/settings` keeps the choice under Mihon's preference keys.

**Continuer** opens the search of a single novel by hand, or for several novels the sheet of Mihon's options, `MigrationOptionsSheet`: the data to carry (the chapters read and the shelves), words added to every search, hiding the novels without a match or without newer chapters, and the two slower options, the deep search and the match furthest ahead.

## The search on the device

The candidates are found on the device, with no suggestion from the server and no alternative title kept there. `CandidateRepository` in `core/data/migration/search` reads the alternative titles of the novel from the site of its edition, whether the member added that extension or not, then searches each target source with `SmartSearchEngine`, a port of Mihon's smart search. The regular search asks the title and each alternative title; the deep search asks the cleaned title, its longest words and its first words, then each cleaned alternative title, keeping the letters of a title in another script. A result scores the normalized Levenshtein similarity of its title to the closest of ours, the best one at 0.4 or above wins, and when one query brings a single result that result is taken. The very edition migrated is never its own match.

`MigrationListScreen` in `feature/explore/migrationlist` searches the novels one after the other, the target sources in their order, the first source to find the novel winning; with the match furthest ahead, it searches five sources at a time and keeps the match with the highest chapter number. Each row shows the novel and its match, with the count of chapters, the source and the latest number. A row can **Rechercher manuellement** (Search manually), which opens `MigrateSearchScreen` in `feature/explore/migratesearch`: the global search on the target sources, without its filter of the sources and with the novels the server knows marked as there, whose pick, by a tap or a long press, becomes the match of the row. The bar migrates or copies every match, after a confirmation; a row can migrate or copy at once, or **Ne pas migrer** (Don't migrate). The list closes once it is empty, and a novel whose move failed stays with the reason.

## The move

`EditionMoveRepository` in `core/data/migration/move` moves one novel. It reports the sheet of the match with its chapters and gets the edition the server keeps for it. When the chapters are carried, it pairs each chapter the member opened or bookmarked in the old edition with the chapter of the new edition that bears its number, the number the source gives else the place in the edition, each chapter of the new edition taking one at most. Then it asks the server to move the entry. The following diagram shows a migration of one novel:

```mermaid
sequenceDiagram
  accTitle: The migration of one novel
  accDescr: The app reads the alternative titles of the novel from its site, searches the target sources on the device and takes the best match. It reports the sheet of the match, reads what the member read in the old edition and the chapters of the new one, pairs them by number, and asks the server to move the entry, which answers the entry of the library in the new edition.
  participant App
  participant Sites as Sources on the device
  participant Api as API
  App->>Sites: details of the novel, for its alternative titles
  App->>Sites: search of each target source by its titles
  Sites-->>App: the best match, with its details and chapters
  App->>Api: POST /api/sheets, the sheet of the match
  Api-->>App: the work and the edition kept
  App->>Api: GET /api/library/{novelId}/edition and GET /api/editions/{editionId}/chapters
  App->>Api: PUT /api/library/{novelId}/edition, the edition and the chapter map
  Api-->>App: the entry of the library in the new edition
```

`PUT /api/library/{novelId}/edition` (operation `LibraryEdition_move`, in `module/library/migration`) takes `toEditionId`, `chapterMap`, the pairs of chapters of the old and new editions, at most 5,000, and three choices: `readChapters`, `categories` and `keepOldEntry`. The novel must be in the library and the edition must exist, or the API answers `LIBRARY_ENTRY_NOT_FOUND` or `EDITION_NOT_FOUND`. Every pair is checked against the member's two editions: a chapter of the old edition outside it, a chapter of the new one outside it, or a chapter named twice refuses the move with `422` and the code `CHAPTER_MAP_MISMATCH`. The move takes the member's lock first, so that it never interleaves with a batch of the library.

Within one work, only the edition of the entry changes, and the reading of its chapters stays where it is. To another work, the entry moves: the new entry takes the status of the old one and, for a move, its date added, while a copy is added now unless the member had an entry there already, whose date stays. An entry the member had in the other work keeps what was read in it, the chapters carried merging into it. The following table gives what the move carries to another work:

| Data | Carried |
|---|---|
| The entry of the library, its status and its edition | Always; the old entry stays when `keepOldEntry` asks for a copy |
| The shelves of the entry | When `categories`, added to those the new entry has |
| The progress, marks and reading dates of the chapters paired | When `readChapters`, merged into those of the new chapters: read once read, the latest dates kept |
| The favourite chapters paired | When `readChapters` |
| The display of the chapter list of the novel | Always |
| Comments, reviews, quotes and posts | Never: they stay with the old work |

`ReadingMoveListener` in `module/reading/migration` carries the reading, on the event `LibraryEditionMovedEvent` the library publishes in the same transaction. The old rows of the reading go with a move and stay with a copy. `GET /api/library/editions` lists the edition of every entry of the library, which the screens group by source, and `GET /api/library/{novelId}/edition` gives the edition of one entry with its count of chapters, its latest number and the chapters the member opened or bookmarked in it.

## What stays on the device

The data the app keys by the old novel stays with it, as the safe default: the chapters downloaded, the positions in the chapters and the history of the device. A copy keeps the old entry with all of them; a move leaves them to the old novel, which the member opens again from its page.
