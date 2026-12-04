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
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.genre.GenreResponse;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NovelCatalogService.class})
class NovelCatalogServiceTest {

    private static final PageRequest FIRST_PAGE = PageRequest.of(0, 10);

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
                .hasMessage("Aucun novel trouvé avec l'id -1");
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
    void sortsByThePageAndMapsTheNovels() {
        entities.persistAndFlush(novel("a", "Alpha", NovelStatus.COMPLETED));
        entities.persistAndFlush(novel("b", "Beta", NovelStatus.ONGOING));

        Page<NovelResponse> byTitle = catalog.search(null, null, null, FIRST_PAGE.withSort(Sort.by("title")));
        Page<NovelResponse> newest = catalog.search(null, null, null,
                FIRST_PAGE.withSort(Sort.by("createdAt").descending()));

        assertThat(byTitle.getContent()).extracting(NovelResponse::title).containsExactly("Alpha", "Beta");
        assertThat(byTitle.getContent().getFirst().status()).isEqualTo(NovelStatus.COMPLETED);
        assertThat(newest.getContent()).extracting(NovelResponse::title).containsExactly("Beta", "Alpha");
    }

    @Test
    void searchesTheLoweredWordsAndFiltersTheStatus() {
        entities.persist(novel("dragon", "The Dragon", NovelStatus.ONGOING));
        entities.persist(novel("dragon-done", "Dragon Done", NovelStatus.COMPLETED));
        entities.persist(novel("other", "Other", NovelStatus.ONGOING));

        assertThat(catalog.search("  DRAGON ", NovelStatus.ONGOING, null, FIRST_PAGE).getContent())
                .extracting(NovelResponse::title).containsExactly("The Dragon");
        assertThat(catalog.searchByPopularity("dragon", NovelStatus.COMPLETED, null, FIRST_PAGE).getContent())
                .extracting(NovelResponse::title).containsExactly("Dragon Done");
        assertThat(catalog.searchByRating(" ", null, null, FIRST_PAGE).getTotalElements()).isEqualTo(3);
    }

    @Test
    void showsTheNovelWithItsGenresByNameAndItsRating() {
        GenreEntity romance = entities.persist(new GenreEntity("Romance"));
        GenreEntity action = entities.persist(new GenreEntity("Action"));
        NovelEntity novel = novel("saga", "Saga", NovelStatus.ONGOING);
        novel.setDescription("A long saga");
        novel.setGenres(Set.of(romance, action));
        Long novelId = entities.persistFlushFind(novel).getId();
        entities.clear();

        NovelDetailResponse detail = catalog.detail(novelId);

        assertThat(detail.title()).isEqualTo("Saga");
        assertThat(detail.description()).isEqualTo("A long saga");
        assertThat(detail.genres()).extracting(GenreResponse::name).containsExactly("Action", "Romance");
        assertThat(detail.averageRating()).isZero();
        assertThat(detail.ratingCount()).isZero();
    }

    @Test
    void failsToShowAnUnknownNovel() {
        assertThatThrownBy(() -> catalog.detail(-1L)).isInstanceOf(NovelNotFoundException.class);
    }

    private static NovelEntity novel(String slug, String title, NovelStatus status) {
        return new NovelEntity(slug, title, "Author", status);
    }
}
