package com.novelrealm.module.passage.quote;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.quote.QuoteRepository.ChapterQuoteCountProjection;
import com.novelrealm.module.passage.quote.QuoteRepository.QuoteSearch;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class QuoteRepositoryTest {

    private static final String EVERY_TEXT = "%";
    private static final PageRequest NEWEST_FIRST =
            PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    private static final Instant LAST_WEEK = Instant.parse("2026-11-26T00:00:00Z");

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private QuoteRepository quotes;

    private long reader;
    private long chapter;
    private long otherChapter;

    @BeforeEach
    void seed() {
        reader = user("reader");
        long novel = novel("novel");
        chapter = chapter(novel, 1);
        otherChapter = chapter(novel("other"), 1);
    }

    @Test
    void listsTheQuotesOfTheReaderSinceTheDateTheNewestFirst() {
        quote(reader, chapter, "Old words", "2026-11-01T00:00:00Z");
        long recent = quote(reader, chapter, "Recent words", "2026-12-01T00:00:00Z");
        long newest = quote(reader, otherChapter, "Newest words", "2026-12-02T00:00:00Z");
        quote(user("other"), chapter, "Someone else", "2026-12-02T00:00:00Z");

        Page<PassageAnnotationEntity> page = quotes.findQuotes(search(List.of(), EVERY_TEXT, LAST_WEEK), NEWEST_FIRST);

        assertThat(page.getContent()).extracting(PassageAnnotationEntity::getId).containsExactly(newest, recent);
        assertThat(page.getTotalElements()).isEqualTo(2);
    }

    @Test
    void keepsTheQuotesWhoseTextMatchesAnEscapedPattern() {
        long percent = quote(reader, chapter, "Full 100% sure", "2026-12-01T00:00:00Z");
        quote(reader, chapter, "Full 100 times sure", "2026-12-01T00:00:01Z");

        Page<PassageAnnotationEntity> page =
                quotes.findQuotes(search(List.of(), "%100!%%", Instant.EPOCH), NEWEST_FIRST);

        assertThat(page.getContent()).extracting(PassageAnnotationEntity::getId).containsExactly(percent);
    }

    @Test
    void keepsTheQuotesOfTheGivenChaptersOnly() {
        long kept = quote(reader, chapter, "Kept", "2026-12-01T00:00:00Z");
        quote(reader, otherChapter, "Left out", "2026-12-01T00:00:00Z");

        Page<PassageAnnotationEntity> page = quotes.findQuotesInChapters(
                search(List.of(chapter), EVERY_TEXT, Instant.EPOCH), NEWEST_FIRST);

        assertThat(page.getContent()).extracting(PassageAnnotationEntity::getId).containsExactly(kept);
        assertThat(page.getTotalElements()).isEqualTo(1);
    }

    @Test
    void countsTheQuotesOfTheReaderPerChapter() {
        quote(reader, chapter, "One", "2026-12-01T00:00:00Z");
        quote(reader, chapter, "Two", "2026-12-01T00:00:00Z");
        quote(reader, otherChapter, "Three", "2026-12-01T00:00:00Z");
        entities.persist(PassageAnnotationEntity.reaction(reader, new Anchor(chapter, 0, "hash", null, null), "🔥"));

        List<ChapterQuoteCountProjection> counts = quotes.countQuotesByChapter(reader);

        assertThat(counts).extracting(ChapterQuoteCountProjection::getChapterId, ChapterQuoteCountProjection::getCount)
                .containsExactlyInAnyOrder(
                        tuple(chapter, 2L),
                        tuple(otherChapter, 1L));
    }

    private QuoteSearch search(List<Long> chapterIds, String pattern, Instant since) {
        return new QuoteSearch(reader, chapterIds, pattern, since);
    }

    @Test
    void loadsBothKindsOfAnchorAndTheirFrozenTextFromThePrivateCollection() {
        String text = "One\n\nTwo";
        long single = quote(reader, chapter, "Before", "2026-12-01T00:00:00Z");
        QuoteSpan span = new QuoteSpan(2, "span-hash");
        Long multiple = Objects.requireNonNull(entities.persistAndGetId(
                PassageAnnotationEntity.quote(reader, new Anchor(chapter, 1, "first", null, null), new Quotation(0, 3, text, span)),
                Long.class));
        entities.flush();
        entities.clear();

        assertThat(quotes.findById(single).orElseThrow().getQuoteSpan()).isNull();
        PassageAnnotationEntity saved = quotes.findById(multiple).orElseThrow();
        assertThat(saved.getQuoteSpan()).isEqualTo(span);
        assertThat(saved.getQuotedText()).isEqualTo(text);
    }

    private long quote(long userId, long chapterId, String text, String createdAt) {
        PassageAnnotationEntity quote = entities.persistAndFlush(PassageAnnotationEntity.quote(
                userId, new Anchor(chapterId, 0, "hash", null, null), new Quotation(0, text.length(), text, null)));
        entities.getEntityManager()
                .createNativeQuery("UPDATE passage_annotation SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", Instant.parse(createdAt))
                .setParameter("id", quote.getId())
                .executeUpdate();
        entities.clear();

        return quote.getId();
    }

    private long user(String pseudo) {
        return insert("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES (:name, :name || '@example.com', 'LOCAL', now(), now()) RETURNING id
                """, pseudo);
    }

    private long novel(String slug) {
        return insert("""
                WITH novel AS (
                    INSERT INTO novels (slug, title, author, description, status, created_at, updated_at)
                    VALUES (:name, 'Title ' || :name, 'Author', 'Description', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """, slug);
    }

    private long chapter(long novelId, int number) {
        return ((Number) entities.getEntityManager().createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                        SELECT novel_id, id, :number, 'Chapter', 'Text', now(), now()
                        FROM novel_editions WHERE novel_id = :novelId RETURNING id
                        """)
                .setParameter("novelId", novelId)
                .setParameter("number", number)
                .getSingleResult()).longValue();
    }

    private long insert(String sql, String name) {
        return ((Number) entities.getEntityManager().createNativeQuery(sql)
                .setParameter("name", name)
                .getSingleResult()).longValue();
    }
}
