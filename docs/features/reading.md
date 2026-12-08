# Reading

The reader is the heart of Novel Realm: a member opens a chapter, reads it from where they stopped and finds in its margin what other members said about each paragraph. This page explains how a chapter reaches the screen and how the progress of a reader survives the loss of the network. It then explains how a comment stays attached to its paragraph when the chapter changes, and how the spoiler gate protects a member from a chapter they have not read. The reader with its discussions lives in the Android app (`feature/reader`); the web site reads chapters and saves progress through the same endpoints, without the discussions.

## Chapters and blocks

A chapter is stored whole, as the `content` of its row in `chapters`, and served by the `catalog` module. `GET /api/chapters/novel/{novelId}` lists the chapters of a novel without their text, and `GET /api/chapters/{id}` returns one chapter with its text. Both answers carry an ETag through `ChapterRevalidationConfig`, and the clients keep a chapter and ask for it again with its ETag. A chapter read again then costs a `304`, while a chapter that the ingestion edited shows at once.

The reader does not work on the text as one string but on its blocks. A block is a non-blank line of the content, stripped of its surrounding spaces, and its index is its rank in the chapter. `ChapterCatalogService.splitBlocks` cuts the text on the API side, and `readerBlocks` in `core/ui/readertext/ReaderBlocks.kt` cuts it in the app with the same whitespace rules, so that a block index names the same paragraph on both sides. Everything a member attaches to a paragraph, a comment, a reaction or a quote, names it by its block index.

