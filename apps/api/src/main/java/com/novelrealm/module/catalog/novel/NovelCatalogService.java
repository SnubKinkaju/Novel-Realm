package com.novelrealm.module.catalog.novel;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.genre.GenreResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

@Service
public class NovelCatalogService {

    private final NovelRepository novelRepository;
    private final EditionService editions;
    private final WorkMergeLogService mergeLog;

    NovelCatalogService(NovelRepository novelRepository, EditionService editions, WorkMergeLogService mergeLog) {
        this.novelRepository = novelRepository;
        this.editions = editions;
        this.mergeLog = mergeLog;
    }

    /**
     * The novel of this id.
     *
     * @throws NovelNotFoundException when the novel does not exist
     */
    @Transactional(readOnly = true)
    public NovelResponse requireNovel(Long novelId) {
        return novelRepository.findById(novelId)
                .map(NovelResponse::from)
                .orElseThrow(() -> new NovelNotFoundException(novelId));
    }

    /**
     * The novel of this id, or the work a merge moved it into: a read by an id a merge absorbed, from an old link or a
     * page opened before the merge, answers the work that holds its editions now, under the id of that work.
     *
     * @throws NovelNotFoundException when neither exists
     */
    @Transactional(readOnly = true)
    public NovelResponse requireCurrentNovel(Long novelId) {
        return novelRepository.findById(novelId)
                .or(() -> novelRepository.findById(mergeLog.currentWorkOf(novelId)))
                .map(NovelResponse::from)
                .orElseThrow(() -> new NovelNotFoundException(novelId));
    }

    /** The novels that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, NovelResponse> novelsByIds(Collection<Long> novelIds) {
        return novelRepository.findAllById(novelIds).stream()
                .map(NovelResponse::from)
                .collect(Collectors.toUnmodifiableMap(NovelResponse::id, Function.identity()));
    }

    /** The page of the filtered catalogue in this order, which the sort of the page does not change. */
    @Transactional(readOnly = true)
    public Page<NovelResponse> search(SearchCriteria criteria, SearchOrder order, Pageable page) {
        Pageable window = PageRequest.of(page.getPageNumber(), page.getPageSize());

        return novelRepository.search(criteria, order.key(), order.direction(), window)
                .map(NovelResponse::from);
    }

    /**
     * The novel with its genres sorted by name, its rating and its editions. An id a merge absorbed answers the work
     * that holds its editions now, under the id of that work.
     *
     * @throws NovelNotFoundException when the novel does not exist
     */
    @Transactional(readOnly = true)
    public NovelDetailResponse detail(Long novelId) {
        NovelEntity novel = novelRepository.findWithGenresById(novelId)
                .or(() -> novelRepository.findWithGenresById(mergeLog.currentWorkOf(novelId)))
                .orElseThrow(() -> new NovelNotFoundException(novelId));
        NovelRepository.RatingProjection rating = novelRepository.rating(novel.getId());

        return new NovelDetailResponse(
                novel.getId(),
                novel.getTitle(),
                novel.getAuthor(),
                novel.getDescription(),
                novel.getCoverUrl(),
                novel.getStatus(),
                novel.getCreatedAt(),
                sortedGenres(novel),
                rating.getAverage(),
                rating.getCount(),
                editions.editionsOf(novel.getId()));
    }

    /**
     * Locks the works that exist of the two an administrator merges until the merge commits, the lower id first as
     * every merge takes them, so that two merges never wait for each other in a circle.
     *
     * @return what the merge checks of both works, none when either does not exist
     */
    @Transactional
    public Optional<MergedWorks> lockForMerge(Long keptNovelId, Long absorbedNovelId) {
        Map<Long, NovelEntity> locked = novelRepository.lockAllById(List.of(keptNovelId, absorbedNovelId)).stream()
                .collect(Collectors.toMap(NovelEntity::getId, Function.identity()));
        NovelEntity kept = locked.get(keptNovelId);
        NovelEntity absorbed = locked.get(absorbedNovelId);

        if (kept == null || absorbed == null) {
            return Optional.empty();
        }

        return Optional.of(
                new MergedWorks(absorbed.getTitle(), kept.getSource() != null && absorbed.getSource() != null));
    }

    @Transactional(readOnly = true)
    public boolean exists(Long novelId) {
        return novelRepository.existsById(novelId);
    }

    /**
     * Once the other modules moved what they held of the absorbed work, the kept work takes its genres and, when the
     * kept work came from no source, the source the ingestion imports the absorbed one from, by which the ingestion
     * finds the kept work from then on; then the absorbed row goes.
     */
    @Transactional
    public void absorb(Long keptNovelId, Long absorbedNovelId) {
        NovelEntity kept = requireEntity(keptNovelId);
        NovelEntity absorbed = requireEntity(absorbedNovelId);
        kept.takeGenresOf(absorbed);

        // A source identity is unique: the absorbed row gives it up before the kept one takes it.
        novelRepository.delete(absorbed);
        novelRepository.flush();

        if (kept.getSource() == null && absorbed.getSource() != null) {
            kept.takeSourceOf(absorbed);
        }
    }

    private NovelEntity requireEntity(Long novelId) {
        return novelRepository.findById(novelId).orElseThrow(() -> new NovelNotFoundException(novelId));
    }

    private static List<GenreResponse> sortedGenres(NovelEntity novel) {
        return novel.getGenres().stream()
                .map(GenreResponse::from)
                .sorted(Comparator.comparing(GenreResponse::name))
                .toList();
    }

    /**
     * What a search keeps: the novels whose title or author holds the words, of the status, with at least one of
     * {@code genreIds}, all of {@code requiredGenreIds} and none of {@code excludedGenreIds}; an empty list keeps all.
     */
    public record SearchCriteria(@Nullable String words, @Nullable NovelStatus status, List<Long> genreIds,
                                 List<Long> requiredGenreIds, List<Long> excludedGenreIds) {

        public SearchCriteria(@Nullable String words, @Nullable NovelStatus status, List<Long> genreIds) {
            this(words, status, genreIds, List.of(), List.of());
        }

        public @Nullable String pattern() {
            return words == null || words.isBlank() ? null : "%" + words.strip() + "%";
        }

        public @Nullable String statusName() {
            return status == null ? null : status.name();
        }

        public Long[] genres() {
            return genreIds.toArray(Long[]::new);
        }

        public Long[] requiredGenres() {
            return requiredGenreIds.stream().distinct().toArray(Long[]::new);
        }

        public Long[] excludedGenres() {
            return excludedGenreIds.toArray(Long[]::new);
        }
    }

    /** An order of the catalogue: {@code recent}, {@code title}, {@code popularity} or {@code rating}. */
    public record SearchOrder(String key, boolean descending) {

        public String direction() {
            return descending ? "desc" : "asc";
        }
    }

    /**
     * What a merge checks of the works it locked.
     *
     * @param absorbedTitle   the title of the absorbed work, which the log keeps once its row is gone
     * @param bothFromASource whether the ingestion imports both works, each from a source of its own
     */
    public record MergedWorks(String absorbedTitle, boolean bothFromASource) {}
}
