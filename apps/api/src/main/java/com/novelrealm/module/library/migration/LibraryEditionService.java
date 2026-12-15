package com.novelrealm.module.library.migration;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.library.failure.LibraryErrorKind;
import com.novelrealm.module.library.migration.LibraryReadingResponse.ReadChapterResponse;

/**
 * What a migration reads of a member's library: the edition each novel is followed through, whose source the
 * migration screens group the library by, and what the member read in one of them. The member is the signed-in email.
 */
@Service
class LibraryEditionService {

    private static final String EDITIONS = """
            SELECT e.novel_id, ed.id, ed.source, ed.address, ed.language, ed.chapter_count, ed.last_checked_at
            FROM library_entry e JOIN novel_editions ed ON ed.id = e.edition_id
            WHERE e.user_id = :member ORDER BY e.added_at DESC, e.novel_id DESC
            """;

    private static final String SPAN = """
            SELECT count(*) AS chapters, max(coalesce(source_number, chapter_number)) AS latest
            FROM chapters WHERE edition_id = :edition
            """;

    private static final String READ_CHAPTERS = """
            SELECT c.id, c.chapter_number, c.source_number, c.title, coalesce(p.is_read, false) AS read,
                   f.chapter_id IS NOT NULL AS bookmarked
            FROM chapters c
            LEFT JOIN chapter_progress p ON p.chapter_id = c.id AND p.user_id = :member
            LEFT JOIN chapter_favorite f ON f.chapter_id = c.id AND f.user_id = :member
            WHERE c.edition_id = :edition AND (p.chapter_id IS NOT NULL OR f.chapter_id IS NOT NULL)
            ORDER BY c.chapter_number
            """;

    private final JdbcClient jdbc;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final EditionService editions;

    LibraryEditionService(JdbcClient jdbc, UserDirectoryService userDirectory, NovelCatalogService novelCatalog,
            EditionService editions) {
        this.jdbc = jdbc;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
        this.editions = editions;
    }

    /** Every novel of the library with its edition, the latest added first. */
    @Transactional(readOnly = true)
    List<LibraryNovelEditionResponse> list(String email) {
        Long memberId = userDirectory.requireIdByEmail(email);
        List<EditionResponse> followed = jdbc.sql(EDITIONS).param("member", memberId)
                .query((row, index) -> editionOf(row)).list();
        Map<Long, NovelResponse> novels =
                novelCatalog.novelsByIds(followed.stream().map(EditionResponse::novelId).toList());

        return followed.stream()
                .map(edition -> new LibraryNovelEditionResponse(Objects.requireNonNull(novels.get(edition.novelId())),
                        edition))
                .toList();
    }

    /**
     * What the member read of a novel of their library in the edition they follow it through.
     *
     * @throws LibraryMoveRefusedException when the novel is not in their library
     */
    @Transactional(readOnly = true)
    LibraryReadingResponse reading(String email, Long novelId) {
        Long memberId = userDirectory.requireIdByEmail(email);
        Long editionId = jdbc.sql("SELECT edition_id FROM library_entry WHERE user_id = ? AND novel_id = ?")
                .params(memberId, novelId).query(Long.class).optional()
                .orElseThrow(() -> new LibraryMoveRefusedException(LibraryErrorKind.LIBRARY_ENTRY_NOT_FOUND));
        Span span = jdbc.sql(SPAN).param("edition", editionId)
                .query((row, index) -> new Span(row.getLong("chapters"), row.getBigDecimal("latest"))).single();
        List<ReadChapterResponse> chapters = jdbc.sql(READ_CHAPTERS).param("member", memberId)
                .param("edition", editionId).query((row, index) -> readChapterOf(row)).list();

        return new LibraryReadingResponse(novelId, editions.requireEdition(editionId), span.chapters(), span.latest(),
                chapters);
    }

    private static EditionResponse editionOf(ResultSet row) throws SQLException {
        OffsetDateTime checked = row.getObject("last_checked_at", OffsetDateTime.class);
        Integer chapterCount = row.getObject("chapter_count", Integer.class);
        Instant checkedAt = checked == null ? null : checked.toInstant();

        return new EditionResponse(row.getLong("id"), row.getLong("novel_id"), row.getString("source"),
                row.getString("address"), row.getString("language"), chapterCount, checkedAt);
    }

    private static ReadChapterResponse readChapterOf(ResultSet row) throws SQLException {
        return new ReadChapterResponse(row.getLong("id"), row.getInt("chapter_number"),
                row.getBigDecimal("source_number"), row.getString("title"), row.getBoolean("read"),
                row.getBoolean("bookmarked"));
    }

    private record Span(long chapters, @Nullable BigDecimal latest) {}
}
