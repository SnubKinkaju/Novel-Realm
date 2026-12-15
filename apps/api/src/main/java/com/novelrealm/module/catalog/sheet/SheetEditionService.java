package com.novelrealm.module.catalog.sheet;

import java.text.Normalizer;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.EditionService.SourceAddress;
import com.novelrealm.module.catalog.edition.EditionService.SourcePage;
import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.CatalogImportService.IngestedParts;
import com.novelrealm.module.catalog.novel.ReportedNovelRequest;

/**
 * The work and the edition of a reported sheet: a page of a source nobody reported creates both, a known one writes
 * its fields again at most every {@link #FIELDS_REFRESH}, so that a stream of reports does not rewrite a sheet. Every
 * member reads those fields, so one member alone does not rewrite them: the member who created the edition may, else a
 * change waits until a second member reports the same. A work the ingestion imports from the source of the edition
 * keeps the fields it writes; a page it has not imported is the reports' alone, whatever else it imports from that
 * source.
 */
@Service
class SheetEditionService {

    /** How long the fields of a sheet stay as a report wrote them. */
    static final Duration FIELDS_REFRESH = Duration.ofHours(6);

    private static final Logger log = LoggerFactory.getLogger(SheetEditionService.class);
    private static final Pattern DIACRITICS = Pattern.compile("\\p{M}+");
    private static final Pattern NOT_SLUG = Pattern.compile("[^a-z0-9]+");
    private static final Pattern EDGE_DASHES = Pattern.compile("^-+|-+$");
    private static final String SLUG_SEPARATOR = "-";
    private static final String UNNAMED_SLUG = "novel";
    private static final int SLUG_STEM_WIDTH = 200;

    private final EditionService editions;
    private final CatalogImportService catalog;
    private final AttemptThrottleService throttle;

    SheetEditionService(EditionService editions, CatalogImportService catalog, AttemptThrottleService throttle) {
        this.editions = editions;
        this.catalog = catalog;
        this.throttle = throttle;
    }

    /**
     * The edition of the sheet, created with its work when nobody reported it, its fields written again when they are
     * older than {@link #FIELDS_REFRESH} and the member may write them. The reports of one page wait for each other
     * until their transaction ends.
     *
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the report would create a work and
     *     the member created too many within the hour
     */
    @Transactional(propagation = Propagation.MANDATORY)
    ReportedEdition editionOf(SheetReportRequest report, Long reporterId) {
        SourceAddress at = new SourceAddress(report.source(), report.address(), report.language());
        editions.lockAddress(at.page());

        Optional<EditionResponse> known = editions.findAt(at.source(), at.address());

        if (known.isEmpty()) {
            throttle.requireSheetCreationAllowed(reporterId);

            Long novelId = catalog.createReported(sheetOf(report), slugOf(report.title(), at.source()));
            log.info("Sheet {} {} reported first, as novel {}.", at.source(), at.address(), novelId);

            return new ReportedEdition(editions.recordReported(novelId, at, reporterId), true, false, true);
        }

        EditionResponse edition = known.get();
        IngestedParts ingested = catalog.ingestedParts(edition);

        if (!ingested.fields() && isDefaultEdition(edition)) {
            rewriteFields(edition, sheetOf(report), reporterId);
        }

        return new ReportedEdition(edition, false, ingested.chapters(), editions.isCreatedBy(edition.id(), reporterId));
    }

    /** The novels known among these pages of sources, with the rating and the readers of their work. */
    @Transactional(readOnly = true)
    List<SheetLookupResponse> lookup(SheetLookupRequest request) {
        List<SourcePage> pages = request.entries().stream()
                .map(entry -> new SourcePage(entry.source(), entry.address().strip()))
                .distinct()
                .toList();

        return editions.findKnown(pages).stream()
                .map(known -> new SheetLookupResponse(known.source(), known.address(), known.novelId(),
                        known.editionId(), known.averageRating(), known.ratingCount(), known.readerCount()))
                .toList();
    }

    /** Writes the fields of the sheet on its work when they change it and the member may write them. */
    private void rewriteFields(EditionResponse edition, ReportedNovelRequest sheet, Long reporterId) {
        Optional<String> change = catalog.reportedChange(edition.novelId(), sheet);

        if (change.isPresent()
                && editions.agreeOnSheetChange(edition.id(), reporterId, change.get(), FIELDS_REFRESH)) {
            catalog.refreshReported(edition.novelId(), sheet);
        }
    }

    /** The fields of a work are those of its default edition: a report of another edition leaves them. */
    private boolean isDefaultEdition(EditionResponse edition) {
        return editions.defaultEditionOf(edition.novelId()).equals(edition.id());
    }

    private static ReportedNovelRequest sheetOf(SheetReportRequest report) {
        List<String> genres = Objects.requireNonNullElse(report.genres(), List.of());

        return new ReportedNovelRequest(report.title().strip(), Objects.requireNonNullElse(report.author(), "").strip(),
                Objects.requireNonNullElse(report.description(), "").strip(), report.coverUrl(), report.status(),
                genres.stream().map(String::strip).distinct().toList());
    }

    /** The title in lower-case ASCII words, then the source, which tells it from a novel of the same title. */
    static String slugOf(String title, String source) {
        String ascii = DIACRITICS.matcher(Normalizer.normalize(title, Normalizer.Form.NFKD)).replaceAll("");
        String words = NOT_SLUG.matcher(ascii.toLowerCase(Locale.ROOT)).replaceAll(SLUG_SEPARATOR);
        String cut = words.length() > SLUG_STEM_WIDTH ? words.substring(0, SLUG_STEM_WIDTH) : words;
        String stem = EDGE_DASHES.matcher(cut).replaceAll("");

        return (stem.isEmpty() ? UNNAMED_SLUG : stem) + SLUG_SEPARATOR + source;
    }

    /**
     * The edition of a report.
     *
     * @param created   whether the report created it, with its work
     * @param ingested  whether the ingestion stores and numbers its chapters, as for the edition of a work it imported
     *                  before any report stored a chapter there
     * @param byCreator whether the member who reports created it, whose word alone stands for its chapters
     */
    record ReportedEdition(EditionResponse edition, boolean created, boolean ingested, boolean byCreator) {}
}
