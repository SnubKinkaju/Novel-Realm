package com.novelrealm.module.reading.updates;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;

/**
 * The recent updates of the library, as Mihon's Updates tab: the chapters published in the last three months in the
 * editions the reader follows the novels through, newest first. A chapter stored before the reader added its novel is
 * no update, as in Mihon, whose updates are the chapters fetched after the novel joined the library, nor one of another
 * edition of the novel. A chapter is dated by its source, which a member reports, never later than its report: a list
 * reported again with older chapters it lacked does not bring them to the top. A chapter the source gives no date is
 * dated by its report. A chapter that the report of another member alone vouches for is no update until a second member
 * lists it.
 */
@Service
class UpdatesService {

    /** Mihon's updates load whole, without pages; the cap keeps a library with many busy novels light. */
    static final int MAX_UPDATES = 500;

    private static final String RECENT_UPDATES = """
            SELECT chapter.id, chapter.chapter_number, chapter.title, novel.id AS novel_id, novel.title AS novel_title,
                   novel.cover_image_url, coalesce(progress.is_read, false) AS is_read,
                   favorite.chapter_id IS NOT NULL AS bookmarked, coalesce(progress.scroll_position, 0) AS position,
                   dated.published_at
            FROM library_entry entry
            JOIN chapters chapter ON chapter.edition_id = entry.edition_id AND chapter.created_at > entry.added_at
                AND (chapter.unconfirmed_by IS NULL OR chapter.unconfirmed_by = entry.user_id)
            CROSS JOIN LATERAL (
                SELECT least(chapter.published_at, chapter.created_at AT TIME ZONE 'UTC') AS published_at) dated
            JOIN novels novel ON novel.id = chapter.novel_id
            LEFT JOIN chapter_progress progress ON progress.chapter_id = chapter.id AND progress.user_id = entry.user_id
            LEFT JOIN chapter_favorite favorite ON favorite.chapter_id = chapter.id AND favorite.user_id = entry.user_id
            WHERE entry.user_id = :reader AND dated.published_at > now() - INTERVAL '3 months'
            ORDER BY dated.published_at DESC, chapter.novel_id, chapter.chapter_number DESC
            LIMIT :limit
            """;

    private final JdbcClient jdbc;
    private final UserDirectoryService userDirectory;

    UpdatesService(JdbcClient jdbc, UserDirectoryService userDirectory) {
        this.jdbc = jdbc;
        this.userDirectory = userDirectory;
    }

    @Transactional(readOnly = true)
    List<UpdateEntryResponse> recentUpdates(String email) {
        long reader = userDirectory.requireIdByEmail(email);

        return jdbc.sql(RECENT_UPDATES).param("reader", reader).param("limit", MAX_UPDATES)
                .query((row, index) -> new UpdateEntryResponse(row.getLong("id"), row.getInt("chapter_number"),
                        row.getString("title"), row.getLong("novel_id"), row.getString("novel_title"),
                        row.getString("cover_image_url"), row.getBoolean("is_read"), row.getBoolean("bookmarked"),
                        row.getInt("position"), row.getObject("published_at", OffsetDateTime.class).toInstant()))
                .list();
    }
}
