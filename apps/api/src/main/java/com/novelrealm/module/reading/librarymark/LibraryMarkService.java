package com.novelrealm.module.reading.librarymark;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.reading.mark.ChapterMarksRequest;
import com.novelrealm.module.reading.mark.ChapterMarksService;
import com.novelrealm.platform.web.SelectionConflictException;

@Service
class LibraryMarkService {
    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final ChapterMarksService marks;

    LibraryMarkService(JdbcClient jdbc, UserDirectoryService users, ChapterMarksService marks) {
        this.jdbc = jdbc;
        this.users = users;
        this.marks = marks;
    }

    record LibraryMarkPreviewResponse(int novelCount, int unreadChapters, String version) {}
    private record Targets(String catalog, Map<Long,List<Long>> unread) {
        LibraryMarkPreviewResponse preview() {
            var ids = unread.values().stream().flatMap(List::stream).toList();

            return new LibraryMarkPreviewResponse(unread.size(), ids.size(), catalog + "." + hash(ids.toString()));
        }
    }

    @Transactional(readOnly = true)
    public LibraryMarkPreviewResponse preview(String email, List<Long> novels) {
        return targets(users.requireIdByEmail(email), novels).preview();
    }

    @Transactional
    public void apply(String email, List<Long> novels, String version) {
        long user = users.requireIdByEmail(email);
        jdbc.sql("SELECT id FROM users WHERE id=? FOR NO KEY UPDATE").param(user).query(Long.class).single();
        var targets = targets(user, novels);
        var current = targets.preview();

        if (!version.startsWith(targets.catalog() + ".") || (current.unreadChapters() > 0 && !version.equals(current.version()))) {
            throw SelectionConflictException.stale();
        }
        targets.unread().forEach((novel, chapters) -> {
            if (!chapters.isEmpty()) {
                marks.read(user, novel, new ChapterMarksRequest(chapters, List.of()));
            }
        });
    }

    private Targets targets(long user, List<Long> novels) {
        if (new HashSet<>(novels).size() != novels.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sélection en double.");
        }

        StringBuilder catalog = new StringBuilder().append(user);
        Map<Long,List<Long>> unread = new LinkedHashMap<>();
        jdbc.sql("""
                SELECT e.novel_id,e.added_at,c.id,coalesce(p.is_read,false)
                FROM library_entry e LEFT JOIN chapters c ON c.novel_id=e.novel_id
                LEFT JOIN chapter_progress p ON p.chapter_id=c.id AND p.user_id=e.user_id
                WHERE e.user_id=:user AND e.novel_id IN (:ids) ORDER BY e.novel_id,c.id
                """).param("user",user).param("ids",novels).query((r,i) -> {
                    long novel = r.getLong(1);
                    Long chapter = r.getObject(3,Long.class);
                    var group = unread.computeIfAbsent(novel, unused -> new ArrayList<>());
                    catalog.append('|').append(novel).append('/').append(r.getString(2)).append('/').append(chapter);

                    if (chapter != null && !r.getBoolean(4)) {
                        group.add(chapter);
                    }

                    return novel;
                }).list();
        if (unread.size() != novels.size()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Roman suivi introuvable.");
        }

        return new Targets(hash(catalog.toString()), unread);
    }

    private static String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
