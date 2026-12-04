package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.genre.GenreEntity;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class NovelRepositoryTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelRepository novels;

    @Test
    void sortsByPopularityThenByNewest() {
        NovelEntity quiet = entities.persist(novel("quiet", NovelStatus.ONGOING));
        NovelEntity popular = entities.persist(novel("popular", NovelStatus.ONGOING));
        NovelEntity known = entities.persist(novel("known", NovelStatus.ONGOING));
        long first = reader("first");
        long second = reader("second");
        follow(first, popular);
        follow(second, popular);
        follow(first, known);

        List<NovelEntity> sorted = novels.searchByPopularity(null, null, null, FIRST_PAGE).getContent();

        assertThat(sorted).extracting(NovelEntity::getSlug).containsExactly("popular", "known", "quiet");
    }

    @Test
    void sortsByRatingThenByCountWithTheUnratedLast() {
        entities.persist(novel("unrated", NovelStatus.ONGOING));
        NovelEntity once = entities.persist(novel("once", NovelStatus.ONGOING));
        NovelEntity twice = entities.persist(novel("twice", NovelStatus.ONGOING));
        NovelEntity low = entities.persist(novel("low", NovelStatus.ONGOING));
        long first = reader("first");
        long second = reader("second");
        rate(first, once, 5);
        rate(first, twice, 5);
        rate(second, twice, 5);
        rate(first, low, 2);

        List<NovelEntity> sorted = novels.searchByRating(null, null, null, FIRST_PAGE).getContent();

        assertThat(sorted).extracting(NovelEntity::getSlug).containsExactly("twice", "once", "low", "unrated");
    }

    @Test
    void filtersTheSortedSearchByStatusAndTitle() {
        entities.persist(novel("dragon-ongoing", NovelStatus.ONGOING));
        entities.persist(novel("dragon-completed", NovelStatus.COMPLETED));
        entities.persist(novel("other-completed", NovelStatus.COMPLETED));

        var page = novels.searchByPopularity("%dragon%", NovelStatus.COMPLETED.name(), null, FIRST_PAGE);

        assertThat(page.getContent()).extracting(NovelEntity::getSlug).containsExactly("dragon-completed");
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void filtersTheSearchByGenreAndByTheAuthor() {
        GenreEntity fantasy = entities.persist(new GenreEntity("Fantasy"));
        NovelEntity tagged = novel("tagged", NovelStatus.ONGOING);
        tagged.setGenres(Set.of(fantasy));
        entities.persist(tagged);
        NovelEntity byTolkien = novel("tolkien", NovelStatus.ONGOING);
        byTolkien.setAuthor("J. R. R. Tolkien");
        entities.persist(byTolkien);

        assertThat(novels.search(null, null, fantasy.getId(), FIRST_PAGE).getContent())
                .extracting(NovelEntity::getSlug).containsExactly("tagged");
        assertThat(novels.search("%tolkien%", null, null, FIRST_PAGE).getContent())
                .extracting(NovelEntity::getSlug).containsExactly("tolkien");
    }

    @Test
    void averagesTheRatingsOfOneNovelOnlyAndCountsThem() {
        NovelEntity rated = entities.persist(novel("rated", NovelStatus.ONGOING));
        NovelEntity other = entities.persist(novel("other", NovelStatus.ONGOING));
        long first = reader("first");
        long second = reader("second");
        long third = reader("third");
        rate(first, rated, 4);
        rate(second, rated, 4);
        rate(third, rated, 3);
        rate(first, other, 1);

        NovelRepository.RatingProjection rating = novels.rating(rated.getId());

        assertThat(rating.getAverage()).isEqualTo(11.0 / 3);
        assertThat(rating.getCount()).isEqualTo(3);
    }

    @Test
    void ratesANovelWithoutReviewsAsZero() {
        NovelEntity unrated = entities.persist(novel("unrated", NovelStatus.ONGOING));

        NovelRepository.RatingProjection rating = novels.rating(unrated.getId());

        assertThat(rating.getAverage()).isZero();
        assertThat(rating.getCount()).isZero();
    }

    private long reader(String pseudo) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :email, 'LOCAL', now(), now()) RETURNING id
                        """)
                .setParameter("pseudo", pseudo)
                .setParameter("email", pseudo + "@example.com")
                .getSingleResult()).longValue();
    }

    private void follow(long userId, NovelEntity novel) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO library_entry (user_id, novel_id, status, added_at)
                        VALUES (:userId, :novelId, 'READING', now())
                        """)
                .setParameter("userId", userId)
                .setParameter("novelId", novel.getId())
                .executeUpdate();
    }

    private void rate(long userId, NovelEntity novel, int rating) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO review (user_id, novel_id, rating, created_at, updated_at)
                        VALUES (:userId, :novelId, :rating, now(), now())
                        """)
                .setParameter("userId", userId)
                .setParameter("novelId", novel.getId())
                .setParameter("rating", rating)
                .executeUpdate();
    }

    private static NovelEntity novel(String slug, NovelStatus status) {
        return new NovelEntity(slug, "Title " + slug, "Author", status);
    }
}
