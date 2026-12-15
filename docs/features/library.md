# The library

The library is the shelf of a member: the novels they follow, each with a reading status, sorted into categories of their own. It decides which novels the member hears about when chapters arrive, and it opens the app, on the **Bibliothèque** tab (Library). This page explains the entries and their statuses, then the categories and how several of them change at once. It goes on with the Updates list of the chapters that reached the library, the automatic update of the library and the news an update asks the server for, and ends with the Recents tab that gathers Updates and History. The `library` module of the API owns the entries, the categories and the news; the `reading` module computes the updates from them.

## Library entries and statuses

A novel enters the library as a row of `library_entry`, keyed by the member and the novel, with a reading status, the time it was added and the edition the member reads it in. That edition is the one the request names in `editionId`, which must be an edition of the novel or the API answers `EDITION_NOT_FOUND`, and otherwise the default edition of the novel. A novel read on a source is reported first, then added with the edition the report answered, as [Sheet reports](sheets.md#adding-a-reported-novel-to-the-library) explains. A novel already in the library keeps its edition, until a [migration](migration.md) moves its entry to another one. The unread count, the updates and the resume of the novel are those of that edition. `POST /api/library` adds it, `PATCH /api/library/{novelId}` changes its status and `DELETE /api/library/{novelId}` removes it; the member always comes from the session, never from the path. A novel added without a status starts as `PLAN_TO_READ`. The following table gives the four statuses, in the order the app shows them (`core/ui/novel/ReadingStatus.kt`):

| Status | Label in the app | Told of new chapters |
|---|---|---|
| `PLAN_TO_READ` | **À lire** | yes |
| `READING` | **En cours** | yes |
| `PAUSED` | **En pause** | no |
| `COMPLETED` | **Terminé** | no |

The status matters beyond the label. When chapters reach an edition of a novel, whether the ingestion stores them or a member reports them, the bell writes a line for each member who reads the novel in that edition, whose entry is `READING` or `PLAN_TO_READ` and who turned the [automatic update of the library](#the-automatic-update-of-the-library) on. It finds them through the `entry` interface of the module (`LibraryEntryService.readerIdsAwaitingChapters`), and a paused or finished novel stays quiet. [Notifications](notifications.md) follows that line to the phone.

The app pages the library through `GET /api/library/items`, which filters by shelf, status, unread chapters and a search. It sorts in the orders of Mihon's library: by title, by total or unread chapters, by last read, last update, latest chapter or fetch date, by date added or at random. Each item carries its total and read chapters, so the covers show what is left to read without another call. Beside the page, `LibraryCoverHeaders` in `core/data/library/cover` reads `GET /api/library/editions` and asks each cover with the headers of the source of its novel's edition, its `Referer` and its user agent, when the member added the extension of that site, as Mihon's `MangaCoverFetcher` asks a cover through the source of its manga: a cover served by another host, such as Chikari's `cdn.irakich.st`, then leaves through the client of its source, as it does in the browse. A novel whose site has no added extension asks its cover as any image. The app keeps the first page of each tab it showed in `LibrarySnapshotStore`, a folder per account, so that a cold start draws the library before the network answers, and offline too.

## Shelves and categories

A category is a named shelf of a member's novels, a row of `categories` whose name is unique for its member. A novel may sit on several shelves, through `category_novel`, or on none. The shelves have an order of their own, the `position` added by `2026-12-05_shelf_order.sql`, which the member changes by dragging (`PUT /api/categories/order`) or sorts by name (`PUT /api/categories/by-name`). `GET /api/categories/summary` gives the shelves in that order with the count of each, the count of the whole library and the count of the novels on no shelf.

The app turns that summary into the tabs of the library. The first tab, **Par défaut** (Default), holds the novels on no shelf, or the whole library when the member has no shelf. The row of tabs hides when that tab is the only one, as in Mihon. A shelf only ever holds novels its member follows. Removing a novel from the library removes it from every shelf in the same transaction (`CategoryService.removeNovelFromAllCategories`). `2026-12-06_shelf_memberships.sql` ties each row of `category_novel` to the owner of its shelf, so that the database refuses a novel filed on another member's shelf.

Where a novel lands when it is added is a preference of the member, kept in `library_shelf_preference` and read through `GET /api/library/preferences`. The following list gives the three choices:

- `UNCATEGORIZED`, the default: the novel goes on no shelf.
- `ASK`, shown as **Toujours demander** (always ask): the app asks for the shelves each time.
- `CATEGORY`: the novel goes on the shelf the member chose.

The selection mode of the library files or removes many novels at once. `PUT /api/library/batch/categories` puts up to a hundred selected novels on some shelves and takes them off others in one transaction, and `PUT /api/library/batch/removals` removes them from the library. A batch is built from what the screen showed, which another device may have changed meanwhile. Each item therefore carries a `membershipVersion`, a fingerprint of its novel, its date added and its shelves, which the batch sends back. When the shelves of a selected novel moved since, the API refuses the batch with `409` and the code `STALE_SELECTION`, rather than overwrite a change the member did not see. The writes of one member take a lock on that member first, so that a batch and a single filing never interleave. The undo notice of the app replays the change with the versions the batch returned (`FilingUndo`), which keeps an undo from looking stale itself.

## Updates and new chapters

The Updates list, **Nouveautés**, shows the chapters that reached the library recently, the newest first, as Mihon's Updates tab does. `GET /api/updates` computes it on read from the library and the chapters. It takes the chapters of a novel of the library stored after the member added that novel, as Mihon takes the chapters fetched after a novel joined the library, so that a novel added today does not flood the list with its back catalogue. Each chapter is dated by its source, the `published_at` a report carries, never later than the report itself, and by its report when the source gives no date; the list keeps the chapters of the last three months by that date and sorts them by it. A chapter that the report of another member alone vouches for is no update until a second member lists it, as [Sheet reports](sheets.md#chapters-one-member-alone-vouches-for) explains. An older chapter that a later report adds to a list therefore takes its own place by date rather than the top, and drops out once its date is past three months. Each row says whether the chapter is read or bookmarked and how far the member went into it. The list loads whole, without pages, and stops at 500 chapters to keep a library of many busy novels light.

The chapters themselves come from the ingestion, which [Novel ingestion](ingestion.md) explains, and from the sheets members report from the sources, which [Sheet reports](sheets.md) explains. The same arrival also writes a line in the bell of the members concerned, and may download the chapters on their phone when their download settings ask for it, as [Reading](reading.md#offline-chapters) explains. The app keeps the last Updates it loaded in `UpdatesSnapshotStore`, a folder per account, and draws them at once on a cold visit before the server answers.

## The automatic update of the library

The automatic update of the library is a choice of each member, as Mihon's library update is, and like Mihon's it is off until the member turns it on. The column `users.auto_library_update` keeps it, and the member reads it as `autoLibraryUpdate` in `GET /api/users/me` and changes it with `PATCH /api/users/me`, where an absent or null value leaves it as it is. Only a member who turned it on is told of new chapters in the bell and on the phone, whether the ingestion stored them or another member reported them; a member who left it off still finds them in Updates. The channel **Nouveaux chapitres** of each phone stays a second, separate choice, as [Notifications](notifications.md#push-notifications) explains.

On the phone the choice is Mihon's library update settings, under **Global update** in **Settings > Library**: **Automatic updates** sets the interval, off, every 12 hours, daily, every 2 or 3 days or weekly, and off by default; **Automatic updates device restrictions** asks for Wi-Fi, an unmetered network or a charging phone, Wi-Fi only by default; **Shelves** includes and excludes shelves from the global update, a shelf being included, excluded or left alone with a tap, the **Default** entry standing for the novels on no shelf; **Automatically refresh metadata** reads again the details of each novel checked on its site; **Smart update** skips the novels that are completed, not caught up, not started, or not expected to release soon, all four by default. `LibraryUpdateSettingsStore` keeps these settings on the phone under Mihon's keys, the shelves by account. The interval the phone sets is the source of the choice: `LibraryUpdateSync`, started with the session, writes whether it is on to `autoLibraryUpdate` each time it changes, and a phone whose member never chose there takes **Daily** when the server says the member turned the update on elsewhere. The automatic download of new chapters stays its own setting, in the download settings, as [Reading](reading.md#offline-chapters) explains.

## News of the library

An update of the library asks the server first, before the app reads any source. `GET /api/library/news/editions` (operation `LibraryNews_editions`) lists the novels of the member's library with the edition each is followed through: its title, its status, its shelves, the counts of its chapters and of those the member read, the highest `chapterNumber` the server holds for the edition, and the edition itself, its source, its address and its last check. `POST /api/library/news` (operation `LibraryNews_check`) takes up to 500 editions of the library, each with `latestChapterNumber`, the highest `chapterNumber` among the chapters of that edition the app holds, as the server numbers them, or nothing when it holds none. The server answers only the editions the member follows a novel through, in the order of the request, the first mention of an edition winning. For each one it gives the chapters numbered after that one, at most 200 in the order of their numbers with `truncated` set when more follow, leaving out those the report of another member alone vouches for, and what the source showed at its last check: `chapterCount`, `latestNumber` and `lastCheckedAt`, which count the confirmed chapters alone. A new chapter carries its id, its `chapterNumber`, the `sourceNumber` the source gives it, its title, its address and its publication date.

The answer also says which editions members checked at their source recently: `recentlyChecked` is true when `lastCheckedAt` is less than `recheckAfterSeconds` old, an hour today. The server sets that value, so that it changes without an update of the app. For such an edition the app takes the new chapters as they are, and it reads the source of the others, then reports what it found with `POST /api/sheets`, which records the check, as [Sheet reports](sheets.md#what-a-report-records-of-the-edition) explains. `lastCheckedAt` moves only once two members checked the edition within the hour, so that one member alone never holds the others off the site. Members who keep the same novel thus share the checks of its source.

```mermaid
sequenceDiagram
  accTitle: An update of the library
  accDescr: The app asks the server what is new for the editions of its library, takes the new chapters of the editions checked recently, reads the source of the others and reports what it found, which records the check.
  participant App
  participant News as library.news
  participant Sheets as catalog.sheet
  participant Site as Site of the source
  App->>News: POST /api/library/news, each edition with its latest chapter number
  News-->>App: the new chapters of each edition, recentlyChecked, recheckAfterSeconds
  App->>App: take the new chapters of the editions checked recently
  App->>Site: read the chapters of the other editions
  App->>Sheets: POST /api/sheets with the chapters the edition lacks
  Sheets-->>App: their ids, the edition checked now
```

## Updating the library on the phone

The app updates the library as Mihon's `LibraryUpdateJob` does, with the server first. One code path, `LibraryRefreshRepository` in `core/data/library/refresh`, serves every way to start it: the pull of the library and **Update shelf** in its menu update the shelf shown, or the novels on no shelf when the library has no shelves; **Update library** updates the whole library as the global update settings say; and the scheduled update does the same at the interval the member chose. Each one runs as a `LibraryUpdateWorker` in WorkManager (`app/libraryupdate`): a request made while an update runs is dropped with a notice, as in Mihon, and the scheduled update waits for the one the member asked for.

An update builds its queue as Mihon's does, from `GET /api/library/news/editions`: the novels of the shelf or of the shelves the settings include and do not exclude, minus those the smart update skips, sorted by title. It then asks `POST /api/library/news` what the server holds after the latest chapter the phone knows of each edition. An edition another member checked within the hour is taken as the server holds it. The others are read on their sites, five sources at a time and one novel after the other within a source, and each read goes to the server through the seam of the sheet report, `SheetReporter` in `core/data/source/sheet`, which `SheetReportRepository` of `core/data/sheetreport` implements, with the chapters the server does not hold yet: those past the latest number it holds, when they are as many as the chapters the site lists beyond its count, and otherwise the whole list, which the server sorts out by address. A source that numbers none of its chapters, such as Wattpad, always sends its whole list, since there a chapter published as another is withdrawn leaves the count as it was. A read whose report waits for the connection or that the server refuses goes to the errors file. The server adds them and records the check, even when nothing is new, so that the members who follow the edition skip its site for the next hour. A second call of the news then gives the new chapters of the editions read.

The phone keeps, per account, the latest chapter it told the member of for each edition and the fetch interval of Mihon (`FetchInterval` in `core/data/library/schedule`): the days the chapters came out on give the interval to the next expected release, capped at 28 days, which the smart update reads to skip an edition outside its release period. `LibraryUpdateStore` writes them in a file per account. The first sight of an edition the server held nothing of lists its back catalogue, which is not news, as Mihon does not tell the chapters of a novel it reads for the first time.

```mermaid
flowchart TD
  start["Pull, Update shelf, Update library or the scheduled update"] --> worker["LibraryUpdateWorker"]
  worker --> queue["Queue: shelves and smart skips, from GET /api/library/news/editions"]
  queue --> news["POST /api/library/news"]
  news -->|checked within the hour| trusted["Take the server's new chapters"]
  news -->|checked earlier| sites["Read the site: 5 sources at once, one novel at a time per source"]
  sites --> report["SheetReporter: the chapters the server lacks"]
  report --> again["POST /api/library/news for the editions read"]
  trusted --> told["Notifications, downloads, the fetch interval of each edition"]
  again --> told
```

Every site of a source shares one budget per host with the browse, the reader and the downloads: when the registry builds a source, `SourceFactory` gives the rate limits its site declares to the registry of hosts of `core/sitenetwork`, as [The Android app](../architecture/mobile.md#the-shared-core) explains, so an update never reads a site faster than the site allows.

The notifications are Mihon's. While it runs, the update shows its progress, the novels being read and how many are done, with a button to cancel it, and it warns when one source holds more than 60 novels of the update. When it ends, each novel with new chapters gets a notification on the chapters channel, which opens the first new chapter and offers **Mark as read**, **View chapters** and, up to 15 chapters, **Download**, under a summary of the novels. The chapters the phone found itself are always told; those another member found are told only when the automatic update is off, since the server's push already tells a member who turned it on. The novels told download their new chapters when the download settings ask for it. The novels the update could not read are written to an errors file, each error with its sources and novels, which a notification on the errors channel opens.

## The Recents tab

The second tab of the app, **Récents** (Recents), gathers two lists under one bar: **Nouveautés** (Updates) and **Historique** (History), the reading history that [Reading](reading.md#progress) describes. It opens on Updates. A swipe or a tab moves between the two, as TachiyomiJ2K's Recents tab does, and the bar stays still while each page hands it its own actions. Both pages stay composed, so that each keeps its data, its scroll position, its selection and its search, and neither loads again when it comes back into view. History draws the page it kept on disk at once and asks the server only when it is first shown. [Navigation](../design/navigation.md) places this tab among the five of the app.
