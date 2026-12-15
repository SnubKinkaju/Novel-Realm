package com.novelrealm.module.catalog.novel;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterImportRequest;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.edition.EditionService.SourceAddress;
import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.genre.GenreRepository;

/**
 * The writes of the catalogue that come from a source of novels: the ingestion and the sheets members report fill the
 * catalogue through here, and the catalogue alone decides how a novel of a source becomes a stored novel. A stored
 * novel of a source has the edition of that source, which holds its chapters and, beside the novel's own columns, its
 * freshness.
 *
 * <p>Each edition has one author of its chapters, who numbers them: the ingestion numbers the chapters of the edition
 * it imports a work from by their number at the source, the reports by their order at the source. The ingestion keeps
 * the edition of a work it stored first; once reports stored chapters in an edition, as when members reported the
 * novel before the ingestion adopted it, the reports keep it, and the ingestion only writes the fields of the work.
 */
@Service
public class CatalogImportService {

    private static final Logger log = LoggerFactory.getLogger(CatalogImportService.class);

    private static final String FALLBACK_SLUG = "novel";
    private static final String SLUG_SEPARATOR = "-";
    private static final int FIRST_NUMBERED_SLUG = 2;

    /** The language of the novels the ingestion imports: chikari, its only source, publishes in English. */
    static final String IMPORTED_LANGUAGE = "en";

    private final NovelRepository novelRepository;
    private final GenreRepository genreRepository;
    private final ChapterCatalogService chapterCatalogService;
    private final EditionService editions;

    CatalogImportService(NovelRepository novelRepository, GenreRepository genreRepository,
            ChapterCatalogService chapterCatalogService, EditionService editions) {
        this.novelRepository = novelRepository;
        this.genreRepository = genreRepository;
        this.chapterCatalogService = chapterCatalogService;
        this.editions = editions;
    }

    /** Whether a novel of this source is stored already; never for {@link NovelImportRequest#NO_SOURCE_ID}. */
    @Transactional(readOnly = true)
    public boolean isImported(String source, long sourceId) {
        return sourceId != NovelImportRequest.NO_SOURCE_ID
                && novelRepository.findBySourceAndSourceId(source, sourceId).isPresent();
    }

    /**
     * Stores a novel of a source: updates the one stored for its source identity, else adopts the work a member's
     * report created at its address, else a stored novel of the same slug that has no source, else creates it with its
     * genres; and the edition of the source with it. Records its freshness, on the edition too unless reports stored
     * its chapters, not yet its sync date. A report of the same page waits until the novel is stored, so that both know
     * who numbers the chapters of the edition.
     */
    @Transactional
    public NovelImportResponse upsert(NovelImportRequest imported) {
        SourceAddress address = new SourceAddress(imported.source(), imported.address(), IMPORTED_LANGUAGE);
        editions.lockAddress(address.page());

        Optional<NovelEntity> known = imported.hasSourceId()
                ? novelRepository.findBySourceAndSourceId(imported.source(), imported.sourceId())
                : Optional.empty();
        NovelEntity novel = known.orElseGet(() -> adoptOrCreate(imported));

        applyFields(novel, imported);
        novel.setFreshness(imported.freshness());
        Long novelId = novelRepository.save(novel).getId();

        // An edition stored already keeps its address; a new one takes the address the source gives the novel now.
        Long editionId = editions.recordSourceEdition(novelId, address).id();

        if (!chapterCatalogService.holdsReportedChapters(editionId)) {
            editions.recordFreshness(editionId, imported.freshness());
        }

        return new NovelImportResponse(novelId, known.isEmpty());
    }

    /**
     * Creates the work of a sheet a member reported first, under the first free slug from {@code slug}. The work holds
     * no source of the ingestion: the edition of the sheet holds its source. Without a status, it is ongoing. Its
     * genres are those of the catalogue the sheet names, whatever their case: a member never adds one.
     */
    @Transactional
    public Long createReported(ReportedNovelRequest reported, String slug) {
        NovelEntity novel = new NovelEntity(firstFreeSlug(slug), reported.title(), reported.author(),
                Objects.requireNonNullElse(reported.status(), NovelStatus.ONGOING));
        applyReported(novel, reportedFieldsOf(novel, reported));

        return novelRepository.save(novel).getId();
    }

