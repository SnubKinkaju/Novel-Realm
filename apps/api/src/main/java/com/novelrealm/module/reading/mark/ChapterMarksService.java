package com.novelrealm.module.reading.mark;

import java.sql.Types;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;

@Service
public class ChapterMarksService {

    private static final String READ = """
            INSERT INTO chapter_progress (user_id, chapter_id, is_read, read_at)
            SELECT :user, id, true, timezone('UTC', now()) FROM unnest(CAST(:ids AS bigint[])) AS chapter(id) ORDER BY id
            ON CONFLICT (user_id, chapter_id) DO UPDATE SET is_read = true, read_at = excluded.read_at
            WHERE NOT chapter_progress.is_read RETURNING chapter_id
            """;
    private static final String UNREAD = """
            UPDATE chapter_progress SET is_read = false, read_at = timezone('UTC', now())
            WHERE user_id = :user AND chapter_id = ANY(CAST(:ids AS bigint[])) AND is_read RETURNING chapter_id
            """;
    private static final String BOOKMARK = """
            INSERT INTO chapter_favorite (user_id, chapter_id, favorited_at)
            SELECT :user, id, timezone('UTC', now()) FROM unnest(CAST(:ids AS bigint[])) AS chapter(id) ORDER BY id
            ON CONFLICT DO NOTHING RETURNING chapter_id
            """;
    private static final String UNBOOKMARK = """
            DELETE FROM chapter_favorite WHERE user_id = :user AND chapter_id = ANY(CAST(:ids AS bigint[])) RETURNING chapter_id
            """;

    private final JdbcClient jdbc;
    private final NovelCatalogService novels;
    private final ChapterCatalogService chapters;
    private final UserDirectoryService users;

    public ChapterMarksService(JdbcClient jdbc, NovelCatalogService novels, ChapterCatalogService chapters, UserDirectoryService users) {
        this.chapters = chapters;
        this.users = users;
        this.jdbc = jdbc;
        this.novels = novels;
    }

    @Transactional
    public List<Long> read(long user, long novel, ChapterMarksRequest marks) {
        return apply(user, novel, marks, READ, UNREAD);
    }

    @Transactional
    public List<Long> bookmark(long user, long novel, ChapterMarksRequest marks) {
        return apply(user, novel, marks, BOOKMARK, UNBOOKMARK);
    }

    private List<Long> apply(long user, long novel, ChapterMarksRequest marks, String enable, String disable) {
        novels.requireNovel(novel);
        Set<Long> ids = new HashSet<>(marks.enabledIds());

        if (!Collections.disjoint(ids, marks.disabledIds())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Conflicting chapter states");
        }

        ids.addAll(marks.disabledIds());

        if (ids.isEmpty()) {
            return List.of();
        }

        users.lockWriter(user);
        List<Long> known = chapters.lockIdsInNovel(novel, ids);

        if (known.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chapter outside this novel");
        }

        List<Long> changed = new ArrayList<>(write(enable, user, marks.enabledIds()));
        changed.addAll(write(disable, user, marks.disabledIds()));

        return changed.stream().sorted().toList();
    }

    private List<Long> write(String sql, long user, List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }

        Long[] distinctIds = ids.stream().distinct().toArray(Long[]::new);

        return jdbc.sql(sql).param("user", user).param("ids", distinctIds, Types.ARRAY)
                .query((r, i) -> r.getLong(1)).list();
    }
}
