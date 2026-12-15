package com.novelrealm.module.catalog.sheet;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionChapterProjection;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.ReportedChapterRequest;
import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.module.catalog.sheet.SheetReportResponse.ReportedChapterResponse;
import com.novelrealm.platform.web.ApiException;

/**
 * The chapters a report adds to its edition, only ever added: the address of a chapter is its key, and the first
 * writer of an address keeps its place. A chapter stored before the reports, without an address, takes the address of
 * the reported chapter of the same number rather than being stored twice. The server numbers the new chapters after
 * the last one, in the order the report lists them, which is the order of the site, oldest first, as Mihon keeps it. A
 * new chapter the report lists before chapters the edition held is marked late: its number comes after chapters it
 * precedes. In the edition of a work the ingestion imported before any report stored a chapter there, the ingestion
 * alone stores and numbers the chapters: a report only answers those the edition holds. Every other edition, a page of
 * that source the ingestion has not imported included, takes its chapters from the reports.
 *
 * <p>A member may lie, so the word of one member stands alone only for the edition they created. A chapter another
 * member adds stays theirs, unconfirmed, until a second member lists it as they did: until then it announces nothing,
 * moves neither the count nor the latest number of the edition, and reaches no other member's news, and a member adds
 * at most {@value #MAX_UNCONFIRMED_PER_MEMBER} of them to an edition. A second member who lists it under another title
 * or number makes it theirs, as they listed it, until a third one agrees.
 */
@Service
class SheetChapterService {

    /** The chapters an edition may hold, those another member alone vouches for left out. */
    static final int MAX_CHAPTERS_PER_EDITION = 20_000;

    /** The chapters a member may add alone to an edition another member created. */
    static final int MAX_UNCONFIRMED_PER_MEMBER = 2_000;

    /** Past this many new chapters, a report fills a list rather than follows it, and announces nothing. */
    static final int MAX_NEWS = 20;

    private static final int TITLE_WIDTH = 255;
    private static final int NUMBER_SCALE = 2;

    private final EditionChapterService editionChapters;
    private final EditionService editions;
    private final ChapterIndexService chapterIndex;
    private final AttemptThrottleService throttle;
    private final ApplicationEventPublisher events;

    SheetChapterService(EditionChapterService editionChapters, EditionService editions,
            ChapterIndexService chapterIndex, AttemptThrottleService throttle, ApplicationEventPublisher events) {
        this.editionChapters = editionChapters;
        this.editions = editions;
        this.chapterIndex = chapterIndex;
        this.throttle = throttle;
        this.events = events;
    }

    /**
     * Adds to the edition the chapters of the report it does not hold, confirms or revises those another member alone
     * vouched for, and answers each chapter of the report.
     *
     * @throws ApiException {@code EDITION_FULL} when the edition would hold more than
     *     {@value #MAX_CHAPTERS_PER_EDITION} chapters, or the member more than {@value #MAX_UNCONFIRMED_PER_MEMBER}
     *     chapters of an edition on their word alone
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the member added too many chapters
     *     within the hour
     */
    @Transactional(propagation = Propagation.MANDATORY)
    SheetReportResponse add(SheetEditionService.ReportedEdition reported, List<SheetChapterRequest> chapters,
            Long reporterId) {
        EditionResponse edition = reported.edition();
        List<EditionChapterProjection> stored = editionChapters.chaptersOf(edition.id());
        List<SheetChapterRequest> distinct = distinctByAddress(chapters);
        Plan plan = planOf(stored, distinct, reporterId);

        if (reported.ingested()) {
            return answerKnown(reported, stored, distinct, plan);
        }

        Long unconfirmedBy = reported.byCreator() ? null : reporterId;
        requireRoom(stored, plan, unconfirmedBy, reporterId);

        if (!plan.fresh().isEmpty()) {
            throttle.requireSheetChaptersAllowed(reporterId, plan.fresh().size());
        }

        List<EditionChapterProjection> inserted = editionChapters.addReportedChapters(
                edition.novelId(), edition.id(), numbered(stored, distinct, plan), unconfirmedBy);
        editionChapters.linkReportedChapters(edition.id(), plan.links());
        editionChapters.confirmReportedChapters(edition.id(),
                plan.confirmed().stream().map(EditionChapterProjection::id).toList());
        editionChapters.reviseReportedChapters(edition.id(), plan.revisions(), unconfirmedBy);

        List<EditionChapterProjection> held = heldAfter(stored, plan, inserted, unconfirmedBy);
        recordFreshness(edition, held, distinct, reporterId);

        if (!inserted.isEmpty() || !plan.links().isEmpty() || !plan.revisions().isEmpty()) {
            chapterIndex.forgetAfterCommit(edition.novelId());
        }

        announce(edition, stored, held, plan, inserted, reporterId);

        return new SheetReportResponse(edition.novelId(), edition.id(), reported.created(), inserted.size(),
                answerOf(distinct, held));
    }

