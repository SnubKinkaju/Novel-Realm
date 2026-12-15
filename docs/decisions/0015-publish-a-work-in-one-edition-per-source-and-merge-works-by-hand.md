---
status: proposed
date: 2026-12-14
decision-makers: the owner
---

# Publish a work in one edition per source and merge works by hand

## Context and problem statement

When the phone reads the sites ([record 0014](0014-read-the-chapters-on-the-device-and-keep-the-community-on-the-server.md)), one book shows up on several sites, in several languages, at addresses that share nothing and with chapters numbered each in its own way. The server needs a key for what members report, and a single place where the reviews, the library entries and the discussions of a book meet. A wrong join would put the comments of one book under another, while no join at all splits the readers of a book between its sites. The question was how the catalogue holds a book read on several sources, and who decides that two of them are the same book.

## Considered options

- One novel per page of a source, never joined, as Mihon keeps one entry per source.
- Works with editions, the server joining the editions of a book by itself, from the titles, the alternative titles or external title databases such as AniList or MangaUpdates.
- Works with one edition per source, a new work at the first report of a page, and a merge of two works made by an administrator.

## Decision outcome

Chosen option: "works with one edition per source and a manual merge", because a report can never join two books by mistake, and a merge happens only when a person has seen that both are the same book.

A row of `novels` is a work, and a row of `novel_editions` is the work as one source publishes it, at one address and in one language, the pair of the source and the address being unique. The first report of a page creates its work and its edition. A chapter belongs to one edition, numbered by an ordinal unique within that edition, while `source_number` keeps the number of the source, decimals included. A library entry names the edition the member reads, and the migration of the app moves it to another edition with `PUT /api/library/{novelId}/edition`, as [Migration](../features/migration.md) explains. An administrator merges two works with `POST /api/admin/works/merge`: the editions of the absorbed work move with their chapters, each module moves what it holds in the same transaction, `work_merge` keeps the merge, and the reads by the absorbed id follow it, as [Merge two works](../runbooks/merge-two-works.md) shows. The server stores no alternative title and suggests no merge.

### Consequences

- Good, because a false or mistaken report creates or touches only its own edition, never the work of another book.
- Good, because once merged, a book gathers its reviews, its comments and its readers, and the counts of a member read one edition so that the same story is not counted twice.
- Good, because a chapter with a decimal number, which the ingestion of [record 0005](0005-keep-a-local-copy-of-the-novels-of-one-source.md) skipped, has its place.
- Bad, because until an administrator merges them, the same book on two sites splits its reviews, its comments and its readers.
- Bad, because a merge cannot be undone, and only the reads follow an absorbed id: a write by that id fails until the app loads the novel again.
- Bad, because two editions number their chapters differently, so a migration carries the reading chapter by chapter along a map of numbers.

### Confirmation

`EditionServiceTest` and `SheetEditionServiceTest` hold the editions and the work a report creates, `WorkMergeServiceTest`, `WorkMergeGateTest` and the merge listeners of each module hold the merge, and `LibraryEditionMoveGateTest` the move of an entry to another edition.

## More information

Works and editions came with `db/migrations/2026-12-14_21_works_and_editions.sql`, the merge with `db/migrations/2026-12-14_25_work_merge.sql`. The owner settled on 2026-12-14 that the merge is made through the API only, with no screen, and that no title database nor merge suggestion helps it. [The data model](../architecture/data.md#catalogue) describes the tables. Revisit when the merges by hand no longer keep up with the reports.
