package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.hibernate.exception.ConstraintViolationException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterCatalogServiceTest.NovelEdition;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class ChapterRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterRepository chapters;

    @Test
    void findsTheHighestNumberOfAnEditionOrZero() {
        NovelEdition novel = novel("saga");
        NovelEdition empty = novel("empty");
        chapter(novel, 3);
        chapter(novel, 12);
        chapter(ChapterCatalogServiceTest.edition(entities, novel.novelId(), "second"), 30);
        chapter(novel("other"), 40);

        assertThat(chapters.findMaxChapterNumber(novel.id())).isEqualTo(12);
        assertThat(chapters.findMaxChapterNumber(empty.id())).isZero();
    }

    @Test
    void listsTheNumbersOfAnEditionOnly() {
        NovelEdition novel = novel("saga");
        chapter(novel, 1);
        chapter(novel, 2);
        chapter(ChapterCatalogServiceTest.edition(entities, novel.novelId(), "second"), 3);
        chapter(novel("other"), 4);

        assertThat(chapters.findChapterNumbersByEditionId(novel.id())).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void twoEditionsOfAWorkHoldTheSameNumberButAnEditionHoldsItOnce() {
        NovelEdition novel = novel("saga");
        NovelEdition second = ChapterCatalogServiceTest.edition(entities, novel.novelId(), "second");
        chapter(novel, 1);
        chapter(second, 1);
        entities.flush();

        assertThat(chapters.countByEditionId(novel.id())).isOne();
        assertThat(chapters.countByEditionId(second.id())).isOne();
        assertThatThrownBy(() -> {
            chapter(novel, 1);
            entities.flush();
        }).isInstanceOf(ConstraintViolationException.class)
                .extracting(violation -> ((ConstraintViolationException) violation).getConstraintName())
                .isEqualTo("chapters_edition_chapter_uq");
    }

    @Test
    void movesTheChaptersOfAnAbsorbedWorkToTheKeptWork() {
        NovelEdition absorbed = novel("absorbed");
        NovelEdition kept = novel("kept");
        chapter(absorbed, 1);
        chapter(absorbed, 2);
        chapter(kept, 1);

        int moved = chapters.moveToWork(absorbed.novelId(), kept.novelId());
        entities.clear();

        assertThat(moved).isEqualTo(2);
        assertThat(chapters.summaries(absorbed.novelId())).isEmpty();
        assertThat(chapters.summaries(kept.novelId())).extracting(ChapterResponse::editionId)
                .containsExactly(absorbed.id(), kept.id(), absorbed.id());
    }

    @Test
    void readsTheTextOfTheChaptersAskedFor() {
        NovelEdition novel = novel("saga");
        ChapterEntity first = chapter(novel, 1);
        chapter(novel, 2);

        List<ChapterRepository.ContentProjection> contents = chapters.findContentByIdIn(List.of(first.getId(), -1L));

        assertThat(contents).singleElement().satisfies(view -> {
            assertThat(view.getId()).isEqualTo(first.getId());
            assertThat(view.getContent()).isEqualTo("Text of 1");
        });
    }

    @Test
    void listsTheChaptersByTheirNumberAtTheSourceThenByTheirOrdinal() {
        NovelEdition novel = novel("saga");
        ChapterEntity second = chapter(novel, 2);
        ChapterEntity first = chapter(novel, 1);
        ChapterImportRequest imported =
                new ChapterImportRequest(novel.novelId(), 3, new BigDecimal("1.5"), null, "Interlude", "");
        ChapterEntity interlude = entities.persist(new ChapterEntity(novel.id(), imported, "Interlude"));
        entities.flush();

        assertThat(chapters.summaries(novel.novelId())).extracting(ChapterResponse::id)
                .containsExactly(first.getId(), interlude.getId(), second.getId());
    }

    @Test
    void listsThePublicationDateTheSourceGaveBesideTheDateTheServerLearntOfTheChapter() {
        NovelEdition novel = novel("dated");
        ChapterEntity dated = chapter(novel, 1);
        ChapterEntity undated = chapter(novel, 2);
        Instant published = Instant.parse("2026-12-09T08:00:00Z");

        entities.flush();
        entities.getEntityManager().createNativeQuery("UPDATE chapters SET published_at = :published WHERE id = :id")
                .setParameter("published", published).setParameter("id", dated.getId()).executeUpdate();
        entities.clear();

        assertThat(chapters.summaries(novel.novelId())).extracting(ChapterResponse::publishedAt)
                .containsExactly(published, null);
        assertThat(chapters.findSummaryById(undated.getId())).get().extracting(ChapterResponse::createdAt)
                .isNotNull();
    }

    private NovelEdition novel(String slug) {
        return ChapterCatalogServiceTest.novel(entities, slug);
    }

    private ChapterEntity chapter(NovelEdition edition, int number) {
        return entities.persist(ChapterCatalogServiceTest.chapter(edition, number, "Chapter " + number));
    }
}
