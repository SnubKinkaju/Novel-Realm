package com.novelrealm.module.review;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;

/**
 * The reviews of the novels: a reader has one review per novel, which {@link #upsert} creates or revises. The reads by
 * an id a merge absorbed answer the reviews of the work it went to.
 */
@Service
class ReviewService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final ReviewRepository reviewRepository;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final WorkMergeLogService mergeLog;

    ReviewService(ReviewRepository reviewRepository, UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog, WorkMergeLogService mergeLog) {
        this.reviewRepository = reviewRepository;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
        this.mergeLog = mergeLog;
    }

    /** The reader's restrictions apply before pagination. The book's aggregate rating remains common to everyone. */
    @Transactional(readOnly = true)
    Page<ReviewResponse> listForNovel(String email, Long novelId, int page, int size) {
        Long workId = novelCatalog.requireCurrentNovel(novelId).id();
        var hidden = userDirectory.hiddenFrom(userDirectory.requireIdByEmail(email));
        PageRequest request = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), NEWEST_FIRST);
        Page<ReviewEntity> reviews = reviewRepository.findByNovelIdAndUserIdNotIn(workId, hidden.asParameter(), request);

        Set<Long> authorIds = reviews.stream().map(ReviewEntity::getUserId).collect(Collectors.toSet());
        Map<Long, UserCardProjection> authors = userDirectory.cardsByIds(authorIds);

        return reviews.map(
                review -> ReviewResponse.from(review, Objects.requireNonNull(authors.get(review.getUserId()))));
    }

    @Transactional(readOnly = true)
    ReviewResponse getOwn(String email, Long novelId) {
        UserCardProjection author = userDirectory.requireCardByEmail(email);

        return ReviewResponse.from(requireReview(author.id(), mergeLog.currentWorkOf(novelId)), author);
    }

    /**
     * A blank text is stored as no text: a review without a comment and one with an empty comment are the same. The
     * author is locked before the read, so that two first reviews at once revise one row instead of racing to insert it.
     */
    @Transactional
    ReviewResponse upsert(String email, Long novelId, UpsertReviewRequest request) {
        UserCardProjection author = userDirectory.requireCardByEmail(email);
        novelCatalog.requireNovel(novelId);
        short rating = request.rating().shortValue();
        @Nullable String body = normalizeBody(request.body());
        userDirectory.lockWriter(author.id());

        Optional<ReviewEntity> existing = reviewRepository.findByUserIdAndNovelId(author.id(), novelId);
        existing.ifPresent(review -> review.revise(rating, body));
        ReviewEntity review = existing.orElseGet(() -> new ReviewEntity(author.id(), novelId, rating, body));

        // The flush runs the update callback now, so that the response carries the new update time.
        return ReviewResponse.from(reviewRepository.saveAndFlush(review), author);
    }

    /** Locked as {@link #upsert} is, so that neither revises nor deletes a review another call has just deleted. */
    @Transactional
    void deleteOwn(String email, Long novelId) {
        Long userId = userDirectory.requireIdByEmail(email);
        userDirectory.lockWriter(userId);

        reviewRepository.delete(requireReview(userId, novelId));
    }

    @Transactional(readOnly = true)
    ReviewSummaryResponse summarizeWithDistribution(String email, Long novelId) {
        Long workId = novelCatalog.requireCurrentNovel(novelId).id();
        Map<Integer, Long> counts = reviewRepository.countByRating(workId).stream()
                .collect(Collectors.toMap(
                        ReviewRepository.RatingBucket::getRating,
                        ReviewRepository.RatingBucket::getCount));

        Map<Integer, Long> distribution = new LinkedHashMap<>();

        for (int rating = UpsertReviewRequest.HIGHEST_RATING; rating >= UpsertReviewRequest.LOWEST_RATING; rating--) {
            distribution.put(rating, counts.getOrDefault(rating, 0L));
        }

        ReviewRepository.RatingSummary summary = reviewRepository.summarizeByNovelId(workId);
        boolean visible = reviewRepository.reviewTextVisible(userDirectory.requireIdByEmail(email), workId);

        return new ReviewSummaryResponse(summary.getAverage(), summary.getCount(), distribution, visible);
    }

    private ReviewEntity requireReview(Long userId, Long novelId) {
        return reviewRepository.findByUserIdAndNovelId(userId, novelId)
                .orElseThrow(() -> new ReviewNotFoundException(novelId));
    }

    private static @Nullable String normalizeBody(@Nullable String body) {
        if (body == null || body.isBlank()) {
            return null;
        }

        return body.strip();
    }
}