    /**
     * The chapters of a report on an edition the ingestion stores: it adds none and numbers none, and leaves the
     * freshness of the edition, which the ingestion records from the source. It gives their address to the chapters
     * the edition holds without one, and answers those the edition holds.
     */
    private SheetReportResponse answerKnown(SheetEditionService.ReportedEdition reported,
            List<EditionChapterProjection> stored, List<SheetChapterRequest> distinct, Plan plan) {
        EditionResponse edition = reported.edition();
        editionChapters.linkReportedChapters(edition.id(), plan.links());

        if (!plan.links().isEmpty()) {
            chapterIndex.forgetAfterCommit(edition.novelId());
        }

        return new SheetReportResponse(edition.novelId(), edition.id(), reported.created(), 0,
                answerOf(distinct, List.copyOf(linkedAfter(stored, plan).values())));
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
     * Which chapters are new, which stored ones, without an address, they give theirs to, and which stored ones that
     * another member alone vouched for the report confirms or revises.
     */
    private static Plan planOf(
            List<EditionChapterProjection> stored, List<SheetChapterRequest> reported, Long reporterId) {
        Map<String, EditionChapterProjection> known = byAddress(stored);
        Map<BigDecimal, EditionChapterProjection> unlinked = new TreeMap<>();
        stored.stream().filter(chapter -> chapter.address() == null)
                .forEach(chapter -> unlinked.putIfAbsent(chapter.orderNumber(), chapter));

        Plan plan = new Plan(new ArrayList<>(), new HashMap<>(), new ArrayList<>(), new ArrayList<>(), new HashMap<>());

        for (SheetChapterRequest chapter : reported) {
            EditionChapterProjection held = known.get(chapter.address());

            if (held != null) {
                weigh(held, chapter, reporterId, plan);

                continue;
            }

            BigDecimal number = chapter.number();
            EditionChapterProjection linked = number == null ? null : unlinked.remove(number);

            if (linked == null) {
                plan.fresh().add(chapter);
            } else {
                plan.links().put(linked.id(), asStored(linked.chapterNumber(), chapter, linked.listedLate()));
                plan.linked().add(linked.at(chapter.address()));
            }
        }

        return plan;
    }

    /**
     * What the report does to a chapter the edition holds at its address: another member alone vouched for it, and the
     * report confirms it when it lists it as they did, else revises it.
     */
    private static void weigh(
            EditionChapterProjection held, SheetChapterRequest chapter, Long reporterId, Plan plan) {
        Long vouching = held.unconfirmedBy();

        if (vouching == null || vouching.equals(reporterId)) {
            return;
        }

        if (held.title().equals(chapter.name()) && sameNumber(held.sourceNumber(), chapter.number())) {
            plan.confirmed().add(held);
        } else {
            plan.revisions().put(held.id(), asStored(held.chapterNumber(), chapter, held.listedLate()));
        }
    }

    /**
     * The edition can take the chapters the report adds or makes its member's: the chapters it holds, but those another
     * member alone vouches for, stay within {@value #MAX_CHAPTERS_PER_EDITION}, and a member who did not create it adds
     * at most {@value #MAX_UNCONFIRMED_PER_MEMBER} on their word alone.
     */
    private static void requireRoom(List<EditionChapterProjection> stored, Plan plan, @Nullable Long unconfirmedBy,
            Long reporterId) {
        long trusted = stored.stream().filter(EditionChapterProjection::confirmed).count();
        long own = stored.stream().filter(chapter -> reporterId.equals(chapter.unconfirmedBy())).count();
        long alone = own + plan.revisions().size() + plan.fresh().size();

        if (trusted + plan.confirmed().size() + alone > MAX_CHAPTERS_PER_EDITION
                || (unconfirmedBy != null && alone > MAX_UNCONFIRMED_PER_MEMBER)) {
            throw new ApiException(CatalogErrorKind.EDITION_FULL);
        }
    }

    /**
     * The new chapters in the order of the report, numbered after the last stored one, each marked late when the report
     * lists after it a chapter the edition held.
     */
    private static List<ReportedChapterRequest> numbered(
            List<EditionChapterProjection> stored, List<SheetChapterRequest> reported, Plan plan) {
        Set<String> fresh = plan.fresh().stream().map(SheetChapterRequest::address).collect(Collectors.toSet());
        Set<String> late = new HashSet<>();
        boolean heldAfter = false;

        for (SheetChapterRequest chapter : reported.reversed()) {
            if (!fresh.contains(chapter.address())) {
                heldAfter = true;
            } else if (heldAfter) {
                late.add(chapter.address());
            }
        }

        int next = stored.stream().mapToInt(EditionChapterProjection::chapterNumber).max().orElse(0) + 1;
        List<ReportedChapterRequest> numbered = new ArrayList<>(plan.fresh().size());

        for (SheetChapterRequest chapter : plan.fresh()) {
            numbered.add(asStored(next++, chapter, late.contains(chapter.address())));
        }

        return numbered;
    }

    /** The stored chapters by their id, those the report links at their new address. */
    private static Map<Long, EditionChapterProjection> linkedAfter(List<EditionChapterProjection> stored, Plan plan) {
        Map<Long, EditionChapterProjection> byId = new LinkedHashMap<>();
        stored.forEach(chapter -> byId.put(chapter.id(), chapter));
        plan.linked().forEach(chapter -> byId.put(chapter.id(), chapter));

        return byId;
    }

    /** The chapters of the edition once the report is stored, as the edition holds them. */
    private static List<EditionChapterProjection> heldAfter(List<EditionChapterProjection> stored, Plan plan,
            List<EditionChapterProjection> inserted, @Nullable Long unconfirmedBy) {
        Map<Long, EditionChapterProjection> byId = linkedAfter(stored, plan);
        plan.confirmed().forEach(chapter -> byId.put(chapter.id(), chapter.asConfirmed()));
        plan.revisions().forEach((id, chapter) -> byId.computeIfPresent(id,
                (key, held) -> held.revised(chapter.title(), chapter.sourceNumber(), unconfirmedBy)));
        inserted.forEach(chapter -> byId.put(chapter.id(), chapter));

        return List.copyOf(byId.values());
    }

    /**
     * Records what the edition holds that more than one member's word stands for, the date of the latest of those
     * chapters the report lists, and that its member checked the source.
     */
    private void recordFreshness(EditionResponse edition, List<EditionChapterProjection> held,
            List<SheetChapterRequest> reported, Long reporterId) {
        List<EditionChapterProjection> confirmed = held.stream().filter(EditionChapterProjection::confirmed).toList();
        Set<String> confirmedAddresses = confirmed.stream().map(EditionChapterProjection::address)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        BigDecimal latest = latestNumber(confirmed).orElse(null);
        Instant lastChapterAt = reported.stream()
                .filter(chapter -> confirmedAddresses.contains(chapter.address()))
                .map(SheetChapterRequest::publishedAt).filter(Objects::nonNull)
                .max(Comparator.naturalOrder()).orElse(null);

        editions.recordReportedFreshness(edition.id(),
                new SourceFreshnessProjection(confirmed.size(), latest, lastChapterAt), reporterId);
    }

    /**
     * The news of the report: the chapters it made confirmed, by adding them on the word of the member who created the
     * edition or by confirming another member's, past the latest confirmed one the edition held, when it held some. A
     * chapter listed late is no news.
     */
    private void announce(EditionResponse edition, List<EditionChapterProjection> stored,
            List<EditionChapterProjection> held, Plan plan, List<EditionChapterProjection> inserted, Long reporterId) {
        Optional<BigDecimal> previous =
                latestNumber(stored.stream().filter(EditionChapterProjection::confirmed).toList());

        if (previous.isEmpty()) {
            return;
        }

        Set<Long> madeConfirmed = Stream.concat(inserted.stream(), plan.confirmed().stream())
                .map(EditionChapterProjection::id).collect(Collectors.toSet());
        List<EditionChapterProjection> news = held.stream()
                .filter(chapter -> madeConfirmed.contains(chapter.id()) && chapter.confirmed() && !chapter.listedLate())
                .filter(chapter -> chapter.orderNumber().compareTo(previous.get()) > 0)
                .sorted(Comparator.comparing(EditionChapterProjection::orderNumber))
                .toList();

        if (news.isEmpty() || news.size() > MAX_NEWS) {
            return;
        }

        events.publishEvent(new ChaptersReportedEvent(edition.novelId(), edition.id(), news.getFirst().id(),
                news.stream().map(EditionChapterProjection::orderNumber).toList(), reporterId));
    }

    /** Each chapter of the report as the edition holds it now, in the order of the report. */
    private static List<ReportedChapterResponse> answerOf(
            List<SheetChapterRequest> reported, List<EditionChapterProjection> held) {
        Map<String, EditionChapterProjection> rows = byAddress(held);
        List<ReportedChapterResponse> answer = new ArrayList<>(reported.size());

        for (SheetChapterRequest chapter : reported) {
            EditionChapterProjection row = rows.get(chapter.address());

            if (row != null) {
                answer.add(new ReportedChapterResponse(
                        row.id(), chapter.address(), row.chapterNumber(), row.sourceNumber()));
            }
        }

        return answer;
    }

    private static Optional<BigDecimal> latestNumber(List<EditionChapterProjection> chapters) {
        return chapters.stream().map(EditionChapterProjection::orderNumber).max(Comparator.naturalOrder());
    }

    private static Map<String, EditionChapterProjection> byAddress(List<EditionChapterProjection> chapters) {
        Map<String, EditionChapterProjection> byAddress = new HashMap<>();

        for (EditionChapterProjection chapter : chapters) {
            String address = chapter.address();

            if (address != null) {
                byAddress.putIfAbsent(address, chapter);
            }
        }

        return byAddress;
    }

    private static ReportedChapterRequest asStored(int ordinal, SheetChapterRequest chapter, boolean listedLate) {
        return new ReportedChapterRequest(ordinal, Objects.requireNonNullElse(chapter.name(), ""), chapter.number(),
                chapter.address(), chapter.publishedAt(), listedLate);
    }

    private static String titleOf(SheetChapterRequest chapter) {
        String name = Objects.requireNonNullElse(chapter.name(), "").strip();

        return name.length() > TITLE_WIDTH ? name.substring(0, TITLE_WIDTH) : name;
    }

    private static @Nullable BigDecimal scaled(@Nullable BigDecimal number) {
        return number == null ? null : number.setScale(NUMBER_SCALE, RoundingMode.HALF_UP);
    }

    private static boolean sameNumber(@Nullable BigDecimal held, @Nullable BigDecimal listed) {
        if (held == null || listed == null) {
            return held == null && listed == null;
        }

        return held.compareTo(listed) == 0;
    }

    /**
     * What a report does to the chapters of its edition, filled as the report is read.
     *
     * @param fresh     the chapters to store, in the order of the report
     * @param links     the reported chapter whose address each stored chapter, by its id, takes
     * @param linked    the stored chapters of {@code links}, with their new address
     * @param confirmed the stored chapters another member alone vouched for, which the report lists as they did
     * @param revisions the reported chapter each stored chapter another member alone vouched for, by its id, becomes
     */
    private record Plan(
            List<SheetChapterRequest> fresh, Map<Long, ReportedChapterRequest> links,
            List<EditionChapterProjection> linked, List<EditionChapterProjection> confirmed,
            Map<Long, ReportedChapterRequest> revisions) {}
}
