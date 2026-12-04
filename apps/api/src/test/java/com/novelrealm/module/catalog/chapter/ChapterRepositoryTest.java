package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class ChapterRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterRepository chapters;

    @Test
    void findsTheHighestNumberOfANovelOrZero() {
        long novel = novel("saga");
        long empty = novel("empty");
        chapter(novel, 3);
        chapter(novel, 12);
        chapter(novel("other"), 40);

        assertThat(chapters.findMaxChapterNumber(novel)).isEqualTo(12);
        assertThat(chapters.findMaxChapterNumber(empty)).isZero();
    }

    @Test
    void listsTheNumbersOfANovelOnly() {
        long novel = novel("saga");
        chapter(novel, 1);
        chapter(novel, 2);
        chapter(novel("other"), 3);

        assertThat(chapters.findChapterNumbersByNovelId(novel)).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void countsTheChaptersOfEachNovel() {
        long saga = novel("saga");
        long tale = novel("tale");
        chapter(saga, 1);
        chapter(saga, 2);
        chapter(tale, 1);

        assertThat(chapters.countChaptersPerNovel()).containsExactlyInAnyOrder(
                new NovelChapterCountProjection(saga, 2), new NovelChapterCountProjection(tale, 1));
    }

    @Test
    void readsTheTextOfTheChaptersAskedFor() {
        long novel = novel("saga");
        ChapterEntity first = chapter(novel, 1);
        chapter(novel, 2);

        List<ChapterRepository.ContentProjection> contents = chapters.findContentByIdIn(List.of(first.getId(), -1L));

        assertThat(contents).singleElement().satisfies(view -> {
            assertThat(view.getId()).isEqualTo(first.getId());
            assertThat(view.getContent()).isEqualTo("Text of 1");
        });
    }

    private long novel(String slug) {
        return ChapterCatalogServiceTest.novel(entities, slug);
    }

    private ChapterEntity chapter(long novelId, int number) {
        return entities.persist(new ChapterEntity(novelId, number, "Chapter " + number, "Text of " + number));
    }
}
