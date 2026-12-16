package com.novelrealm.module.catalog.sheet;

import java.math.BigDecimal;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * What a report did to the work and the edition of its sheet.
 *
 * @param created  whether the report created the edition, and its work unless it joined the one the report named
 * @param added    the chapters the report added to the edition
 * @param chapters the chapters of the report as the edition holds them, each address once: the server id of each
 */
public record SheetReportResponse(
        Long novelId, Long editionId, boolean created, int added, List<ReportedChapterResponse> chapters) {

    /**
     * A chapter of the report, under the id the reader, the downloads and the comments know it by.
     *
     * @param address       its address at the source, relative to the site of the source
     * @param chapterNumber its ordinal within the edition, which the server gives
     * @param sourceNumber  the number the source gives it, null when it gives none
     */
    public record ReportedChapterResponse(
            Long id, String address, int chapterNumber, @Nullable BigDecimal sourceNumber) {}
}
