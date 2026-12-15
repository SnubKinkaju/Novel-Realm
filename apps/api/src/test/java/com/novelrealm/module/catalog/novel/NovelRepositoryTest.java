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
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class NovelRepositoryTest {

    private static final SearchCriteria ALL = new SearchCriteria(null, null, List.of());
    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelRepository novels;

    @Test
    void sortsByPopularityThenByNewest() {
        entities.persist(novel("quiet", NovelStatus.ONGOING));
        NovelEntity popular = entities.persist(novel("popular", NovelStatus.ONGOING));
        NovelEntity known = entities.persist(novel("known", NovelStatus.ONGOING));
        long first = reader("first");
        long second = reader("second");
        follow(first, popular);
        follow(second, popular);
        follow(first, known);

        List<NovelEntity> sorted = novels.search(ALL, "popularity", "desc", FIRST_PAGE).getContent();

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

        List<NovelEntity> sorted = novels.search(ALL, "rating", "desc", FIRST_PAGE).getContent();

        assertThat(sorted).extracting(NovelEntity::getSlug).containsExactly("twice", "once", "low", "unrated");
    }

    @Test
    void filtersTheSortedSearchByStatusAndTitle() {
        entities.persist(novel("dragon-ongoing", NovelStatus.ONGOING));
        entities.persist(novel("dragon-completed", NovelStatus.COMPLETED));
        entities.persist(novel("other-completed", NovelStatus.COMPLETED));

        var page = novels.search(new SearchCriteria("dragon", NovelStatus.COMPLETED, List.of()), "popularity", "desc",
                FIRST_PAGE);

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

        assertThat(novels.search(new SearchCriteria(null, null, List.of(fantasy.getId())), "recent", "desc", FIRST_PAGE)
                .getContent())
                .extracting(NovelEntity::getSlug).containsExactly("tagged");
        assertThat(novels.search(new SearchCriteria("tolkien", null, List.of()), "title", "asc", FIRST_PAGE)
                .getContent())
                .extracting(NovelEntity::getSlug).containsExactly("tolkien");
    }

    @Test
    void matchesAccentsOnEitherSideAndCountsTheGenreUnionOnceInEveryOrder() {
        GenreEntity sea = entities.persist(new GenreEntity("Sea"));
        GenreEntity myth = entities.persist(new GenreEntity("Myth"));
        NovelEntity title = new NovelEntity("tides", "Les Marées", "Writer", NovelStatus.ONGOING);
        title.setGenres(Set.of(sea, myth));
        NovelEntity author = new NovelEntity("coast", "Coast", "Marees", NovelStatus.ONGOING);
        author.setGenres(Set.of(myth));
        entities.persist(title);
        entities.persist(author);
        entities.persist(novel("marees-outside", NovelStatus.ONGOING));
        var genres = List.of(sea.getId(), myth.getId());

        for (String sort : List.of("recent", "title", "popularity", "rating")) {
            for (String term : List.of("marees", "MARÉES", "Mare\u0301es")) {
                var criteria = new SearchCriteria(term, NovelStatus.ONGOING, genres);
                var first = novels.search(criteria, sort, "desc", PageRequest.of(0, 1));
                var second = novels.search(criteria, sort, "desc", PageRequest.of(1, 1));

                assertThat(first.getTotalElements()).isEqualTo(2);
                assertThat(List.of(first.getContent().getFirst(), second.getContent().getFirst()))
                        .extracting(NovelEntity::getSlug).containsExactlyInAnyOrder("tides", "coast");
            }
        }
    }

    @Test
    void keepsTheNovelsWithEveryRequiredGenreAndNoneOfTheExcludedOnes() {
        GenreEntity sea = entities.persist(new GenreEntity("Sea"));
        GenreEntity myth = entities.persist(new GenreEntity("Myth"));
        GenreEntity horror = entities.persist(new GenreEntity("Horror"));
        entities.persist(tagged("both", sea, myth));
        entities.persist(tagged("sea-only", sea));
        entities.persist(tagged("both-dark", sea, myth, horror));
        entities.persist(novel("untagged", NovelStatus.ONGOING));
        var required = List.of(sea.getId(), myth.getId(), sea.getId());

        var page = novels.search(new SearchCriteria(null, null, List.of(), required, List.of(horror.getId())), "title",
                "asc", FIRST_PAGE);
        var withoutHorror = novels.search(new SearchCriteria(null, null, List.of(), List.of(), List.of(horror.getId())),
                "title", "asc", FIRST_PAGE);

        assertThat(page.getContent()).extracting(NovelEntity::getSlug).containsExactly("both");
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(withoutHorror.getContent()).extracting(NovelEntity::getSlug)
                .containsExactly("both", "sea-only", "untagged");
    }

    @Test
    void turnsEveryOrderAroundWhenAscending() {
        NovelEntity quiet = entities.persist(novel("quiet", NovelStatus.ONGOING));
        NovelEntity popular = entities.persist(novel("popular", NovelStatus.ONGOING));
        long first = reader("first");
        follow(first, popular);
        rate(first, popular, 5);

        assertThat(novels.search(ALL, "popularity", "asc", FIRST_PAGE).getContent())
                .containsExactly(quiet, popular);
        assertThat(novels.search(ALL, "rating", "asc", FIRST_PAGE).getContent()).containsExactly(quiet, popular);
        assertThat(novels.search(ALL, "title", "desc", FIRST_PAGE).getContent()).containsExactly(quiet, popular);
        assertThat(novels.search(ALL, "recent", "asc", FIRST_PAGE).getContent()).containsExactly(quiet, popular);
        assertThat(novels.search(ALL, "recent", "desc", FIRST_PAGE).getContent()).containsExactly(popular, quiet);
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

    /** A reader follows the novel through its edition, which the novel gets with its first reader. */
    private void follow(long userId, NovelEntity novel) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        VALUES (:novelId, 'legacy', 'novel-' || :novelId, 'en') ON CONFLICT DO NOTHING
                        """)
                .setParameter("novelId", novel.getId())
                .executeUpdate();
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                        SELECT :userId, novel_id, id, 'READING', now() FROM novel_editions WHERE novel_id = :novelId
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

    private static NovelEntity tagged(String slug, GenreEntity... genres) {
        NovelEntity novel = new NovelEntity(slug, slug, "Author", NovelStatus.ONGOING);
        novel.setGenres(Set.of(genres));

        return novel;
    }

    private static NovelEntity novel(String slug, NovelStatus status) {
        return new NovelEntity(slug, "Title " + slug, "Author", status);
    }
}