    /**
     * What writing the fields of a reported sheet would change on a work: a digest of the fields the work would hold
     * then, the same for two reports that would write the same, or nothing when the work holds them already.
     */
    @Transactional(readOnly = true)
    public Optional<String> reportedChange(Long novelId, ReportedNovelRequest reported) {
        NovelEntity novel = requireNovel(novelId);
        String written = reportedFieldsOf(novel, reported).digest();

        return written.equals(SheetFields.of(novel).digest()) ? Optional.empty() : Optional.of(written);
    }

    /**
     * Writes the fields of a sheet a member reported again; a blank or missing one stays stored, and so do the genres
     * when the sheet names none the catalogue knows.
     */
    @Transactional
    public void refreshReported(Long novelId, ReportedNovelRequest reported) {
        NovelEntity novel = requireNovel(novelId);

        applyReported(novel, reportedFieldsOf(novel, reported));
    }

    /** Refreshes the fields of a stored novel, its freshness and its sync date; its genres stay as they are. */
    @Transactional
    public void refresh(Long novelId, NovelImportRequest imported) {
        NovelEntity novel = requireNovel(novelId);
        applyFields(novel, imported);
        recordSyncOf(novel, imported.freshness());
    }

    /** Records the freshness of a stored novel and the date of its sync. */
    @Transactional
    public void recordSync(Long novelId, SourceFreshnessProjection freshness) {
        recordSyncOf(requireNovel(novelId), freshness);
    }

    /** Records the date of a sync that found nothing new. */
    @Transactional
    public void markChecked(Long novelId) {
        NovelEntity novel = requireNovel(novelId);
        novel.setLastSyncedAt(Instant.now());
        Long editionId = sourceEditionOf(novel);

        if (!chapterCatalogService.holdsReportedChapters(editionId)) {
            editions.markChecked(editionId);
        }
    }

    /**
     * What the ingestion keeps of an edition a member reports: the fields of its work, when the ingestion imports the
     * work from the source of the edition, and its chapters too, unless reports stored some. A work the ingestion has
     * not stored, such as an adult one its discovery leaves out, keeps neither, whatever else it imports from the
     * source.
     */
    @Transactional(readOnly = true)
    public IngestedParts ingestedParts(EditionResponse edition) {
        boolean fields = novelRepository.findById(edition.novelId())
                .filter(novel -> edition.source().equals(novel.getSource()))
                .map(novel -> sourceEditionOf(novel).equals(edition.id()))
                .orElse(false);

        return new IngestedParts(fields, fields && !chapterCatalogService.holdsReportedChapters(edition.id()));
    }

    /**
     * Whether reports stored the chapters of the edition at the source of a stored novel, as when members reported it
     * before the ingestion adopted it: the ingestion then stores none, and records neither the freshness nor the check
     * of the edition, which follow the reports.
     */
    @Transactional(readOnly = true)
    public boolean chaptersFromReports(Long novelId) {
        return chapterCatalogService.holdsReportedChapters(sourceEditionOf(requireNovel(novelId)));
    }

    @Transactional(readOnly = true)
    public List<SourcedNovelResponse> novelsOfSource(String source) {
        return novelRepository.findAllBySource(source).stream().map(SourcedNovelResponse::from).toList();
    }

    /**
     * The numbers of the chapters stored in the edition of the novel's source: once merged, the novel may hold
     * another edition, whose numbers are not the source's.
     */
    @Transactional(readOnly = true)
    public Set<Integer> chapterNumbers(Long novelId) {
        return chapterCatalogService.chapterNumbers(sourceEditionOf(requireNovel(novelId)));
    }

    /** The highest chapter number stored in the edition of the novel's source, 0 when it has none. */
    @Transactional(readOnly = true)
    public int highestChapterNumber(Long novelId) {
        return chapterCatalogService.highestChapterNumber(sourceEditionOf(requireNovel(novelId)));
    }

    @Transactional(readOnly = true)
    public boolean hasChapter(Long novelId, int chapterNumber) {
        return chapterCatalogService.hasChapter(sourceEditionOf(requireNovel(novelId)), chapterNumber);
    }

