package com.novelrealm.module.passage.quote;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;

/**
 * The quotes of the readers, the annotations of kind {@code QUOTE}. The listings carry no {@code order by}: the
 * {@link Pageable} brings it, and an order written here would come first and silence it.
 */
interface QuoteRepository extends JpaRepository<PassageAnnotationEntity, Long> {

    String QUOTES_OF_THE_READER = """
            from PassageAnnotationEntity a
            where a.userId = :#{#search.userId()}
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.QUOTE
              and a.createdAt >= :#{#search.since()}
              and lower(a.quotedText) like :#{#search.pattern()} escape '!'
            """;

    String IN_THE_CHAPTERS = " and a.chapterId in :#{#search.chapterIds()}";

    @Query(value = "select a " + QUOTES_OF_THE_READER, countQuery = "select count(a) " + QUOTES_OF_THE_READER)
    Page<PassageAnnotationEntity> findQuotes(@Param("search") QuoteSearch search, Pageable pageable);

    @Query(value = "select a " + QUOTES_OF_THE_READER + IN_THE_CHAPTERS,
            countQuery = "select count(a) " + QUOTES_OF_THE_READER + IN_THE_CHAPTERS)
    Page<PassageAnnotationEntity> findQuotesInChapters(@Param("search") QuoteSearch search, Pageable pageable);

    @Query("""
            select a.chapterId as chapterId, count(a) as count
            from PassageAnnotationEntity a
            where a.userId = :userId
              and a.kind = com.novelrealm.module.passage.annotation.PassageAnnotationKind.QUOTE
            group by a.chapterId
            """)
    List<ChapterQuoteCountProjection> countQuotesByChapter(@Param("userId") Long userId);

    Optional<PassageAnnotationEntity> findByIdAndUserIdAndKind(Long id, Long userId, PassageAnnotationKind kind);

    interface ChapterQuoteCountProjection {
        Long getChapterId();

        long getCount();
    }

    /**
     * The quotes of a reader to list: written since {@code since}, whose text is {@code like} the lower-case
     * {@code pattern} escaped with {@code !}, and, for {@link #findQuotesInChapters}, quoted from one of
     * {@code chapterIds}. Neither the pattern nor the date is ever null: PostgreSQL cannot type a null parameter and
     * takes it for {@code bytea}, on which {@code lower} fails.
     */
    record QuoteSearch(Long userId, Collection<Long> chapterIds, String pattern, Instant since) {
    }
}
