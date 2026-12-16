package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import org.hibernate.exception.ConstraintViolationException;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterLookupServiceTest.NovelEdition;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class ChapterRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterRepository chapters;

    @Test
    void twoEditionsOfAWorkHoldTheSameNumberButAnEditionHoldsItOnce() {
        NovelEdition novel = novel("saga");
        NovelEdition second = ChapterLookupServiceTest.edition(entities, novel.novelId(), "second");
        chapter(novel, 1);
        chapter(second, 1);
        entities.flush();

        assertThat(chapters.summaries(novel.novelId())).extracting(ChapterResponse::editionId)
                .containsExactly(novel.id(), second.id());
        assertThatThrownBy(() -> chapter(novel, 1)).isInstanceOf(ConstraintViolationException.class)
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
    void listsTheChaptersByTheirNumberAtTheSourceThenByTheirOrdinal() {
        NovelEdition novel = novel("saga");
        long second = chapter(novel, 2);
        long first = chapter(novel, 1);
        long interlude = chapter(novel, 3);
        entities.getEntityManager().createNativeQuery("UPDATE chapters SET source_number = 1.5 WHERE id = :id")
                .setParameter("id", interlude).executeUpdate();

        assertThat(chapters.summaries(novel.novelId())).extracting(ChapterResponse::id)
                .containsExactly(first, interlude, second);
    }

    @Test
    void listsThePublicationDateTheSourceGaveBesideTheDateTheServerLearntOfTheChapter() {
        NovelEdition novel = novel("dated");
        long dated = chapter(novel, 1);
        long undated = chapter(novel, 2);
        Instant published = Instant.parse("2026-12-09T08:00:00Z");

        entities.flush();
        entities.getEntityManager().createNativeQuery("UPDATE chapters SET published_at = :published WHERE id = :id")
                .setParameter("published", published).setParameter("id", dated).executeUpdate();
        entities.clear();

        assertThat(chapters.summaries(novel.novelId())).extracting(ChapterResponse::publishedAt)
                .containsExactly(published, null);
        assertThat(chapters.findSummaryById(undated)).get().extracting(ChapterResponse::createdAt)
                .isNotNull();
    }

    @Test
    void readsTheChaptersOfTheIdsThatExist() {
        NovelEdition saga = novel("saga");
        long first = chapter(saga, 1);
        long other = chapter(novel("other"), 1);

        assertThat(chapters.findSummariesByIdIn(List.of(first, other, -1L))).extracting(ChapterResponse::id)
                .containsExactlyInAnyOrder(first, other);
        assertThat(chapters.findSummaryById(-1L)).isEmpty();
    }

    private NovelEdition novel(String slug) {
        return ChapterLookupServiceTest.novel(entities, slug);
    }

    private long chapter(NovelEdition edition, int number) {
        return ChapterLookupServiceTest.chapter(entities, edition, number, "Chapter " + number);
    }
}