A block also has a hash: the first 16 hexadecimal characters of the SHA-256 of its text, with its runs of spaces collapsed, computed by `ChapterCatalogService.hashBlock`. The index says where a paragraph was; the hash says which paragraph it was. The pair is the anchor of a passage, explained in [Passage anchors](#passage-anchors).

## Progress

The progress of a member is kept per chapter in `chapter_progress`, owned by the `reading` module. A row says whether the chapter is read, the position in it as a percentage and the time of the latest change (`read_at`). It also keeps the times the chapter was last opened and last finished (`last_opened_at`, `last_finished_at`, added by `2026-12-07_chapter_reading_dates.sql`). The reader tells the API three things as the member reads. Opening a chapter calls `PUT /api/progress/chapters/{chapterId}/open`. Scrolling calls `PUT /api/progress/chapters/{chapterId}/position` with the percentage, once the reader moved at least three points since the last save. Reaching the end calls `PUT /api/progress/chapters/{chapterId}/finish`, which marks the chapter read and sets its position to 100; moving back afterwards never marks it unread.

The app shows a chapter as a lazy list, one item per block between the heading and the end of the chapter with its discussion, and composes only the paragraphs near the screen. Its position is therefore a share of the text, not of pixels: the characters above the first line on screen, over those above it once the end of the text reaches the bottom of the screen, so that the percentage still reaches 100 as the end comes into view. `ChapterOffsets` turns a percentage into a block and an offset in it, and the page opens on that line in its first frame, the layouts of paragraphs never composed being measured on demand. The web site, and the app before the list, saved the share of the page scrolled instead. The app keeps in `TextPositionStore` the percentage it wrote for each chapter: a saved position that differs from it was written elsewhere, and the app converts it once, from the height `ChapterHeights` estimates for each block, to the line it named. A rotation or the death of the process keeps the first line on screen, not its pixels, so that the same line shows again in a window of another width.

The rest of the product reads from that one table. The history is every row of a member's progress, the latest first or by novel (`GET /api/history`), and has no table of its own: clearing the history deletes that progress. The resume buttons of the library read `last_opened_at` (`GET /api/progress/resume`), the reading stats of a profile read `last_finished_at` and the chapter list of a novel shows which chapters are read. A member can also mark chapters read or unread by hand, one at a time or in a batch (`PUT /api/progress/chapters/batch`, `PUT /api/reading/novels/{novelId}/chapters/read`). Bookmarks of chapters live beside the progress, in `chapter_favorite`, and the display options of a chapter list in `chapter_list_view`.

The app records every change on screen at once and sends it in the background, so that a reader in a tunnel loses nothing. `ProgressRepository` sends each opening, position and finish. When the call fails for want of a network, or with a `401` from an expired token, it keeps the change in `PendingProgressStore` and answers as if it had succeeded. The store keeps one entry per chapter and per account: a later position replaces an earlier one, and a finish outlives the positions that follow it. Whenever the list stops being empty, `OfflineComponents` schedules `ProgressSyncWorker`, a WorkManager job that waits for a connected network and calls `ProgressRepository.sendPending`. That pass sends the openings first, as the reader made them, removes each entry the server took, drops one the server refuses for good and retries later when the network or the server fails again.

The following diagram shows a position saved without a network, then delivered by the worker:

```mermaid
sequenceDiagram
  accTitle: Sync of the reading progress
  accDescr: The reader screen saves a position through ProgressRepository. Without a network the change waits in PendingProgressStore, and ProgressSyncWorker sends it once the network is back, the openings first.
  actor Reader
  participant Screen as Reader screen
  participant Repository as ProgressRepository
  participant Store as PendingProgressStore
  participant Worker as ProgressSyncWorker
  participant API as API, reading module
  Reader->>Screen: Scrolls three points further
  Screen->>Repository: savePosition(chapterId, percent)
  Repository->>API: PUT /api/progress/chapters/{chapterId}/position
  alt Network up
    API-->>Repository: 200 with the saved progress
    Repository->>Store: positionSent(chapterId)
  else No network, or 401
    API-->>Repository: Connection failure
    Repository->>Store: positioned(chapterId, percent)
    Store-)Worker: The list is not empty, schedule the work
    Note over Worker: Waits for a connected network
    Worker->>Repository: sendPending()
    Repository->>API: Openings first, then finishes and positions
    API-->>Repository: 200 or 204
    Repository->>Store: delivered(entry)
  end
```

The list belongs to the account that made it. A sign-out hides it, the next member of the phone never sends it and the account finds it again at its next sign-in, which [The Android app](../architecture/mobile.md#data-of-each-account) explains for every store of the app.

## Passage anchors

The following drawing shows a chapter as the reader splits it into blocks, and what members attach to those blocks:

![A chapter page split into four numbered blocks. Block 0 carries a comment mark that opens its comment thread, block 1 a count of reactions, and block 2 a selected sentence whose anchor holds the block index, the text hash and the start and end offsets, and which is copied into a quote. Below the last block, a count of comments without a passage sits above the comments on the whole chapter.](../assets/diagrams/reader-anatomy.excalidraw.svg)

A comment and a reaction stand on a whole block. Under a paragraph, on the right, the reader shows the three most frequent emoji put on it, stacked, with their total, and a mark with its count of comments that opens the thread of the block. A quote stands on a selection: besides the block index and the hash, it keeps the offsets where the selection starts and ends in the block, counted in UTF-16 code units with the end excluded. Under the last block, the count of the comments whose passage is gone comes before the comments on the whole chapter.

A comment, a reaction or a quote on a paragraph is a row of `passage_annotation`, whose `kind` is `COMMENT`, `REACTION` or `QUOTE` (the schema also accepts `HIGHLIGHT`, which no endpoint writes). Each row keeps the anchor of its paragraph: the block index and the text hash of [Chapters and blocks](#chapters-and-blocks). The index alone would be enough if a chapter never changed, but the ingestion may store a chapter again with a paragraph more or less, and every index after it shifts. The hash finds the paragraph again wherever it moved, or tells that it is gone, which [record 0003](../decisions/0003-anchor-passages-by-block-index-and-text-hash.md) explains.

The client only names the block it displays. The API checks that the block exists (`PassageAnchorService.ChapterAnchors.requireAnchor`) and computes the hash itself, so that a message never lands on a paragraph the client imagined. When it reads the anchors back, it resolves each one on the current text of the chapter, once per anchor and per request, with `ChapterCatalogService.resolveBlock`. The following flowchart shows that resolution:

```mermaid
flowchart TD
  accTitle: Resolution of a passage anchor
  accDescr: A stored anchor is looked for at its stored index, then among the five blocks on each side, nearer first, then anywhere in the chapter. When its hash matches nowhere, the anchor is dead.
  stored(["Stored anchor: block index and text hash"]) --> split["Split the current text into blocks"]
  split --> same{"Hash of the block at the stored index matches?"}
  same -- yes --> alive(["Alive at the stored index"])
  same -- no --> near{"Matches within five blocks, nearer first?"}
  near -- yes --> moved(["Alive at the neighbour"])
  near -- no --> anywhere{"Matches anywhere in the chapter?"}
  anywhere -- yes --> first(["Alive at the first match"])
  anywhere -- no --> dead(["Dead"])
  dead --> orphan["A comment is counted as orphaned, a reaction is dropped"]
```

The anchor is resolved, never rewritten: the row keeps the index and the hash it was written with, and every reading moves it onto the current text. When the hash matches nowhere, the API prefers losing the passage to pointing at a text that is not the original. When the chapter opens, one call to `GET /api/chapters/{chapterId}/activity` returns the comments and reactions of every live block and the count of the comments whose passage is gone. The reader shows that count at the end of the chapter (`OrphanedCommentsPanel`). The reactions of a dead passage are dropped, since they have nothing left to point at.

A quote may cover several paragraphs. It then runs from a start offset in its first block to an end offset in its last block (`end_block_index`, added by `2026-12-04_quote_ranges.sql`), and keeps a hash of the whole range in `quote_range_hash`. Such a quote resolves to the place where the sequence of block hashes matches again, the nearest to its stored index. Its text is copied into `quoted_text` when it is captured, so that a quote stays readable even once its passage is gone. Only the button that leads back to the passage needs the anchor.

## The spoiler gate

What a member writes about a chapter can give away its story, and the readers behind should not stumble on it. One SQL function, `spoiler_open(viewer, author, chapter, marked)`, created by `2026-12-08_13_spoiler_gate.sql`, decides for every place where such a text shows outside the reader. These places are the posts of the feed, the comments of a public profile, the chapters and quotes shared in a direct message and the excerpts of the bell. Keeping the rule in the database lets each of these queries filter or veil a whole page at once, and keeps one definition for all of them, as [record 0004](../decisions/0004-gate-spoilers-by-reading-progress.md) explains.

The gate is always open for a text about no chapter, for its author and for a viewer who has read that chapter or a later one of its novel. Otherwise, a text its author marked as a spoiler stays closed. An unmarked text follows the viewer's spoiler mode, `social_preference.spoiler_mode`, which a member chooses in the reader settings under **Masquer les spoilers** (hide spoilers). The following table gives the three modes:

| Mode | Label in the app | An unmarked text about a chapter the viewer has not read |
|---|---|---|
| `READING`, the default | **Selon ma lecture** | Open on a novel the viewer has not started, closed on a novel they are reading |
| `ALWAYS` | **Toujours** | Always closed |
| `NEVER` | **Jamais** | Always open |

A closed text is veiled, not removed: the page keeps its room and its book, and the viewer can reveal it with one tap, which calls a reveal endpoint such as `POST /api/social/posts/{id}/reveal`. Inside the reader, the discussion of a chapter is shown to whoever opened that chapter, so the gate does not apply there. A passage comment or a quote can still carry its author's spoiler mark, which the gate reads wherever it shows elsewhere.

## Offline chapters

A member can download chapters to read them without a network. `DownloadRepository` keeps a queue, which `DownloadWorker` runs in WorkManager three chapters at a time, with its progress in a notification (`DownloadNotifier`) and buttons to pause, resume or cancel it. The queue checks the network itself (`DownloadNetwork`), on Wi-Fi only by default, and says in the queue and in the notification why it waits. A chapter that fails several times stays in error until the queue resumes. The queue and its settings follow Mihon's downloader closely, from which these classes are adapted.

A downloaded chapter is a file, `<chapterId>.json` in a folder per novel, holding the chapter as the API returns it, under the folder of the account that downloaded it. `ChapterRepository` reads a downloaded chapter from the device first, and falls back to the downloaded list of a novel when the server cannot be reached. The download settings can delete a chapter once it is read and download the chapters a push announces for a novel of the library. They can also switch the app to **Téléchargés uniquement** (downloaded only), where the library and the novel pages show only what is on the device and a strip says so. [The Android app](../architecture/mobile.md#offline-and-cache) explains how these files sit beside the other caches of the app.

## Reader settings

The reader has its own settings, independent of the theme of the app, and they belong to the account. The app stores them in the `preferences` object of the account through `RemotePreferencesCodec`, so that a change on the phone applies everywhere. The web site writes some keys of its own in the same object, which the app keeps untouched. The themes of the reader page (**Clair**, **Sépia**, **Sombre**, **Noir profond**) and their colours belong to the [design system](../design/design-system.md). The following table gives the other settings, as `ReaderPreferences` defines them:

| Setting | Range | Default |
|---|---|---|
| Font | sans serif, serif, monospace (the system families) | sans serif |
| Font size | 14 to 30 sp | 17 sp |
| Line height | 1.3 to 2.4 times the font size | 1.6 |
| Space between paragraphs | 0.4 to 2.4 em | 1.0 em |
| Side margin (app only) | 0 to 40 dp | 20 dp |
| Justified text | on or off | off |
| Keep the screen on (app only) | on or off | on |
| Full screen, the bars coming back on a tap (app only) | on or off | on |
| Comments in the text: marks in the margin of commented paragraphs and their threads | on or off | on |
| Reactions under paragraphs: emoji chips and the quick reaction bar | on or off | on |

The comments and the reactions are two separate settings, so that a reader may keep one without the other. The spoiler mode of [The spoiler gate](#the-spoiler-gate) sits in the same screen, under **Discussions**, though the server keeps it with the social preferences of the member.
