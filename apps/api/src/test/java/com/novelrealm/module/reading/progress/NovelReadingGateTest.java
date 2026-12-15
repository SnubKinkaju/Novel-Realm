package com.novelrealm.module.reading.progress;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Objects;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.reading.mark.ChapterMarksRequest;
import com.novelrealm.module.reading.mark.ChapterMarksService;
import com.novelrealm.module.reading.resume.NovelResumeResponse;
import com.novelrealm.module.reading.resume.NovelResumeResponse.ResumeChapter;
import com.novelrealm.module.reading.resume.NovelResumeResponse.ResumeMode;
import com.novelrealm.module.reading.view.ChapterListViewService;
import com.novelrealm.module.reading.view.ChapterViewRequest;
import com.novelrealm.module.reading.view.ChapterViewRequest.ChapterReadFilter;
import com.novelrealm.module.reading.view.ChapterViewRequest.ChapterSort;

@SpringBootTest
@Import(PostgresContainerConfiguration.class)
@Transactional
class NovelReadingGateTest {

    private static final String EMAIL = "novel-reading@example.test";

    private final JdbcClient jdbc;
    private final EntityManager entities;
    private final ChapterProgressService progress;
    private final NovelResumeService resume;
    private final ChapterMarksService marks;
    private final ChapterListViewService views;

    private long reader;
    private long novel;
    private long first;
    private long second;

    @Autowired
    NovelReadingGateTest(JdbcClient jdbc, EntityManager entities, ChapterProgressService progress,
            NovelResumeService resume, ChapterMarksService marks, ChapterListViewService views) {
        this.jdbc = jdbc;
        this.entities = entities;
        this.progress = progress;
        this.resume = resume;
        this.marks = marks;
        this.views = views;
    }

    @BeforeEach
    void makeCatalog() {
        reader = jdbc.sql("""
                INSERT INTO users (pseudo, email, created_at, updated_at) VALUES ('Reader', ?, now(), now()) RETURNING id
                """).param(EMAIL).query(Long.class).single();
        novel = jdbc.sql("""
                WITH novel AS (
                    INSERT INTO novels (title, author, description, status, created_at, updated_at)
                    VALUES ('Novel', 'Author', '', 'ONGOING', now(), now()) RETURNING id)
                INSERT INTO novel_editions (novel_id, source, address, language)
                SELECT id, 'legacy', 'novel-' || id, 'en' FROM novel RETURNING novel_id
                """).query(Long.class).single();
        first = chapter(1);
        second = chapter(2);
    }

    @Test
    void resumesTheLastRealOpeningRegardlessOfManualChanges() {
        progress.savePosition(EMAIL, first, 20);
        progress.savePosition(EMAIL, second, 42);
        assertThat(target(resume.resolve(reader, novel)).chapterId()).isEqualTo(first);

        progress.open(EMAIL, second);
        progress.setRead(EMAIL, first, true);
        progress.setRead(EMAIL, first, false);

        var next = resume.resolve(reader, novel);
        assertThat(target(next).chapterId()).isEqualTo(second);
        assertThat(target(next).scrollPosition()).isEqualTo(42);
        assertThat(next.lastFinished()).isNull();
    }

    @Test
    void resumesInTheEditionTheReaderFollowsTheNovelThroughElseInItsDefaultEdition() {
        long merged = jdbc.sql("""
                INSERT INTO novel_editions (novel_id, source, address, language, merged_at)
                VALUES (?, 'other', 'merged', 'en', now()) RETURNING id
                """).param(novel).query(Long.class).single();
        long mergedFirst = jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT ?, ?, number, 'Chapter', 'Text', now(), now() FROM generate_series(1, 3) AS number
                ORDER BY number RETURNING id
                """).params(novel, merged).query(Long.class).list().getFirst();

        assertThat(resume.resolve(reader, novel).totalChapters()).isEqualTo(2);
        assertThat(target(resume.resolve(reader, novel)).chapterId()).isEqualTo(first);

        jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                VALUES (?, ?, ?, 'READING', now())
                """).params(reader, novel, merged).update();

