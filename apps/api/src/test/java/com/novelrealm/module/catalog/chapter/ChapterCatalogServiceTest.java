package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, ChapterCatalogService.class})
class ChapterCatalogServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterCatalogService chapterCatalogService;

    @Test
    void readsAChapterWithItsText() {
        long novelId = novel(entities, "saga");
        ChapterEntity chapter = entities.persist(new ChapterEntity(novelId, 1, "Opening", "Once upon a time"));

        ChapterDetailResponse detail = chapterCatalogService.requireDetail(chapter.getId());

        assertThat(detail.novelId()).isEqualTo(novelId);
        assertThat(detail.chapterNumber()).isEqualTo(1);
        assertThat(detail.content()).isEqualTo("Once upon a time");
        assertThat(detail.createdAt()).isNotNull();
        assertThat(chapterCatalogService.requireChapter(chapter.getId()))
                .isEqualTo(new ChapterResponse(chapter.getId(), novelId, 1, "Opening"));
        assertThat(chapterCatalogService.requireContent(chapter.getId())).isEqualTo("Once upon a time");
    }

    @Test
    void listsTheChaptersOfANovelInReadingOrder() {
        long novelId = novel(entities, "saga");
        entities.persist(new ChapterEntity(novelId, 2, "Second", "Text"));
        entities.persist(new ChapterEntity(novelId, 1, "First", "Text"));

        assertThat(chapterCatalogService.chaptersOfNovel(novelId))
                .extracting(ChapterResponse::title)
                .containsExactly("First", "Second");
    }

    @Test
    void readsTheChaptersAndTextsThatExistAmongTheIds() {
        long novelId = novel(entities, "saga");
        ChapterEntity chapter = entities.persist(new ChapterEntity(novelId, 1, "Opening", "Text"));

        assertThat(chapterCatalogService.chaptersByIds(List.of(chapter.getId(), -1L)))
                .containsOnlyKeys(chapter.getId());
        assertThat(chapterCatalogService.contentsByIds(List.of(chapter.getId(), -1L)))
                .containsExactlyEntriesOf(Map.of(chapter.getId(), "Text"));
    }

    @Test
    void failsForAnUnknownChapterWithItsId() {
        assertThatThrownBy(() -> chapterCatalogService.requireDetail(-1L))
                .isInstanceOf(ChapterNotFoundException.class)
                .hasMessage("Aucun chapitre trouvé avec l'id -1");
        assertThatThrownBy(() -> chapterCatalogService.requireChapter(-1L))
                .isInstanceOf(ChapterNotFoundException.class);
    }

    @Test
    void storesAChapterOnceWithItsSourceNumberAndReportsItsNumbers() {
        long novelId = novel(entities, "saga");
        ChapterImportRequest first = new ChapterImportRequest(novelId, 1, new BigDecimal("1.00"), "Opening", "Text");

        assertThat(chapterCatalogService.addChapter(first)).isTrue();
        assertThat(chapterCatalogService.chapterNumbers(novelId)).containsExactly(1);
        assertThat(chapterCatalogService.highestChapterNumber(novelId)).isEqualTo(1);
        assertThat(chapterCatalogService.hasChapter(novelId, 1)).isTrue();
        assertThat(chapterCatalogService.hasChapter(novelId, 2)).isFalse();
        assertThat(entities.getEntityManager()
                .createQuery("select c from ChapterEntity c", ChapterEntity.class)
                .getSingleResult().getSourceNumber())
                .isEqualByComparingTo("1");

        assertThat(chapterCatalogService.addChapter(first)).isFalse();
    }

    /** A novel row for the chapters to belong to: its entity is the novel sub-feature's own. */
    static long novel(TestEntityManager entities, String slug) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                        VALUES (:slug, :slug, 'Author', '', 'ONGOING', now(), now()) RETURNING id
                        """)
                .setParameter("slug", slug)
                .getSingleResult()).longValue();
    }
}
