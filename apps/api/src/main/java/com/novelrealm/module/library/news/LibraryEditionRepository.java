package com.novelrealm.module.library.news;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.novelrealm.module.catalog.novel.NovelStatus;

/** The novels of a member's library with the counts of the edition each is followed through. */
@Repository
class LibraryEditionRepository {

    private final JdbcClient jdbc;

    LibraryEditionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** A novel of the library, and the chapters of its edition, before the edition itself is read. */
    record Followed(
            long novelId, long editionId, String title, NovelStatus status, List<Long> categoryIds,
            long totalChapters, long readChapters, @Nullable Integer latestChapterNumber) {}

    /**
     * The library of the member, by title. Each count reads the chapters of one edition on their index, so that a
     * library of long novels is not joined to every chapter at once.
     */
    List<Followed> followedBy(long memberId) {
        return jdbc.sql("""
                SELECT e.novel_id, e.edition_id, n.title, n.status,
                       ARRAY(SELECT cn.category_id FROM category_novel cn WHERE cn.user_id = e.user_id
                             AND cn.novel_id = e.novel_id ORDER BY cn.category_id) AS shelves,
                       (SELECT count(*) FROM chapters c WHERE c.edition_id = e.edition_id) AS total,
                       (SELECT count(*) FROM chapters c JOIN chapter_progress p ON p.chapter_id = c.id
                        WHERE c.edition_id = e.edition_id AND p.user_id = e.user_id AND p.is_read) AS read_count,
                       (SELECT max(c.chapter_number) FROM chapters c WHERE c.edition_id = e.edition_id) AS latest
                FROM library_entry e JOIN novels n ON n.id = e.novel_id
                WHERE e.user_id = :member
                ORDER BY n.title, e.novel_id
                """).param("member", memberId).query((row, index) -> followed(row)).list();
    }

    private static Followed followed(ResultSet row) throws SQLException {
        Array shelves = row.getArray("shelves");

        try {
            return new Followed(row.getLong("novel_id"), row.getLong("edition_id"), row.getString("title"),
                    NovelStatus.valueOf(row.getString("status")), Arrays.asList((Long[]) shelves.getArray()),
                    row.getLong("total"), row.getLong("read_count"), row.getObject("latest", Integer.class));
        } finally {
            shelves.free();
        }
    }
}
