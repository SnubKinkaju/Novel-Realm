# The library

The library is the shelf of a member: the novels they follow, each with a reading status, sorted into categories of their own. It decides which novels the member hears about when chapters arrive, and it opens the app, on the **Bibliothèque** tab (Library). This page explains the entries and their statuses, then the categories and how several of them change at once. It ends with the Updates list of the chapters that reached the library and the Recents tab that gathers Updates and History. The `library` module of the API owns the entries and the categories; the `reading` module computes the updates from them.

## Library entries and statuses

A novel enters the library as a row of `library_entry`, keyed by the member and the novel, with a reading status and the time it was added. `POST /api/library` adds it, `PATCH /api/library/{novelId}` changes its status and `DELETE /api/library/{novelId}` removes it; the member always comes from the session, never from the path. A novel added without a status starts as `PLAN_TO_READ`. The following table gives the four statuses, in the order the app shows them (`core/ui/novel/ReadingStatus.kt`):

| Status | Label in the app | Told of new chapters |
|---|---|---|
| `PLAN_TO_READ` | **À lire** | yes |
| `READING` | **En cours** | yes |
| `PAUSED` | **En pause** | no |
| `COMPLETED` | **Terminé** | no |

The status matters beyond the label. When the ingestion stores chapters of a novel, the bell writes a line for each member whose entry is `READING` or `PLAN_TO_READ`. It finds them through the `entry` interface of the module (`LibraryEntryService.readerIdsAwaitingChapters`), and a paused or finished novel stays quiet. [Notifications](notifications.md) follows that line to the phone.

The app pages the library through `GET /api/library/items`, which filters by shelf, status, unread chapters and a search. It sorts in the orders of Mihon's library: by title, by total or unread chapters, by last read, last update, latest chapter or fetch date, by date added or at random. Each item carries its total and read chapters, so the covers show what is left to read without another call. The app keeps the first page of each tab it showed in `LibrarySnapshotStore`, a folder per account, so that a cold start draws the library before the network answers, and offline too.

## Shelves and categories

A category is a named shelf of a member's novels, a row of `categories` whose name is unique for its member. A novel may sit on several shelves, through `category_novel`, or on none. The shelves have an order of their own, the `position` added by `2026-12-05_shelf_order.sql`, which the member changes by dragging (`PUT /api/categories/order`) or sorts by name (`PUT /api/categories/by-name`). `GET /api/categories/summary` gives the shelves in that order with the count of each, the count of the whole library and the count of the novels on no shelf.

The app turns that summary into the tabs of the library. The first tab, **Par défaut** (Default), holds the novels on no shelf, or the whole library when the member has no shelf. The row of tabs hides when that tab is the only one, as in Mihon. A shelf only ever holds novels its member follows. Removing a novel from the library removes it from every shelf in the same transaction (`CategoryService.removeNovelFromAllCategories`). `2026-12-06_shelf_memberships.sql` ties each row of `category_novel` to the owner of its shelf, so that the database refuses a novel filed on another member's shelf.

Where a novel lands when it is added is a preference of the member, kept in `library_shelf_preference` and read through `GET /api/library/preferences`. The following list gives the three choices:

- `UNCATEGORIZED`, the default: the novel goes on no shelf.
- `ASK`, shown as **Toujours demander** (always ask): the app asks for the shelves each time.
- `CATEGORY`: the novel goes on the shelf the member chose.

The selection mode of the library files or removes many novels at once. `PUT /api/library/batch/categories` puts up to a hundred selected novels on some shelves and takes them off others in one transaction, and `PUT /api/library/batch/removals` removes them from the library. A batch is built from what the screen showed, which another device may have changed meanwhile. Each item therefore carries a `membershipVersion`, a fingerprint of its novel, its date added and its shelves, which the batch sends back. When the shelves of a selected novel moved since, the API refuses the batch with `409` and the code `STALE_SELECTION`, rather than overwrite a change the member did not see. The writes of one member take a lock on that member first, so that a batch and a single filing never interleave. The undo notice of the app replays the change with the versions the batch returned (`FilingUndo`), which keeps an undo from looking stale itself.

## Updates and new chapters

The Updates list, **Nouveautés**, shows the chapters that reached the library recently, the newest first, as Mihon's Updates tab does. `GET /api/updates` computes it on read from the library and the chapters. It takes the chapters published in the last three months in a novel of the library, after the member added that novel, so that a novel added today does not flood the list with its back catalogue. Each row says whether the chapter is read or bookmarked and how far the member went into it. The list loads whole, without pages, and stops at 500 chapters to keep a library of many busy novels light.

The chapters themselves come from the ingestion, which [Novel ingestion](ingestion.md) explains. The same arrival also writes a line in the bell of the members concerned, and may download the chapters on their phone when their download settings ask for it, as [Reading](reading.md#offline-chapters) explains. The app keeps the last Updates it loaded in `UpdatesSnapshotStore`, a folder per account, and draws them at once on a cold visit before the server answers.

## The Recents tab

The second tab of the app, **Récents** (Recents), gathers two lists under one bar: **Nouveautés** (Updates) and **Historique** (History), the reading history that [Reading](reading.md#progress) describes. It opens on Updates. A swipe or a tab moves between the two, as TachiyomiJ2K's Recents tab does, and the bar stays still while each page hands it its own actions. Both pages stay composed, so that each keeps its data, its scroll position, its selection and its search, and neither loads again when it comes back into view. History draws the page it kept on disk at once and asks the server only when it is first shown. [Navigation](../design/navigation.md) places this tab among the five of the app.
