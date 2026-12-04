package com.novelrealm.module.catalog.chapter;

/** A number of chapters of one novel: all of them, or the ones a reader has read. */
public record NovelChapterCountProjection(Long novelId, long count) {}
