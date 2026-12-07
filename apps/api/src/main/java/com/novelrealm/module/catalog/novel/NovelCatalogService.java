package com.novelrealm.module.catalog.novel;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.genre.GenreResponse;

@Service
public class NovelCatalogService {

    private final NovelRepository novelRepository;

    NovelCatalogService(NovelRepository novelRepository) {
        this.novelRepository = novelRepository;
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
     * The novel with its genres sorted by name, and its rating.
     *
     * @throws NovelNotFoundException when the novel does not exist
     */
    @Transactional(readOnly = true)
    public NovelDetailResponse detail(Long novelId) {
        NovelEntity novel = novelRepository.findWithGenresById(novelId)
                .orElseThrow(() -> new NovelNotFoundException(novelId));
        NovelRepository.RatingProjection rating = novelRepository.rating(novelId);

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
                rating.getCount());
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
}
