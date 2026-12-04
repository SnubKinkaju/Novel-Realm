package com.novelrealm.module.catalog.chapter;

/**
 * A run of the ingestion stored new chapters of a novel that had chapters already, published once per novel at the
 * end of its run. The first import of a novel publishes none: nobody followed it for its chapters yet.
 *
 * @param firstChapterId the lowest of the new chapters, where a reader resumes
 * @param chapterCount   the number of chapters the run stored
 */
public record ChaptersAddedEvent(Long novelId, Long firstChapterId, int chapterCount) {}
