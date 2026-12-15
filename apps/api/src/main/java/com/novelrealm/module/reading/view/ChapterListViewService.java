package com.novelrealm.module.reading.view;

import java.sql.Types;

import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.novel.NovelCatalogService;

@Service
public class ChapterListViewService {

    private final JdbcClient jdbc;
    private final NovelCatalogService novels;

    public ChapterListViewService(JdbcClient jdbc, NovelCatalogService novels) {
        this.jdbc = jdbc;
        this.novels = novels;
    }

    /** The view of the chapter list of a novel; an id a merge absorbed answers that of the work it went to. */
    public ChapterListViewResponse get(long user, long requestedNovel) {
        long novel = novels.requireCurrentNovel(requestedNovel).id();
        var rows = jdbc.sql("""
                SELECT novel_id IS NULL AS account, read_filter, bookmarked_only, sort_by, sort_direction, display_mode
                FROM chapter_list_view WHERE user_id = ? AND (novel_id IS NULL OR novel_id = ?)
                """).param(user).param(novel).query((row, i) -> new Scope(row.getBoolean("account"),
                new ChapterViewRequest(value(ChapterViewRequest.ChapterReadFilter.class, row.getString("read_filter")),
                        row.getObject("bookmarked_only", Boolean.class),
                        value(ChapterViewRequest.ChapterSort.class, row.getString("sort_by")),
                        value(ChapterViewRequest.ChapterDirection.class, row.getString("sort_direction")),
                        value(ChapterViewRequest.ChapterDisplay.class, row.getString("display_mode"))))).list();
        ChapterViewRequest account = ChapterViewRequest.DEFAULT;
        ChapterViewRequest overrides = ChapterViewRequest.EMPTY;

        for (Scope scope : rows) {
            if (scope.account()) {
                account = scope.settings().inherit(ChapterViewRequest.DEFAULT);
            } else {
                overrides = scope.settings();
            }
        }

        return new ChapterListViewResponse(account, overrides, overrides.inherit(account));
    }

    @Transactional
    public void replace(long user, @Nullable Long novel, ChapterViewRequest settings) {
        if (novel != null) {
            novels.requireNovel(novel);
        }

        if (settings.equals(ChapterViewRequest.EMPTY)) {
            jdbc.sql("DELETE FROM chapter_list_view WHERE user_id = ? AND novel_id IS NOT DISTINCT FROM ?")
                    .param(user).param(2, novel, Types.BIGINT).update();

            return;
        }

        jdbc.sql("""
                INSERT INTO chapter_list_view (user_id, novel_id, read_filter, bookmarked_only,
                                               sort_by, sort_direction, display_mode)
                VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (user_id, novel_id) DO UPDATE SET
                    read_filter = excluded.read_filter, bookmarked_only = excluded.bookmarked_only,
                    sort_by = excluded.sort_by, sort_direction = excluded.sort_direction, display_mode = excluded.display_mode
                """).param(user).param(2, novel, Types.BIGINT).param(3, name(settings.readFilter()), Types.VARCHAR)
                .param(4, settings.bookmarkedOnly(), Types.BOOLEAN).param(5, name(settings.sortBy()), Types.VARCHAR)
                .param(6, name(settings.sortDirection()), Types.VARCHAR).param(7, name(settings.displayMode()), Types.VARCHAR)
                .update();
    }

    private record Scope(boolean account, ChapterViewRequest settings) {}

    private static @Nullable String name(@Nullable Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static <T extends Enum<T>> @Nullable T value(Class<T> type, @Nullable String text) {
        return text == null ? null : Enum.valueOf(type, text);
    }
}
