package com.novelrealm.module.catalog.sheet;

import java.math.BigDecimal;
import java.util.List;

/**
 * A report added chapters past the latest one of an edition that had chapters already: news for its readers. At most
 * one per report, and none for a report that adds more than 20 of them past the latest, which fills a list rather
 * than follows it.
 *
 * @param firstChapterId the lowest of the new chapters, where a reader resumes
 * @param numbers        the numbers of the new chapters, in reading order
 * @param reporterId     the member who reported them, who knows of them already
 */
public record ChaptersReportedEvent(
        Long novelId, Long editionId, Long firstChapterId, List<BigDecimal> numbers, Long reporterId) {}
