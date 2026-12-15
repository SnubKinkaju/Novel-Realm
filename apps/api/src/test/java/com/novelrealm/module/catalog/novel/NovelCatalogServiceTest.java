package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.genre.GenreResponse;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchCriteria;
import com.novelrealm.module.catalog.novel.NovelCatalogService.SearchOrder;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NovelCatalogService.class, EditionService.class,
        WorkMergeLogService.class})
class NovelCatalogServiceTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);
    private static final SearchCriteria ALL = new SearchCriteria(null, null, List.of());

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelCatalogService catalog;

    @Test
    void readsANovelOrFailsWithItsId() {
        NovelEntity stored = entities.persist(novel("kept", "Kept", NovelStatus.ONGOING));

        assertThat(catalog.requireNovel(stored.getId()).title()).isEqualTo("Kept");
        assertThatThrownBy(() -> catalog.requireNovel(-1L))
                .isInstanceOf(NovelNotFoundException.class)
                .extracting(exception -> ((NovelNotFoundException) exception).code().name())
                .isEqualTo("NOVEL_NOT_FOUND");
    }

    @Test
    void readsTheNovelsThatExistAmongTheIds() {
        NovelEntity stored = entities.persist(novel("kept", "Kept", NovelStatus.COMPLETED));

        assertThat(catalog.novelsByIds(List.of(stored.getId(), -1L)))
                .containsOnlyKeys(stored.getId())
                .extractingByKey(stored.getId())
                .extracting(NovelResponse::status)
                .isEqualTo(NovelStatus.COMPLETED);
    }

    @Test
    void searchesInTheOrderAskedAndMapsTheNovels() {
        entities.persistAndFlush(novel("a", "Alpha", NovelStatus.COMPLETED));
        entities.persistAndFlush(novel("b", "Beta", NovelStatus.ONGOING));

        Page<NovelResponse> byTitle = catalog.search(ALL, new SearchOrder("title", false), FIRST_PAGE);
        Page<NovelResponse> oldest = catalog.search(ALL, new SearchOrder("recent", false),
                FIRST_PAGE.withSort(Sort.by("title").descending()));

        assertThat(byTitle.getContent()).extracting(NovelResponse::title).containsExactly("Alpha", "Beta");
        assertThat(byTitle.getContent().getFirst().status()).isEqualTo(NovelStatus.COMPLETED);
        assertThat(oldest.getContent()).extracting(NovelResponse::title).containsExactly("Alpha", "Beta");
    }

    @Test
    void searchesTheLoweredWordsAndFiltersTheStatus() {
        entities.persist(novel("dragon", "The Dragon", NovelStatus.ONGOING));
        entities.persist(novel("dragon-done", "Dragon Done", NovelStatus.COMPLETED));
        entities.persist(novel("other", "Other", NovelStatus.ONGOING));
        var popular = new SearchOrder("popularity", true);

        assertThat(catalog.search(new SearchCriteria("  DRAGON ", NovelStatus.ONGOING, List.of()), popular, FIRST_PAGE)
                .getContent()).extracting(NovelResponse::title).containsExactly("The Dragon");
        assertThat(catalog.search(new SearchCriteria(" ", null, List.of()), new SearchOrder("rating", true), FIRST_PAGE)
                .getTotalElements()).isEqualTo(3);
    }

    @Test
    void showsTheNovelWithItsGenresByNameItsRatingAndItsEditions() {
        GenreEntity romance = entities.persist(new GenreEntity("Romance"));
        GenreEntity action = entities.persist(new GenreEntity("Action"));
        NovelEntity novel = novel("saga", "Saga", NovelStatus.ONGOING);
        novel.setDescription("A long saga");
        novel.setGenres(Set.of(romance, action));
        Long novelId = entities.persistFlushFind(novel).getId();
        edition(novelId, "chikari", "saga");
        edition(novelId, "legacy", "saga");
        entities.clear();

        NovelDetailResponse detail = catalog.detail(novelId);

        assertThat(detail.title()).isEqualTo("Saga");
        assertThat(detail.description()).isEqualTo("A long saga");
        assertThat(detail.genres()).extracting(GenreResponse::name).containsExactly("Action", "Romance");
        assertThat(detail.averageRating()).isZero();
        assertThat(detail.ratingCount()).isZero();
        assertThat(detail.editions()).extracting(EditionResponse::source).containsExactly("chikari", "legacy");
    }

    @Test
    void failsToShowAnUnknownNovel() {
        assertThatThrownBy(() -> catalog.detail(-1L)).isInstanceOf(NovelNotFoundException.class);
    }

    @Test
    void anAbsorbedIdShowsTheWorkItWasMergedIntoAtTheEndOfTheChain() {
        Long kept = entities.persistFlushFind(novel("kept", "Kept", NovelStatus.ONGOING)).getId();
        merged(kept, kept + 1_000);
        merged(kept + 1_000, kept + 2_000);
        entities.clear();

        assertThat(catalog.detail(kept + 2_000).id()).isEqualTo(kept);
        assertThat(catalog.detail(kept + 1_000).id()).isEqualTo(kept);
        assertThatThrownBy(() -> catalog.detail(kept + 3_000)).isInstanceOf(NovelNotFoundException.class);
    }

    private void merged(Long kept, Long absorbed) {
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO work_merge (kept_novel_id, absorbed_novel_id, absorbed_title)
                        VALUES (:kept, :absorbed, 'Absorbed')
                        """)
                .setParameter("kept", kept)
                .setParameter("absorbed", absorbed)
                .executeUpdate();
    }

    private void edition(Long novelId, String source, String address) {
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        VALUES (:novel, :source, :address, 'en')
                        """)
                .setParameter("novel", novelId)
                .setParameter("source", source)
                .setParameter("address", address)
                .executeUpdate();
    }

    private static NovelEntity novel(String slug, String title, NovelStatus status) {
        return new NovelEntity(slug, title, "Author", status);
    }
}