        assertThat(resume.resolve(reader, novel).totalChapters()).isEqualTo(3);
        assertThat(target(resume.resolve(reader, novel)).chapterId()).isEqualTo(mergedFirst);
    }

    @Test
    void rereadsFromTheTopAndRemembersAFinishAfterUnmarking() {
        progress.finish(EMAIL, second);
        progress.setRead(EMAIL, first, true);
        var all = resume.resolve(reader, novel);

        assertThat(all.mode()).isEqualTo(ResumeMode.REREAD);
        assertThat(target(all).chapterId()).isEqualTo(first);
        progress.setRead(EMAIL, second, false);

        var undone = resume.resolve(reader, novel);
        assertThat(undone.lastFinished()).isEqualTo(all.lastFinished());
        assertThat(target(undone).scrollPosition()).isZero();
        assertThat(progress.getNovelProgress(EMAIL, novel)).filteredOn(p -> p.chapterId() == second)
                .extracting(ChapterProgressResponse::scrollPosition).containsExactly(100);
    }

    @Test
    void appliesMixedReadStatesAndReplaysAsANoop() {
        progress.savePosition(EMAIL, second, 42);
        progress.setRead(EMAIL, second, true);
        ChapterMarksRequest change = new ChapterMarksRequest(List.of(first), List.of(second));

        assertThat(marks.read(reader, novel, change)).containsExactly(first, second);
        assertThat(marks.read(reader, novel, change)).isEmpty();
        entities.clear();
        assertThat(target(resume.resolve(reader, novel)).scrollPosition()).isEqualTo(42);
    }

    @Test
    void bookmarksOnlyTheChangedIdsAndRejectsAnInvalidBatchAtomically() {
        ChapterMarksRequest add = new ChapterMarksRequest(List.of(second), List.of(first));

        assertThat(marks.bookmark(reader, novel, add)).containsExactly(second);
        assertThat(marks.bookmark(reader, novel, add)).isEmpty();
        assertThatThrownBy(() -> marks.bookmark(reader, novel, new ChapterMarksRequest(List.of(first, Long.MAX_VALUE), List.of(second))))
                .isInstanceOf(com.novelrealm.platform.web.ApiException.class)
                .extracting(exception -> ((com.novelrealm.platform.web.ApiException) exception).code().name())
                .isEqualTo("CHAPTER_OUTSIDE_NOVEL");
        assertThat(marks.bookmark(reader, novel, new ChapterMarksRequest(List.of(), List.of(first, second)))).containsExactly(second);
    }

    @Test
    void inheritsEachMissingSettingAndRemovesAnEmptyOverride() {
        views.replace(reader, null, new ChapterViewRequest(null, null, ChapterSort.ADDED_AT, null, null));
        views.replace(reader, novel, new ChapterViewRequest(ChapterReadFilter.UNREAD, null, null, null, null));
        var settings = views.get(reader, novel);
        assertThat(settings.effective().sortBy()).isEqualTo(ChapterSort.ADDED_AT);
        assertThat(settings.effective().readFilter()).isEqualTo(ChapterReadFilter.UNREAD);

        views.replace(reader, novel, new ChapterViewRequest(null, null, null, null, null));
        assertThat(views.get(reader, novel).effective()).isEqualTo(settings.account());
    }

    /** The chapter a resume opens: a novel with chapters always has one. */
    private static ResumeChapter target(NovelResumeResponse resolved) {
        return Objects.requireNonNull(resolved.target());
    }

    private long chapter(int number) {
        return jdbc.sql("""
                INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, created_at, updated_at)
                SELECT novel_id, id, ?, 'Chapter', 'Text', now(), now()
                FROM novel_editions WHERE novel_id = ? RETURNING id
                """).param(number).param(novel).query(Long.class).single();
    }
}
