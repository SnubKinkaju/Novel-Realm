package com.novelrealm.module.discussion.message;

/** The table a discussion message lives in: its id is unique within that table only. */
public enum SourceKind {
    /** A message under a chapter, in {@code chapter_comment}. */
    CHAPTER_COMMENT,
    /** A message on a passage, in {@code passage_annotation} with the kind {@code COMMENT}. */
    PASSAGE_COMMENT,
}
