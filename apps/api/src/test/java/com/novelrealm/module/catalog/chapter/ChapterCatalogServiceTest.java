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
import com.novelrealm.module.catalog.edition.EditionNotFoundException;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

@DataJpaTest
@RecordApplicationEvents
@Import({PostgresContainerConfiguration.class, ChapterCatalogService.class, ChapterIndexService.class,
        EditionService.class, WorkMergeLogService.class})
class ChapterCatalogServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterCatalogService chapterCatalogService;

    @Autowired
    private ApplicationEvents published;

    @Test
    void readsAChapterWithItsText() {
        NovelEdition edition = novel(entities, "saga");
        long novelId = edition.novelId();
        ChapterImportRequest opening =
                new ChapterImportRequest(novelId, 1, BigDecimal.ONE, null, "Opening", "Once upon a time");
        // Read back as stored: the database keeps the creation time to the microsecond.
        long chapterId = Objects.requireNonNull(
                entities.persistAndGetId(new ChapterEntity(edition.id(), opening, "Opening"), Long.class));
        entities.flush();
        entities.clear();
        ChapterEntity chapter = Objects.requireNonNull(entities.find(ChapterEntity.class, chapterId));

        ChapterDetailResponse detail = chapterCatalogService.requireDetail(chapter.getId());

        assertThat(detail.novelId()).isEqualTo(novelId);
        assertThat(detail.chapterNumber()).isEqualTo(1);
        assertThat(detail.content()).isEqualTo("Once upon a time");
        assertThat(detail.createdAt()).isNotNull();
        assertThat(chapterCatalogService.requireChapter(chapter.getId()))
                .isEqualTo(new ChapterResponse(chapter.getId(), novelId, edition.id(), 1, "Opening", null,
                        chapter.getCreatedAt()));
        assertThat(chapterCatalogService.requireContent(chapter.getId())).isEqualTo("Once upon a time");
    }

    @Test
    void listsTheChaptersOfANovelInReadingOrder() {
        NovelEdition edition = novel(entities, "saga");
        entities.persist(chapter(edition, 2, "Second"));
        entities.persist(chapter(edition, 1, "First"));

        assertThat(chapterCatalogService.chaptersOfNovel(edition.novelId()))
                .extracting(ChapterResponse::title)
                .containsExactly("First", "Second");
    }

    @Test
    void readsTheChaptersAndTextsThatExistAmongTheIds() {
        ChapterEntity chapter = entities.persist(chapter(novel(entities, "saga"), 1, "Opening"));

        assertThat(chapterCatalogService.chaptersByIds(List.of(chapter.getId(), -1L)))
                .containsOnlyKeys(chapter.getId());
        assertThat(chapterCatalogService.contentsByIds(List.of(chapter.getId(), -1L)))
                .containsExactlyEntriesOf(Map.of(chapter.getId(), "Text of 1"));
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
    void storesAChapterOnceInItsEditionWithItsSourceNumberAndReportsItsNumbers() {
        NovelEdition edition = novel(entities, "saga");
        long novelId = edition.novelId();
        ChapterImportRequest first =
                new ChapterImportRequest(novelId, 1, new BigDecimal("1.00"), null, "Opening", "Text");

        assertThat(chapterCatalogService.addChapter(edition.id(), first)).isTrue();
        assertThat(chapterCatalogService.chapterNumbers(edition.id())).containsExactly(1);
        assertThat(chapterCatalogService.highestChapterNumber(edition.id())).isEqualTo(1);
        assertThat(chapterCatalogService.hasChapter(edition.id(), 1)).isTrue();
        assertThat(chapterCatalogService.hasChapter(edition.id(), 2)).isFalse();
        ChapterEntity stored = entities.getEntityManager()
                .createQuery("select c from ChapterEntity c", ChapterEntity.class)
                .getSingleResult();
        assertThat(stored.getSourceNumber()).isEqualByComparingTo("1");
        assertThat(stored.getEditionId()).isEqualTo(edition.id());

        assertThat(chapterCatalogService.addChapter(edition.id(), first)).isFalse();
    }

    @Test
    void storesATitleLongerThanItsColumnCut() {
        NovelEdition edition = novel(entities, "saga");
        String title = "t".repeat(ChapterCatalogService.TITLE_MAX_LENGTH + 40);
        ChapterImportRequest longTitled =
                new ChapterImportRequest(edition.novelId(), 1, BigDecimal.ONE, null, title, "Text");

        assertThat(chapterCatalogService.addChapter(edition.id(), longTitled)).isTrue();
        assertThat(chapterCatalogService.chaptersOfNovel(edition.novelId())).singleElement()
                .extracting(ChapterResponse::title)
                .isEqualTo("t".repeat(ChapterCatalogService.TITLE_MAX_LENGTH));
    }

    @Test
    void reportsAnIntegrityErrorOtherThanAChapterStoredMeanwhile() {
        NovelEdition edition = novel(entities, "saga");
        ChapterImportRequest outOfRange =
                new ChapterImportRequest(edition.novelId(), 1, new BigDecimal("1000000000"), null, "Opening", "Text");

        assertThatThrownBy(() -> chapterCatalogService.addChapter(edition.id(), outOfRange))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aChapterTheIngestionStoresShowsInTheListOfItsNovelAtOnce() {
        NovelEdition edition = novel(entities, "saga");
        long novelId = edition.novelId();
        chapterCatalogService.addChapter(edition.id(),
                new ChapterImportRequest(novelId, 1, BigDecimal.ONE, null, "Opening", "Text"));
        assertThat(chapterCatalogService.chaptersOfNovel(novelId)).hasSize(1);

        chapterCatalogService.addChapter(edition.id(),
                new ChapterImportRequest(novelId, 2, BigDecimal.TWO, null, "Bridge", "Text"));

        assertThat(chapterCatalogService.chaptersOfNovel(novelId)).extracting(ChapterResponse::title)
                .containsExactly("Opening", "Bridge");
    }

    @Test
    void listsTheChaptersOfAnEditionUnderTheTagOfItsNovel() {
        NovelEdition edition = novel(entities, "saga");
        entities.persist(chapter(edition, 2, "Second"));
        entities.persist(chapter(edition, 1, "First"));
        entities.persist(chapter(novel(entities, "other"), 1, "Elsewhere"));

        ChapterIndexService.ChapterIndex index = chapterCatalogService.indexOfEdition(edition.id());

        assertThat(index.chapters()).extracting(ChapterResponse::title).containsExactly("First", "Second");
        assertThat(index.chapters()).extracting(ChapterResponse::editionId).containsOnly(edition.id());
        assertThat(index.tag()).isEqualTo(chapterCatalogService.indexOf(edition.novelId()).tag());
    }

    @Test
    void failsForTheChaptersOfAnUnknownEdition() {
        assertThatThrownBy(() -> chapterCatalogService.indexOfEdition(-1L))
                .isInstanceOf(EditionNotFoundException.class);
    }

    @Test
    void announcesTheChaptersARunAddedToANovelThatHadSome() {
        NovelEdition edition = novel(entities, "saga");
        long novelId = edition.novelId();
        entities.persist(chapter(edition, 1, "First"));
        ChapterEntity second = entities.persist(chapter(edition, 2, "Second"));
        entities.persist(chapter(edition, 3, "Third"));

        chapterCatalogService.announceAdded(edition.id(), List.of(3, 2));

        assertThat(published.stream(ChaptersAddedEvent.class))
                .containsExactly(new ChaptersAddedEvent(novelId, edition.id(), second.getId(), 2));
    }

    @Test
    void theNumbersOfAnEditionLeaveThoseOfTheOtherEditionsOfItsWork() {
        NovelEdition edition = novel(entities, "saga");
        NovelEdition merged = edition(entities, edition.novelId(), "merged");
        entities.persist(chapter(edition, 1, "First"));
        entities.persist(chapter(edition, 2, "Second"));
        ChapterImportRequest merged1 =
                new ChapterImportRequest(edition.novelId(), 1, BigDecimal.ONE, null, "One", "Text");

        assertThat(chapterCatalogService.addChapter(merged.id(), merged1)).isTrue();
        assertThat(chapterCatalogService.chapterNumbers(merged.id())).containsExactly(1);
        assertThat(chapterCatalogService.highestChapterNumber(merged.id())).isEqualTo(1);
        assertThat(chapterCatalogService.hasChapter(merged.id(), 2)).isFalse();
        assertThat(chapterCatalogService.chaptersOfEdition(merged.id())).extracting(ChapterResponse::title)
                .containsExactly("One");
        assertThat(chapterCatalogService.chaptersOfNovel(edition.novelId())).hasSize(3);
    }

    @Test
    void announcesTheChaptersARunAddedToOneEditionOfAMergedWork() {
        NovelEdition edition = novel(entities, "saga");
        NovelEdition merged = edition(entities, edition.novelId(), "merged");
        entities.persist(chapter(edition, 1, "First"));
        entities.persist(chapter(edition, 2, "Second"));
        entities.persist(chapter(merged, 1, "One"));
        ChapterEntity two = entities.persist(chapter(merged, 2, "Two"));

        chapterCatalogService.announceAdded(merged.id(), List.of(2));

        assertThat(published.stream(ChaptersAddedEvent.class))
                .containsExactly(new ChaptersAddedEvent(edition.novelId(), merged.id(), two.getId(), 1));
    }

    @Test
    void theListOfAWorkShowsItsDefaultEditionOnceAMergeBroughtInAnother() {
        NovelEdition edition = novel(entities, "saga");
        NovelEdition merged = edition(entities, edition.novelId(), "merged");
        entities.persist(chapter(edition, 1, "First"));
        entities.persist(chapter(merged, 1, "One"));
        entities.persist(chapter(merged, 2, "Two"));

        ChapterIndexService.ChapterIndex index = chapterCatalogService.indexOf(edition.novelId());

        assertThat(index.chapters()).extracting(ChapterResponse::title).containsExactly("First");
        assertThat(index.tag()).isEqualTo(chapterCatalogService.indexOfEdition(merged.id()).tag());
    }

    @Test
    void anAbsorbedIdListsTheChaptersOfTheWorkThatHoldsItsEditionsNow() {
        NovelEdition kept = novel(entities, "kept");
        entities.persist(chapter(kept, 1, "First"));
        long absorbedId = kept.novelId() + 1_000;
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO work_merge (kept_novel_id, absorbed_novel_id, absorbed_title)
                        VALUES (:kept, :absorbed, 'Absorbed')
                        """)
                .setParameter("kept", kept.novelId())
                .setParameter("absorbed", absorbedId)
                .executeUpdate();

        assertThat(chapterCatalogService.indexOf(absorbedId).chapters()).extracting(ChapterResponse::title)
                .containsExactly("First");
        assertThat(chapterCatalogService.indexOf(absorbedId + 1).chapters()).isEmpty();
    }

    @Test
    void movesTheChaptersOfAnAbsorbedWorkToTheKeptOne() {
        NovelEdition absorbed = novel(entities, "absorbed");
        NovelEdition kept = novel(entities, "kept");
        entities.persist(chapter(absorbed, 1, "One"));
        entities.flush();

        chapterCatalogService.moveToWork(absorbed.novelId(), kept.novelId());
        entities.clear();

        assertThat(chapterCatalogService.chaptersOfNovel(absorbed.novelId())).isEmpty();
        assertThat(chapterCatalogService.chaptersOfNovel(kept.novelId())).singleElement().satisfies(chapter -> {
            assertThat(chapter.novelId()).isEqualTo(kept.novelId());
            assertThat(chapter.editionId()).isEqualTo(absorbed.id());
        });
    }

    @Test
    void announcesNothingOnTheFirstImportOfANovelNorForARunThatAddedNothing() {
        NovelEdition edition = novel(entities, "saga");
        entities.persist(chapter(edition, 1, "First"));
        entities.persist(chapter(edition, 2, "Second"));

        chapterCatalogService.announceAdded(edition.id(), List.of(1, 2));
        chapterCatalogService.announceAdded(edition.id(), List.of());

        assertThat(published.stream(ChaptersAddedEvent.class)).isEmpty();
    }

    /** A novel row and its edition, for the chapters to belong to: their entities are the other sub-features' own. */
    static NovelEdition novel(TestEntityManager entities, String slug) {
        Object[] ids = (Object[]) entities.getEntityManager()
                .createNativeQuery("""
                        WITH novel AS (
                            INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                            VALUES (:slug, :slug, 'Author', '', 'ONGOING', now(), now()) RETURNING id)
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        SELECT id, 'legacy', :slug, 'en' FROM novel RETURNING novel_id, id
                        """)
                .setParameter("slug", slug)
                .getSingleResult();

        return new NovelEdition(((Number) ids[0]).longValue(), ((Number) ids[1]).longValue());
    }

    /** Another edition of the novel, as a merge brings in. */
    static NovelEdition edition(TestEntityManager entities, long novelId, String address) {
        long id = ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                        VALUES (:novelId, 'other', :address, 'en', now()) RETURNING id
                        """)
                .setParameter("novelId", novelId)
                .setParameter("address", address)
                .getSingleResult()).longValue();

        return new NovelEdition(novelId, id);
    }

    /** A chapter of the edition, its number at the source being its number. */
    static ChapterEntity chapter(NovelEdition edition, int number, String title) {
        ChapterImportRequest imported =
                new ChapterImportRequest(edition.novelId(), number, BigDecimal.valueOf(number), null, title,
                        "Text of " + number);

        return new ChapterEntity(edition.id(), imported, title);
    }

    record NovelEdition(long novelId, long id) {}
}
