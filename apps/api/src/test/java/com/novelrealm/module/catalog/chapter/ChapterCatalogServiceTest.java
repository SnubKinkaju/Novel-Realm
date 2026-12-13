package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@RecordApplicationEvents
@Import({PostgresContainerConfiguration.class, ChapterCatalogService.class, ChapterIndexService.class})
class ChapterCatalogServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterCatalogService chapterCatalogService;

    @Autowired
    private ApplicationEvents published;

    @Test
    void readsAChapterWithItsText() {
        long novelId = novel(entities, "saga");
        // Read back as stored: the database keeps the creation time to the microsecond.
        long chapterId = Objects.requireNonNull(
                entities.persistAndGetId(new ChapterEntity(novelId, 1, "Opening", "Once upon a time"), Long.class));
        entities.flush();
        entities.clear();
        ChapterEntity chapter = Objects.requireNonNull(entities.find(ChapterEntity.class, chapterId));

        ChapterDetailResponse detail = chapterCatalogService.requireDetail(chapter.getId());

        assertThat(detail.novelId()).isEqualTo(novelId);
        assertThat(detail.chapterNumber()).isEqualTo(1);
        assertThat(detail.content()).isEqualTo("Once upon a time");
        assertThat(detail.createdAt()).isNotNull();
        assertThat(chapterCatalogService.requireChapter(chapter.getId()))
                .isEqualTo(new ChapterResponse(chapter.getId(), novelId, 1, "Opening", chapter.getCreatedAt()));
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
                .extracting(exception -> ((ChapterNotFoundException) exception).code().name())
                .isEqualTo("CHAPTER_NOT_FOUND");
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

    @Test
    void storesATitleLongerThanItsColumnCut() {
        long novelId = novel(entities, "saga");
        String title = "t".repeat(ChapterCatalogService.TITLE_MAX_LENGTH + 40);

        assertThat(chapterCatalogService.addChapter(new ChapterImportRequest(novelId, 1, BigDecimal.ONE, title, "Text")))
                .isTrue();
        assertThat(chapterCatalogService.chaptersOfNovel(novelId)).singleElement()
                .extracting(ChapterResponse::title)
                .isEqualTo("t".repeat(ChapterCatalogService.TITLE_MAX_LENGTH));
    }

    @Test
    void reportsAnIntegrityErrorOtherThanAChapterStoredMeanwhile() {
        long novelId = novel(entities, "saga");
        ChapterImportRequest outOfRange =
                new ChapterImportRequest(novelId, 1, new BigDecimal("1000000000"), "Opening", "Text");

        assertThatThrownBy(() -> chapterCatalogService.addChapter(outOfRange))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aChapterTheIngestionStoresShowsInTheListOfItsNovelAtOnce() {
        long novelId = novel(entities, "saga");
        chapterCatalogService.addChapter(new ChapterImportRequest(novelId, 1, BigDecimal.ONE, "Opening", "Text"));
        assertThat(chapterCatalogService.chaptersOfNovel(novelId)).hasSize(1);

        chapterCatalogService.addChapter(new ChapterImportRequest(novelId, 2, BigDecimal.TWO, "Bridge", "Text"));

        assertThat(chapterCatalogService.chaptersOfNovel(novelId)).extracting(ChapterResponse::title)
                .containsExactly("Opening", "Bridge");
    }

    /** A novel row for the chapters to belong to: its entity is the novel sub-feature's own. */
    @Test
    void announcesTheChaptersARunAddedToANovelThatHadSome() {
        long novelId = novel(entities, "saga");
        entities.persist(new ChapterEntity(novelId, 1, "First", "Text"));
        ChapterEntity second = entities.persist(new ChapterEntity(novelId, 2, "Second", "Text"));
        entities.persist(new ChapterEntity(novelId, 3, "Third", "Text"));

        chapterCatalogService.announceAdded(novelId, List.of(3, 2));

        assertThat(published.stream(ChaptersAddedEvent.class))
                .containsExactly(new ChaptersAddedEvent(novelId, second.getId(), 2));
    }

    @Test
    void announcesNothingOnTheFirstImportOfANovelNorForARunThatAddedNothing() {
        long novelId = novel(entities, "saga");
        entities.persist(new ChapterEntity(novelId, 1, "First", "Text"));
        entities.persist(new ChapterEntity(novelId, 2, "Second", "Text"));

        chapterCatalogService.announceAdded(novelId, List.of(1, 2));
        chapterCatalogService.announceAdded(novelId, List.of());

        assertThat(published.stream(ChaptersAddedEvent.class)).isEmpty();
    }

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
