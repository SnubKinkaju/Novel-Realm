package com.novelrealm.module.catalog.novel;

import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterImportRequest;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.genre.GenreRepository;

/**
 * The writes of the catalogue that come from a source of novels: the ingestion fills the catalogue through here, and
 * the catalogue alone decides how a novel of a source becomes a stored novel.
 */
@Service
public class CatalogImportService {

    private static final Logger log = LoggerFactory.getLogger(CatalogImportService.class);

    private static final String FALLBACK_SLUG = "novel";
    private static final String SLUG_SEPARATOR = "-";
    private static final int FIRST_NUMBERED_SLUG = 2;

    private final NovelRepository novelRepository;
    private final GenreRepository genreRepository;
    private final ChapterCatalogService chapterCatalogService;

    CatalogImportService(NovelRepository novelRepository, GenreRepository genreRepository,
            ChapterCatalogService chapterCatalogService) {
        this.novelRepository = novelRepository;
        this.genreRepository = genreRepository;
        this.chapterCatalogService = chapterCatalogService;
    }

    /** Whether a novel of this source is stored already; never for {@link NovelImportRequest#NO_SOURCE_ID}. */
    @Transactional(readOnly = true)
    public boolean isImported(String source, long sourceId) {
        return sourceId != NovelImportRequest.NO_SOURCE_ID
                && novelRepository.findBySourceAndSourceId(source, sourceId).isPresent();
    }

    /**
     * Stores a novel of a source: updates the one stored for its source identity, else adopts a stored novel of the
     * same slug that has no source, else creates it with its genres. Records its freshness, not yet its sync date.
     */
    @Transactional
    public NovelImportResponse upsert(NovelImportRequest imported) {
        Optional<NovelEntity> known = imported.hasSourceId()
                ? novelRepository.findBySourceAndSourceId(imported.source(), imported.sourceId())
                : Optional.empty();
        NovelEntity novel = known.orElseGet(() -> adoptOrCreate(imported));

        applyFields(novel, imported);
        novel.setFreshness(imported.freshness());

        return new NovelImportResponse(novelRepository.save(novel).getId(), known.isEmpty());
    }

    /** Refreshes the fields of a stored novel, its freshness and its sync date; its genres stay as they are. */
    @Transactional
    public void refresh(Long novelId, NovelImportRequest imported) {
        NovelEntity novel = requireNovel(novelId);
        applyFields(novel, imported);
        novel.setFreshness(imported.freshness());
        novel.setLastSyncedAt(Instant.now());
    }

    /** Records the freshness of a stored novel and the date of its sync. */
    @Transactional
    public void recordSync(Long novelId, SourceFreshnessProjection freshness) {
        NovelEntity novel = requireNovel(novelId);
        novel.setFreshness(freshness);
        novel.setLastSyncedAt(Instant.now());
    }

    /** Records the date of a sync that found nothing new. */
    @Transactional
    public void markChecked(Long novelId) {
        requireNovel(novelId).setLastSyncedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public List<SourcedNovelResponse> novelsOfSource(String source) {
        return novelRepository.findAllBySource(source).stream().map(SourcedNovelResponse::from).toList();
    }

    public Set<Integer> chapterNumbers(Long novelId) {
        return chapterCatalogService.chapterNumbers(novelId);
    }

    /** The highest chapter number stored for a novel, 0 when it has none. */
    public int highestChapterNumber(Long novelId) {
        return chapterCatalogService.highestChapterNumber(novelId);
    }

    public boolean hasChapter(Long novelId, int chapterNumber) {
        return chapterCatalogService.hasChapter(novelId, chapterNumber);
    }

    /**
     * Stores a chapter of a stored novel, in a transaction of its own so that an import cut short keeps the chapters
     * it stored.
     *
     * @return false when another run stored the same chapter first
     * @throws NovelNotFoundException when the novel does not exist
     */
    public boolean addChapter(ChapterImportRequest imported) {
        if (!novelRepository.existsById(imported.novelId())) {
            throw new NovelNotFoundException(imported.novelId());
        }

        return chapterCatalogService.addChapter(imported);
    }

    /**
     * Tells the other modules of the chapters a run stored for a novel, once the run is done with it; nothing on the
     * first import of the novel.
     */
    public void announceChapters(Long novelId, Collection<Integer> chapterNumbers) {
        chapterCatalogService.announceAdded(novelId, chapterNumbers);
    }

    /**
     * A stored novel of the same slug without a source predates the source: it takes the source identity rather than
     * being duplicated. A slug that another source holds is a real collision, and the new novel gets another slug.
     */
    private NovelEntity adoptOrCreate(NovelImportRequest imported) {
        Optional<NovelEntity> legacy = novelRepository.findBySlug(imported.sourceSlug())
                .filter(novel -> novel.getSource() == null);
        legacy.ifPresent(novel -> log.info("Legacy novel '{}' adopted by the source {} (id={}).",
                imported.sourceSlug(), imported.source(), imported.sourceId()));

        NovelEntity novel = legacy.orElseGet(() -> create(imported));
        novel.attachSource(imported.source(), imported.sourceId(), imported.sourceSlug());

        return novel;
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

    /** The slug of the source when it is free, else suffixed with the source, then with a number. */
    private String freeSlug(NovelImportRequest imported) {
        String desired = imported.sourceSlug();
        String base = desired == null || desired.isBlank() ? FALLBACK_SLUG : desired;

        if (!novelRepository.existsBySlug(base)) {
            return base;
        }

        String sourced = base + SLUG_SEPARATOR + imported.source();
        String candidate = sourced;

        for (int number = FIRST_NUMBERED_SLUG; novelRepository.existsBySlug(candidate); number++) {
            candidate = sourced + SLUG_SEPARATOR + number;
        }

        log.info("Slug '{}' already taken, using '{}'.", base, candidate);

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

    private static String orEmpty(String text) {
        return text == null ? "" : text;
    }
}
