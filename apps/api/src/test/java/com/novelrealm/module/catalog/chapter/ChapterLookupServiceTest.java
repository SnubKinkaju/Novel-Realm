package com.novelrealm.module.catalog.chapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, ChapterLookupService.class})
class ChapterLookupServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private ChapterLookupService chapterLookup;

    @Test
    void readsAChapterByItsId() {
        NovelEdition edition = novel(entities, "saga");
        long chapterId = chapter(entities, edition, 1, "Opening");
        entities.clear();

        ChapterResponse chapter = chapterLookup.requireChapter(chapterId);

        assertThat(chapter).isEqualTo(new ChapterResponse(chapterId, edition.novelId(), edition.id(), 1, "Opening",
                "/c/1", chapter.createdAt()));
        assertThat(chapter.createdAt()).isNotNull();
        assertThat(chapterLookup.exists(chapterId)).isTrue();
        assertThat(chapterLookup.exists(-1L)).isFalse();
    }

    @Test
    void listsTheChaptersOfANovelInReadingOrder() {
        NovelEdition edition = novel(entities, "saga");
        chapter(entities, edition, 2, "Second");
        chapter(entities, edition, 1, "First");

        assertThat(chapterLookup.chaptersOfNovel(edition.novelId())).extracting(ChapterResponse::title)
                .containsExactly("First", "Second");
    }

    @Test
    void readsTheChaptersThatExistAmongTheIds() {
        long chapterId = chapter(entities, novel(entities, "saga"), 1, "Opening");

        assertThat(chapterLookup.chaptersByIds(List.of(chapterId, -1L))).containsOnlyKeys(chapterId);
        assertThat(chapterLookup.chaptersByIds(List.of())).isEmpty();
    }

    @Test
    void failsForAnUnknownChapterWithItsId() {
        assertThatThrownBy(() -> chapterLookup.requireChapter(-1L))
                .isInstanceOf(ChapterNotFoundException.class)
                .extracting(exception -> ((ChapterNotFoundException) exception).code().name())
                .isEqualTo("CHAPTER_NOT_FOUND");
    }

    @Test
    void movesTheChaptersOfAnAbsorbedWorkToTheKeptOne() {
        NovelEdition absorbed = novel(entities, "absorbed");
        NovelEdition kept = novel(entities, "kept");
        chapter(entities, absorbed, 1, "One");

        chapterLookup.moveToWork(absorbed.novelId(), kept.novelId());
        entities.clear();

        assertThat(chapterLookup.chaptersOfNovel(absorbed.novelId())).isEmpty();
        assertThat(chapterLookup.chaptersOfNovel(kept.novelId())).singleElement().satisfies(chapter -> {
            assertThat(chapter.novelId()).isEqualTo(kept.novelId());
            assertThat(chapter.editionId()).isEqualTo(absorbed.id());
        });
    }

    /** A novel row and its edition, for the chapters to belong to: their entities are the other sub-features' own. */
    static NovelEdition novel(TestEntityManager entities, String slug) {
        Object[] ids = (Object[]) entities.getEntityManager()
                .createNativeQuery("""
                        WITH novel AS (
                            INSERT INTO novels (title, author, created_at, updated_at)
                            VALUES (:slug, 'Author', now(), now()) RETURNING id)
                        INSERT INTO novel_editions (novel_id, source, address, language)
                        SELECT id, 'romans', '/roman/' || :slug, 'fr' FROM novel RETURNING novel_id, id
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

    /** A chapter of the edition at {@code /c/<number>}, its number at the source being its number. */
    static long chapter(TestEntityManager entities, NovelEdition edition, int number, String title) {
        return ((Number) entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, source_number, address,
                                              created_at)
                        VALUES (:novel, :edition, :number, :title, :number, '/c/' || :number, LOCALTIMESTAMP)
                        RETURNING id
                        """)
                .setParameter("novel", edition.novelId())
                .setParameter("edition", edition.id())
                .setParameter("number", number)
                .setParameter("title", title)
                .getSingleResult()).longValue();
    }

    /** The log of a merge that absorbed this id into the kept work. */
    static void merged(TestEntityManager entities, long keptId, long absorbedId) {
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO work_merge (kept_novel_id, absorbed_novel_id, absorbed_title)
                        VALUES (:kept, :absorbed, 'Absorbed')
                        """)
                .setParameter("kept", keptId)
                .setParameter("absorbed", absorbedId)
                .executeUpdate();
    }

    record NovelEdition(long novelId, long id) {}
}
