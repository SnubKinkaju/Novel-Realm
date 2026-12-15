package com.novelrealm.module.passage.anchor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageConfig;
import com.novelrealm.module.passage.annotation.PassageHashValidator;
import com.novelrealm.module.passage.annotation.PassageProperties;

/**
 * The backfill commits one chapter at a time as at a start: the test runs outside the rolled-back transaction of a
 * {@code @DataJpaTest}, and removes the reader and the novel it created.
 */
@DataJpaTest
@Import({PostgresContainerConfiguration.class, PassageAnchorBackfillJob.class, PassageAnchorService.class,
        PassageHashValidator.class, PassageConfig.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PassageAnchorBackfillJobTest {

    private static final String CONTENT = "First\nMiddle\nLast";
    private static final String ALONE = "Alone";

    @Autowired
    private PassageAnchorBackfillJob job;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private ChapterCatalogService chapterCatalog;

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private JdbcClient jdbc;
    private long reader;
    private long chapter;
    private long aloneChapter;

    @BeforeEach
    void createReaderAndChapters() {
        jdbc = JdbcClient.create(dataSource);
        reader = jdbc.sql("""
                        INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                        VALUES (:pseudo, :pseudo || '@probe.test', 'LOCAL', now(), now()) RETURNING id
                        """)
                .param("pseudo", "backfill-" + suffix)
                .query(Long.class)
                .single();
        long novel = jdbc.sql("""
                        WITH novel AS (
                            INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                            VALUES (:slug, 'Title', 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id),
                        edition AS (
                            INSERT INTO novel_editions (novel_id, source, address, language)
                            SELECT id, 'legacy', :slug, 'en' FROM novel)
                        SELECT id FROM novel
                        """)
                .param("slug", "backfill-" + suffix)
                .query(Long.class)
                .single();
        chapter = chapter(novel, 1, CONTENT);
        aloneChapter = chapter(novel, 2, ALONE);
    }

    @AfterEach
    void removeReaderAndNovel() {
        jdbc.sql("DELETE FROM users WHERE pseudo = :pseudo").param("pseudo", "backfill-" + suffix).update();
        jdbc.sql("DELETE FROM novels WHERE slug = :slug").param("slug", "backfill-" + suffix).update();
    }

    @Test
    void fillsTheNeighboursOfTheBlockEachRowStandsOnTodayAndTheExcerptOfTheComments() {
        long first = annotation(chapter, 0, "First", "COMMENT");
        long moved = annotation(chapter, 7, "Last", "REACTION");
        long gone = annotation(chapter, 1, "Gone", "COMMENT");
        long single = annotation(aloneChapter, 0, ALONE, "REACTION");
        long aloneComment = annotation(aloneChapter, 0, ALONE, "COMMENT");

        assertThat(job.backfill()).isEqualTo(3);

        assertThat(stored(first)).containsEntry("prev_hash", null)
                .containsEntry("next_hash", hash("Middle")).containsEntry("excerpt", "First")
                .containsEntry("block_index", 0);
        assertThat(stored(moved)).containsEntry("prev_hash", hash("Middle"))
                .containsEntry("next_hash", null).containsEntry("excerpt", null)
                .containsEntry("block_index", 7);
        assertThat(stored(gone)).containsEntry("prev_hash", null)
                .containsEntry("next_hash", null).containsEntry("excerpt", null);
        assertThat(stored(single)).containsEntry("prev_hash", null)
                .containsEntry("next_hash", null).containsEntry("excerpt", null);
        assertThat(stored(aloneComment)).containsEntry("excerpt", ALONE);
    }

    @Test
    void fillsTheNeighboursOfTheQuotesAndHighlightsAQuoteOverSeveralBlocksByItsWholeRange() {
        long highlight = annotation(chapter, 0, "First", "HIGHLIGHT");
        long quote = annotation(chapter, 3, "Middle", "QUOTE");
        long range = quote(chapter, 4, "Middle", "Last");
        long brokenRange = quote(chapter, 1, "Middle", "First");

        assertThat(job.backfill()).isEqualTo(3);

        assertThat(stored(highlight)).containsEntry("prev_hash", null)
                .containsEntry("next_hash", hash("Middle")).containsEntry("excerpt", null);
        assertThat(stored(quote)).containsEntry("prev_hash", hash("First"))
                .containsEntry("next_hash", hash("Last")).containsEntry("block_index", 3);
        assertThat(stored(range)).containsEntry("prev_hash", hash("First"))
                .containsEntry("next_hash", hash("Last")).containsEntry("excerpt", null);
        assertThat(stored(brokenRange)).containsEntry("prev_hash", null).containsEntry("next_hash", null);
    }

    @Test
    void fillsNothingTheSecondTime() {
        long first = annotation(chapter, 0, "First", "COMMENT");
        job.backfill();
        jdbc.sql("UPDATE passage_annotation SET excerpt = 'Kept' WHERE id = :id").param("id", first).update();

        assertThat(job.backfill()).isZero();
        assertThat(stored(first)).containsEntry("excerpt", "Kept");
    }

    @Test
    void leavesAChapterItCannotReadForTheNextStart() {
        long unreadable = annotation(chapter, 0, "First", "COMMENT");
        when(chapterCatalog.requireContent(chapter)).thenThrow(new IllegalStateException("No text"));

        assertThat(job.backfill()).isZero();
        assertThat(stored(unreadable)).containsEntry("excerpt", null);
    }

    @Test
    void doesNotRunAtTheStartWhileItIsOff() {
        PassageAnnotationRepository repository = mock(PassageAnnotationRepository.class);
        PassageAnchorService anchors = mock(PassageAnchorService.class);
        PassageAnchorBackfillJob off = new PassageAnchorBackfillJob(
                repository, anchors, mock(PlatformTransactionManager.class), new PassageProperties(true, false));

        off.backfillAtStart();

        verifyNoInteractions(repository, anchors);
    }

    private long chapter(long novel, int number, String content) {
        long id = jdbc.sql("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at,
                            updated_at)
                        SELECT :novel, id, :number, 'Chapter', :content, now(), now()
                        FROM novel_editions WHERE novel_id = :novel RETURNING id
                        """)
                .param("novel", novel)
                .param("number", number)
                .param("content", content)
                .query(Long.class)
                .single();
        when(chapterCatalog.requireContent(id)).thenReturn(content);

        return id;
    }

    private long annotation(long chapterId, int blockIndex, String block, String kind) {
        return jdbc.sql("""
                        INSERT INTO passage_annotation (chapter_id, user_id, block_index, text_hash, start_offset,
                            end_offset, kind, body, emoji, created_at)
                        VALUES (:chapter, :user, :block, :hash, 0, 0, :kind,
                            CASE WHEN :kind = 'COMMENT' THEN 'Text' END,
                            CASE WHEN :kind = 'REACTION' THEN '🔥' END, now())
                        RETURNING id
                        """)
                .param("chapter", chapterId)
                .param("user", reader)
                .param("block", blockIndex)
                .param("hash", hash(block))
                .param("kind", kind)
                .query(Long.class)
                .single();
    }

    /** A quote over two blocks, from the first to the second, stored at {@code blockIndex}. */
    private long quote(long chapterId, int blockIndex, String first, String second) {
        return jdbc.sql("""
                        INSERT INTO passage_annotation (chapter_id, user_id, block_index, text_hash, start_offset,
                            end_offset, kind, quoted_text, end_block_index, quote_range_hash, created_at)
                        VALUES (:chapter, :user, :block, :hash, 0, 1, 'QUOTE', 'Quoted', :block + 1, :range, now())
                        RETURNING id
                        """)
                .param("chapter", chapterId)
                .param("user", reader)
                .param("block", blockIndex)
                .param("hash", hash(first))
                .param("range", PassageAnchorService.rangeHash(List.of(hash(first), hash(second))))
                .query(Long.class)
                .single();
    }

    private Map<String, @Nullable Object> stored(long annotationId) {
        return jdbc.sql("""
                        SELECT block_index, prev_hash, next_hash, excerpt FROM passage_annotation WHERE id = :id
                        """)
                .param("id", annotationId)
                .query()
                .singleRow();
    }

    private static String hash(String block) {
        return ChapterCatalogService.hashBlock(block);
    }
}
