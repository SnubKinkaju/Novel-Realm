# Migration

The migration moves a novel of the library to another source, as Mihon's migration does: the member picks the target sources, the app searches them on the device for the same novel by its title and its alternative titles, shows each match beside the novel, and then moves the entry of the library, with the chapters read and the shelves, to the match, on the rows of the phone. This page explains the screens of the app, the search on the device and the move. [Explore](explore.md) describes the tab the migration starts from, and [Sheet reports](sheets.md) the report the match goes through afterwards.

> [!NOTE]
> The move needs nothing from the server. The match joins the work of the old novel on the server later, when its first sheet report carries `joinWorkId`, so that the new site becomes an edition of the same work rather than a new one.

## Where it starts

The **Migrer** (Migrate) tab of Explorer, `MigrateSourcesPanel` in `feature/explore/migratesources`, lists the sources the library reads its novels through, with the count of novels of each, as Mihon's tab does: the sources whose extension is not added first, then by name or by count, ascending or descending, the choice kept for the next visit. A source opens `MigrateNovelsScreen` in `feature/explore/migratenovels`, the novels of the library read through it, to select; a tap on a cover opens the novel. The list is read again each time the member comes back to it, so that the novels a migration moved leave it, and the error of a screen of the migration offers a retry. The page of a novel of the library offers **Migrer** in its menu, and the selection of the library offers it in its bar, before **Retirer de la bibliothèque**. All three lead to the choice of the target sources with the novels chosen.

## The target sources

`MigrationConfigScreen` in `feature/explore/migrationconfig` is Mihon's choice of the target sources. It lists the sources of the added extensions in the enabled languages, the hidden ones included: those selected first, in the order the member drags them to, then the others by name. A first migration selects the pinned sources, or every visible source when none is pinned; the next ones start from the sources chosen last. The bar selects all of them or none, and its menu the visible or the pinned ones. `SourcePreferences` in `core/preference/settings` keeps the choice under Mihon's preference keys.

**Continuer** opens the search of a single novel by hand, or for several novels the sheet of Mihon's options, `MigrationOptionsSheet`: the data to carry (the chapters read and the shelves), words added to every search, hiding the novels without a match or without newer chapters, and the two slower options, the deep search and the match furthest ahead.

## The search on the device

The candidates are found on the device, with no suggestion from the server and no alternative title kept there. `CandidateRepository` in `core/data/migration/search` reads the alternative titles of the novel from the site of its edition, whether the member added that extension or not, then searches each target source with `SmartSearchEngine`, a port of Mihon's smart search. The regular search asks the title and each alternative title; the deep search asks the cleaned title, its longest words and its first words, then each cleaned alternative title, keeping the letters of a title in another script. A result scores the normalized Levenshtein similarity of its title to the closest of ours, the best one at 0.4 or above wins, and when one query brings a single result that result is taken. The very edition migrated is never its own match.

`MigrationListScreen` in `feature/explore/migrationlist` searches the novels one after the other, the target sources in their order, the first source to find the novel winning; with the match furthest ahead, it searches five sources at a time and keeps the match with the highest chapter number. Each row shows the novel and its match, with the count of chapters, the source and the latest number. A row can **Rechercher manuellement** (Search manually), which opens `MigrateSearchScreen` in `feature/explore/migratesearch`: the global search on the target sources in their order, asking the title of the novel, whose pick, by a tap or a long press, becomes the match of the row. Opened for a single novel, from its page or from the duplicate the library warns of, the pick opens Mihon's dialog of the data to carry, which migrates or copies it at once. The bar migrates or copies every match, after a confirmation; a row can migrate or copy at once, or **Ne pas migrer** (Don't migrate). The list closes once it is empty, and a novel whose move failed stays with the reason.

## The move

`MigrateNovelUseCase` in `core/data/migration/migrate` moves one novel, a port of Mihon's `MigrateMangaUseCase`. It first reads the chapters of the match from its site: a list the site did not give whole refuses the move with "The whole chapter list of this novel could not be read", and the old novel stays as it was, since the marks could not be carried to chapters that are missing. Then it carries the marks by number with `ChapterNumberMatch`, as Mihon does: every chapter of the match up to the highest chapter read is read, and a bookmark follows its chapter. It puts the match on the shelves of the old novel when the shelves are chosen, and adds it to the library with the date the old novel was added, or now for a copy. A move takes the old novel out of the library and writes where it went, the family of the match's site and its address, which the sync carries to the other devices. The link lane then reports the match to the server; its first report reads that record on the old novel and sends the work of the old novel as `joinWorkId`. The following diagram shows a migration of one novel:

```mermaid
sequenceDiagram
  accTitle: The migration of one novel
  accDescr: The app reads the chapters of the match from its site, carries the marks and the shelves on the phone, writes where the old novel went, then reports the match to the server, which adds it to the work of the old novel.
  participant App
  participant Site as Site of the match
  participant Api as API
  App->>Site: the details and the whole chapter list of the match
  App->>App: marks by number, shelves, the match in the library, the old novel moved
  App->>Api: POST /api/sheets, the sheet of the match with joinWorkId
  Api-->>App: the edition of the match in the work of the old novel
```

| Data | Carried |
|---|---|
| The entry of the library and its display of the chapter list | Always; the old entry stays with a copy |
| The shelves of the novel | When the shelves are chosen |
| The read and bookmarked chapters | When the chapters are chosen, by chapter number |
| Comments, reviews, quotes and posts | Never: they stay with their work, which a move joins |

## What stays on the device

The data the app keys by the old novel stays with it, as the safe default: the chapters downloaded, the positions in the chapters and the history of the device. A copy keeps the old entry with all of them; a move leaves them to the old novel, which the member opens again from its page.
