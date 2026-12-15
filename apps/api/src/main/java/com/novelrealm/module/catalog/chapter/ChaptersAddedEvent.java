package com.novelrealm.module.catalog.chapter;

/**
 * A run of the ingestion stored new chapters of an edition that had chapters already, published once per edition at
 * the end of its run. The first import of an edition publishes none: nobody followed it for its chapters yet.
 *
 * @param novelId        the work of the edition
 * @param editionId      the edition that grew, whose readers the chapters concern
 * @param firstChapterId the lowest of the new chapters, where a reader resumes
 * @param chapterCount   the number of chapters the run stored
 */
public record ChaptersAddedEvent(Long novelId, Long editionId, Long firstChapterId, int chapterCount) {}