    /**
     * Stores a chapter of a stored novel in the edition of its source, in a transaction of its own so that an import
     * cut short keeps the chapters it stored.
     *
     * @return false when another run stored the same chapter first
     * @throws NovelNotFoundException when the novel does not exist
     */
    public boolean addChapter(ChapterImportRequest imported) {
        return chapterCatalogService.addChapter(sourceEditionOf(requireNovel(imported.novelId())), imported);
    }

    /**
     * Tells the other modules of the chapters a run stored in the edition of the novel's source, once the run is done
     * with it; nothing on the first import of the novel.
     */
    @Transactional
    public void announceChapters(Long novelId, Collection<Integer> chapterNumbers) {
        chapterCatalogService.announceAdded(sourceEditionOf(requireNovel(novelId)), chapterNumbers);
    }

    /**
     * A work a member reported at the address of the novel, before the ingestion imported it, holds its edition
     * already: it takes the source identity, and its edition receives the chapters. A stored novel of the same slug
     * without a source predates the source: it takes the source identity rather than being duplicated. A slug that
     * another source holds is a real collision, and the new novel gets another slug.
     */
    private NovelEntity adoptOrCreate(NovelImportRequest imported) {
        NovelEntity novel = reportedWork(imported).or(() -> legacyNovel(imported)).orElseGet(() -> create(imported));
        novel.attachSource(imported.source(), imported.sourceId(), imported.sourceSlug());

        return novel;
    }

    private Optional<NovelEntity> reportedWork(NovelImportRequest imported) {
        Optional<NovelEntity> reported = editions.findAt(imported.source(), imported.address())
                .flatMap(edition -> novelRepository.findById(edition.novelId()))
                .filter(novel -> novel.getSource() == null);
        reported.ifPresent(novel -> log.info("Reported novel {} at {} {} adopted by the ingestion (id={}).",
                novel.getId(), imported.source(), imported.address(), imported.sourceId()));

        return reported;
    }

    private Optional<NovelEntity> legacyNovel(NovelImportRequest imported) {
        Optional<NovelEntity> legacy = novelRepository.findBySlug(imported.sourceSlug())
                .filter(novel -> novel.getSource() == null);
        legacy.ifPresent(novel -> log.info("Legacy novel '{}' adopted by the source {} (id={}).",
                imported.sourceSlug(), imported.source(), imported.sourceId()));

        return legacy;
    }

    private NovelEntity create(NovelImportRequest imported) {
        NovelEntity novel = new NovelEntity(freeSlug(imported), orEmpty(imported.title()),
                orEmpty(imported.author()), imported.status());
        novel.setGenres(findOrCreateGenres(imported.genres()));

        return novel;
    }

    /** The fields a source keeps up to date. A blank author and a missing cover leave the stored ones. */
    private static void applyFields(NovelEntity novel, NovelImportRequest imported) {
        novel.setTitle(orEmpty(imported.title()));

        if (!imported.author().isBlank()) {
            novel.setAuthor(imported.author());
        }

        novel.setDescription(orEmpty(imported.description()));

        if (imported.coverUrl() != null) {
            novel.setCoverImageUrl(imported.coverUrl());
        }

        novel.setStatus(imported.status());
        novel.setNsfw(imported.nsfw());

        if (novel.getSourceSlug() == null) {
            novel.setSourceSlug(imported.sourceSlug());
        }
    }

    /** The fields of a reported sheet; whether the work is adult is not the app's to say, and stays as it is. */
    private static void applyReported(NovelEntity novel, SheetFields fields) {
        novel.setTitle(fields.title());
        novel.setAuthor(fields.author());
        novel.setDescription(fields.description());
        novel.setStatus(fields.status());

        if (!novel.getGenres().equals(fields.genres())) {
            novel.setGenres(new HashSet<>(fields.genres()));
        }

        if (fields.coverUrl() != null) {
            novel.setCoverImageUrl(fields.coverUrl());
        }
    }

    /** The fields a work holds once a reported sheet is written: a blank or missing field keeps what it holds. */
    private SheetFields reportedFieldsOf(NovelEntity novel, ReportedNovelRequest reported) {
        Set<GenreEntity> genres = knownGenres(reported.genres());

        return new SheetFields(reported.title(),
                reported.author().isBlank() ? novel.getAuthor() : reported.author(),
                reported.description().isBlank() ? novel.getDescription() : reported.description(),
                reported.coverUrl() != null ? reported.coverUrl() : novel.getCoverUrl(),
                Objects.requireNonNullElse(reported.status(), novel.getStatus()),
                genres.isEmpty() ? novel.getGenres() : genres);
    }

