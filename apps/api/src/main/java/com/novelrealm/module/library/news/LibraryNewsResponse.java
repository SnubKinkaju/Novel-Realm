package com.novelrealm.module.library.news;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.EditionNewsProjection;

/**
 * What is new for the editions of a library that the request named and the member follows; another edition is left
 * out.
 *
 * @param recheckAfterSeconds how old a check of an edition at its source must be for the app to check it again
 */
record LibraryNewsResponse(long recheckAfterSeconds, List<EditionNewsResponse> editions) {

    /**
     * What the server holds of an edition past the chapters the app holds.
     *
     * @param chapterCount    the chapters the source showed at its last check, null until known
     * @param latestNumber    the highest number the source showed at its last check, null until known
     * @param lastCheckedAt   when a member last checked the edition at its source, null until then
     * @param recentlyChecked whether that check is recent enough for the app to take {@code newChapters} as they are
     *                        rather than check the source itself
     * @param newChapters     the chapters numbered after the last one the app holds, in the order of their numbers
     * @param truncated       whether more chapters follow these, which the whole list of the edition gives
     */
    record EditionNewsResponse(
            Long editionId, @Nullable Integer chapterCount, @Nullable BigDecimal latestNumber,
            @Nullable Instant lastCheckedAt, boolean recentlyChecked, List<NewChapterResponse> newChapters,
            boolean truncated) {

        static EditionNewsResponse from(EditionNewsProjection news, Instant recentSince) {
            Instant lastCheckedAt = news.lastCheckedAt();

            return new EditionNewsResponse(news.editionId(), news.freshness().chapterCount(),
                    news.freshness().latestNumber(), lastCheckedAt,
                    lastCheckedAt != null && lastCheckedAt.isAfter(recentSince),
                    news.chapters().stream().map(NewChapterResponse::from).toList(), news.truncated());
        }
    }

    /**
     * A chapter the app does not hold, without its text, which the app reads from the source.
     *
     * @param chapterNumber the number the server gave it within its edition, which orders the chapters it stored
     * @param sourceNumber  the number the source gives it, decimals included, null when the source gave none
     * @param address       its address at the source, null for a chapter stored before the reports
     * @param publishedAt   when the source published it, null when the source does not say
     */
    record NewChapterResponse(
            Long id, int chapterNumber, @Nullable BigDecimal sourceNumber, String title, @Nullable String address,
            @Nullable Instant publishedAt) {

        static NewChapterResponse from(EditionNewsProjection.NewChapter chapter) {
            return new NewChapterResponse(chapter.id(), chapter.chapterNumber(), chapter.sourceNumber(),
                    chapter.title(), chapter.address(), chapter.publishedAt());
        }
    }
}
