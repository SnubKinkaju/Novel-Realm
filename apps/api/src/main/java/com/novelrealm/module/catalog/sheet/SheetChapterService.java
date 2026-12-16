package com.novelrealm.module.catalog.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.edition.EditionChapterProjection;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionChapterService.EditionExtent;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.ReportedChapterRequest;
import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.module.catalog.sheet.SheetReportResponse.ReportedChapterResponse;
import com.novelrealm.platform.web.ApiException;

/**
 * The chapters a report adds to its edition, only ever added: the address of a chapter is its key, and the first
 * writer of an address keeps its place. One member's report is enough for a chapter to reach every member. The server
 * numbers the new chapters after the last one, in the order the report lists them, which is the order of the site,
 * oldest first, as Mihon keeps it. A new chapter the report lists before chapters the edition held is marked late: its
 * number comes after chapters it precedes, and the spoiler gate does not take it as read past them.
 */
@Service
class SheetChapterService {

    /** The chapters an edition may hold: a member who lies fills one edition at most. */
    static final int MAX_CHAPTERS_PER_EDITION = 20_000;

    private static final int TITLE_WIDTH = 255;
    private static final int NUMBER_SCALE = 2;

    private final EditionChapterService editionChapters;
    private final AttemptThrottleService throttle;

    SheetChapterService(EditionChapterService editionChapters, AttemptThrottleService throttle) {
        this.editionChapters = editionChapters;
        this.throttle = throttle;
    }

    /**
     * Adds to the edition the chapters of the report it does not hold, and answers each chapter of the report the
     * edition holds.
     *
     * @throws ApiException {@code EDITION_FULL} when the edition would hold more than
     *     {@value #MAX_CHAPTERS_PER_EDITION} chapters
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the member added too many chapters
     *     within the hour
     */
    @Transactional(propagation = Propagation.MANDATORY)
    AddedChapters add(EditionResponse edition, List<SheetChapterRequest> chapters, Long reporterId) {
        List<SheetChapterRequest> distinct = distinctByAddress(chapters);
        Map<String, EditionChapterProjection> held = new LinkedHashMap<>(editionChapters.chaptersAt(edition.id(),
                distinct.stream().map(SheetChapterRequest::address).toList()));
        List<SheetChapterRequest> fresh = distinct.stream().filter(chapter -> !held.containsKey(chapter.address()))
                .toList();
        Map<String, Long> added = new LinkedHashMap<>();

        if (!fresh.isEmpty()) {
            EditionExtent extent = editionChapters.extentOf(edition.id());

            if (extent.chapters() + fresh.size() > MAX_CHAPTERS_PER_EDITION) {
                throw new ApiException(CatalogErrorKind.EDITION_FULL);
            }

            throttle.requireSheetChaptersAllowed(reporterId, fresh.size());

            for (EditionChapterProjection chapter : editionChapters.insert(edition.novelId(), edition.id(),
                    numbered(distinct, fresh, extent.lastOrdinal()), reporterId)) {
                held.put(chapter.address(), chapter);
                added.put(chapter.address(), chapter.id());
            }
        }

        return new AddedChapters(answerOf(distinct, held), added);
    }

    /**
     * The chapters of the report, each address once, the first kept, their title and number fit for their columns, and
     * a publication date to come taken as now.
     */
    private static List<SheetChapterRequest> distinctByAddress(List<SheetChapterRequest> chapters) {
        Map<String, SheetChapterRequest> byAddress = new LinkedHashMap<>();
        Instant now = Instant.now();

        for (SheetChapterRequest chapter : chapters) {
            Instant publishedAt = chapter.publishedAt();

            byAddress.putIfAbsent(chapter.address(), new SheetChapterRequest(chapter.address(), titleOf(chapter),
                    scaled(chapter.number()), publishedAt != null && publishedAt.isAfter(now) ? now : publishedAt));
        }

        return List.copyOf(byAddress.values());
    }

    /**
     * The new chapters in the order of the report, numbered after the last stored one, each marked late when the report
     * lists after it a chapter the edition held.
     */
    private static List<ReportedChapterRequest> numbered(
            List<SheetChapterRequest> reported, List<SheetChapterRequest> fresh, int lastOrdinal) {
        Set<String> freshAddresses = new HashSet<>();
        fresh.forEach(chapter -> freshAddresses.add(chapter.address()));
        Set<String> late = new HashSet<>();
        boolean heldAfter = false;

        for (SheetChapterRequest chapter : reported.reversed()) {
            if (!freshAddresses.contains(chapter.address())) {
                heldAfter = true;
            } else if (heldAfter) {
                late.add(chapter.address());
            }
        }

        int next = lastOrdinal + 1;
        List<ReportedChapterRequest> numbered = new ArrayList<>(fresh.size());

        for (SheetChapterRequest chapter : fresh) {
            numbered.add(new ReportedChapterRequest(next++, Objects.requireNonNullElse(chapter.name(), ""),
                    chapter.number(), chapter.address(), chapter.publishedAt(), late.contains(chapter.address())));
        }

        return numbered;
    }

    /** Each chapter of the report as the edition holds it now, in the order of the report. */
    private static List<ReportedChapterResponse> answerOf(
            List<SheetChapterRequest> reported, Map<String, EditionChapterProjection> held) {
        List<ReportedChapterResponse> answer = new ArrayList<>(reported.size());

        for (SheetChapterRequest chapter : reported) {
            EditionChapterProjection row = held.get(chapter.address());

            if (row != null) {
                answer.add(new ReportedChapterResponse(
                        row.id(), chapter.address(), row.chapterNumber(), row.sourceNumber()));
            }
        }

        return answer;
    }

    private static String titleOf(SheetChapterRequest chapter) {
        String name = Objects.requireNonNullElse(chapter.name(), "").strip();

        return name.length() > TITLE_WIDTH ? name.substring(0, TITLE_WIDTH) : name;
    }

    private static @Nullable BigDecimal scaled(@Nullable BigDecimal number) {
        return number == null ? null : number.setScale(NUMBER_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * The chapters of a report as the edition holds them.
     *
     * @param chapters each chapter of the report the edition holds, in the order of the report
     * @param added    the id of each chapter the report added, by its address, in the order of the report
     */
    record AddedChapters(List<ReportedChapterResponse> chapters, Map<String, Long> added) {}
}
