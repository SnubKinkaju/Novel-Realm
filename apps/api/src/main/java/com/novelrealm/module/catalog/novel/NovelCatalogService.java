package com.novelrealm.module.catalog.novel;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.genre.GenreResponse;

/**
 * The novels as readers and the other modules see them. The searches take their filters as they come, every null one
 * ignored: {@code words} are matched in the title or the author, ignoring case.
 */
@Service
public class NovelCatalogService {

    private static final String LIKE_WILDCARD = "%";

    private final NovelRepository novelRepository;

    NovelCatalogService(NovelRepository novelRepository) {
        this.novelRepository = novelRepository;
    }

    /** @throws NovelNotFoundException when the novel does not exist */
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

    /** The filtered catalogue in the order of the page, by the {@code createdAt} or {@code title} of the novels. */
    @Transactional(readOnly = true)
    public Page<NovelResponse> search(String words, NovelStatus status, Long genreId, Pageable page) {
        return novelRepository.search(likePattern(words), status, genreId, page).map(NovelResponse::from);
    }

    /** The filtered catalogue, the novels in the most libraries first, then the newest. */
    @Transactional(readOnly = true)
    public Page<NovelResponse> searchByPopularity(String words, NovelStatus status, Long genreId, Pageable page) {
        return novelRepository.searchByPopularity(likePattern(words), nameOf(status), genreId, page)
                .map(NovelResponse::from);
    }

    /** The filtered catalogue, the best average rating first, then the most reviewed, then the newest. */
    @Transactional(readOnly = true)
    public Page<NovelResponse> searchByRating(String words, NovelStatus status, Long genreId, Pageable page) {
        return novelRepository.searchByRating(likePattern(words), nameOf(status), genreId, page)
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

    private static String likePattern(String words) {
        if (words == null || words.isBlank()) {
            return null;
        }

        return LIKE_WILDCARD + words.strip().toLowerCase() + LIKE_WILDCARD;
    }

    private static String nameOf(NovelStatus status) {
        return status == null ? null : status.name();
    }
}
