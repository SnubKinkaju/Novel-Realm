---
status: proposed
date: 2026-08-02
decision-makers: the owner
---

# Anchor passages by block index and text hash

## Context and problem statement

Members react to a passage of a chapter, comment on it and quote it, and each of these annotations must stay on the paragraph it was written about. The chapters are not Novel Realm's own: the ingestion fetches them from their source ([record 0005](0005-keep-a-local-copy-of-the-novels-of-one-source.md)), and a chapter fetched again may gain, lose or reformat a few paragraphs. An anchor stored as a position alone then points at another text, and a comment that lands on the wrong paragraph says something its author never said. The question was how to store where an annotation stands so that it survives a new version of its chapter, or is known to be lost.

## Considered options

- A character offset in the whole chapter.
- The index of the block alone.
- A copy of the chapter for each version, each annotation pointing into its own.
- The index of the block with a hash of its text, and the text of a quote copied when it is taken.

## Decision outcome

Chosen option: "the index of the block with a hash of its text", because the hash recognises the paragraph wherever it moved. The copy keeps a quote readable even when its paragraph is gone.

A block is a non-blank line of the chapter, stripped of its surrounding spaces, and the API (`ChapterCatalogService.splitBlocks`) and the app (`readerBlocks`) split a chapter the same way. Each row of `passage_annotation` stores `block_index` and `text_hash`. The hash is the first 16 hexadecimal characters of the SHA-256 of the block, with its runs of spaces collapsed so that a reformatting of the source keeps the anchor. To place an anchor in the current version, the API tries the stored index, then the neighbours up to five blocks away on either side, then the whole chapter.

When the hash matches nowhere, the anchor is dead, and the annotation hangs nowhere rather than on the wrong paragraph. The reader counts the passage comments it lost (`orphanedComments`) and shows them at the end of the chapter (`OrphanedCommentsPanel`). A quote also copies its text into `quoted_text` when it is taken, and a quote over several paragraphs adds `end_block_index` and `quote_range_hash`.

### Consequences

- Good, because a chapter fetched again with a few paragraphs more or less keeps its comments, reactions and quotes on their text.
- Good, because a lost passage is never swapped for another: its comments move, visibly, to the end of the chapter.
- Good, because the collection of quotes stays readable when a chapter changes or disappears.
- Bad, because the rule that splits a chapter into blocks lives twice, in the API and in the app, and a change on one side alone shifts every index.
- Bad, because a paragraph edited at the source, even by one word, loses its anchor.
- Bad, because an anchor far from its stored index makes the API scan the whole chapter, once per anchor and per request.

### Confirmation

`ChapterCatalogServiceBlocksTest` and `PassageAnchorServiceTest` cover the split, the hash and the resolution of an anchor.

## More information

The model comes from the plan of the passage features (issue #41) in the planning canvas of the first version, `docs/novel-realm-plan.excalidraw`, which git history keeps. Its first migration is `db/migrations/2026-08-02_passage_annotation.sql`; multi-paragraph quotes came with `db/migrations/2026-12-04_quote_ranges.sql`. [Reading](../features/reading.md) describes how the reader places and shows the anchors.