    /** The genres of the catalogue of these names, whatever their case; a name it does not know is left out. */
    private Set<GenreEntity> knownGenres(List<String> names) {
        if (names.isEmpty()) {
            return Set.of();
        }

        Set<String> lowerCaseNames = names.stream()
                .map(name -> name.strip().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        return new HashSet<>(genreRepository.findAllByLowerCaseNames(lowerCaseNames));
    }

    /** The slug of the source when it is free, else suffixed with the source, then with a number. */
    private String freeSlug(NovelImportRequest imported) {
        String desired = imported.sourceSlug();
        String base = desired == null || desired.isBlank() ? FALLBACK_SLUG : desired;

        if (!novelRepository.existsBySlug(base)) {
            return base;
        }

        String candidate = firstFreeSlug(base + SLUG_SEPARATOR + imported.source());
        log.info("Slug '{}' already taken, using '{}'.", base, candidate);

        return candidate;
    }

    /** The slug when it is free, else suffixed with the first number that makes it free. */
    private String firstFreeSlug(String slug) {
        String candidate = slug;

        for (int number = FIRST_NUMBERED_SLUG; novelRepository.existsBySlug(candidate); number++) {
            candidate = slug + SLUG_SEPARATOR + number;
        }

        return candidate;
    }

    private Set<GenreEntity> findOrCreateGenres(List<String> names) {
        return names.stream()
                .map(name -> genreRepository.findByName(name)
                        .orElseGet(() -> genreRepository.save(new GenreEntity(name))))
                .collect(Collectors.toCollection(HashSet::new));
    }

    private NovelEntity requireNovel(Long novelId) {
        return novelRepository.findById(novelId).orElseThrow(() -> new NovelNotFoundException(novelId));
    }

    private void recordSyncOf(NovelEntity novel, SourceFreshnessProjection freshness) {
        Long editionId = sourceEditionOf(novel);

        novel.setFreshness(freshness);
        novel.setLastSyncedAt(Instant.now());

        if (!chapterCatalogService.holdsReportedChapters(editionId)) {
            editions.recordFreshness(editionId, freshness);
            editions.markChecked(editionId);
        }
    }

    /** The edition of the novel at its source, which {@link #upsert} stored with it. */
    private Long sourceEditionOf(NovelEntity novel) {
        String source = Objects.requireNonNull(novel.getSource(), "A novel of the ingestion has a source");

        return editions.requireEditionAt(novel.getId(), source).id();
    }

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }

    /**
     * What the ingestion keeps of an edition.
     *
     * @param fields   the fields of its work, which a report then leaves
     * @param chapters its chapters, which a report then neither adds nor numbers
     */
    public record IngestedParts(boolean fields, boolean chapters) {}

    /** The fields of a work a sheet writes, which two reports agree on when they would write the same digest. */
    private record SheetFields(String title, String author, String description, @Nullable String coverUrl,
            NovelStatus status, Set<GenreEntity> genres) {

        static SheetFields of(NovelEntity novel) {
            return new SheetFields(novel.getTitle(), novel.getAuthor(), novel.getDescription(), novel.getCoverUrl(),
                    novel.getStatus(), novel.getGenres());
        }

        /** The SHA-256 of the fields, in hexadecimal: 64 characters. */
        String digest() {
            try {
                byte[] hash = MessageDigest.getInstance("SHA-256").digest(canonical().getBytes(StandardCharsets.UTF_8));

                return HexFormat.of().formatHex(hash);
            } catch (NoSuchAlgorithmException missing) {
                throw new IllegalStateException("Every Java runtime has SHA-256", missing);
            }
        }

        /** The fields, separated by a character no field holds, and the genres by their sorted ids. */
        private String canonical() {
            String genreIds = genres.stream()
                    .map(GenreEntity::getId)
                    .sorted()
                    .map(String::valueOf)
                    .collect(Collectors.joining(","));

            return String.join("\u0000", title, author, description, Objects.requireNonNullElse(coverUrl, ""),
                    status.name(), genreIds);
        }
    }
}
