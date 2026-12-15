package com.novelrealm.module.library.filing;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.library.entry.ReadingStatus;

@Repository
public class LibraryItemRepository {
    private final JdbcClient jdbc;
    private final NovelCatalogService novels;

    public LibraryItemRepository(JdbcClient jdbc, NovelCatalogService novels) {
        this.jdbc = jdbc;
        this.novels = novels;
    }

    private record Entry(long id, ReadingStatus status, LocalDateTime added, List<Long> shelves, long total, long read) {}

    public Map<Long, LibraryItemResponse> items(long owner, Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }

        var rows = jdbc.sql("""
                SELECT e.novel_id, e.status, e.added_at,
                       ARRAY(SELECT category_id FROM category_novel cn WHERE cn.user_id=e.user_id
                             AND cn.novel_id=e.novel_id ORDER BY category_id) AS shelves,
                       count(c.id) AS total, count(p.chapter_id) AS read_count
                FROM library_entry e LEFT JOIN chapters c ON c.edition_id=e.edition_id
                LEFT JOIN chapter_progress p ON p.chapter_id=c.id AND p.user_id=e.user_id AND p.is_read
                WHERE e.user_id=:owner AND e.novel_id IN (:ids) GROUP BY e.user_id,e.novel_id
                """).param("owner", owner).param("ids", ids).query((r,i) -> entry(r)).list();
        var catalog = novels.novelsByIds(rows.stream().map(Entry::id).toList());
        return rows.stream().map(row -> LibraryItemResponse.of(
                        Objects.requireNonNull(catalog.get(row.id())), row.status(),
                        row.added().toInstant(ZoneOffset.UTC), row.shelves(), row.total(), row.read()))
                .collect(Collectors.toMap(item -> item.novel().id(), Function.identity()));
    }

    private static Entry entry(ResultSet row) throws SQLException {
        Array array = row.getArray("shelves");

        try {
            return new Entry(row.getLong("novel_id"), ReadingStatus.valueOf(row.getString("status")),
                    row.getObject("added_at", LocalDateTime.class), Arrays.asList((Long[]) array.getArray()),
                    row.getLong("total"), row.getLong("read_count"));
        } finally {
            array.free();
        }
    }
}
