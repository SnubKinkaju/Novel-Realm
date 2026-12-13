package com.novelrealm.module.reading.libraryresume;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.reading.progress.NovelResumeService;
import com.novelrealm.module.reading.resume.NovelResumeResponse;

@Service
class LibraryResumeService {
    enum ResumeScopeType { LIBRARY, ALL_READINGS }
    record LibraryResumeResponse(NovelResponse novel, Instant lastOpenedAt, NovelResumeResponse resume) {}
    private record Opening(long novel, Instant opened) {}

    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final NovelCatalogService catalog;
    private final NovelResumeService resolver;

    LibraryResumeService(JdbcClient jdbc, UserDirectoryService users, NovelCatalogService catalog, NovelResumeService resolver) {
        this.jdbc = jdbc;
        this.users = users;
        this.catalog = catalog;
        this.resolver = resolver;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public List<LibraryResumeResponse> recent(String email, ResumeScopeType scope, int limit) {
        if (limit < 1 || limit > 20) {
            throw new ApiException(Platform.PAGE_SIZE_OUT_OF_RANGE, java.util.Map.of("min", 1, "max", 20));
        }

        long owner = users.requireIdByEmail(email);
        var opened = jdbc.sql("""
                SELECT c.novel_id, max(p.last_opened_at) AS opened
                FROM chapter_progress p JOIN chapters c ON c.id=p.chapter_id
                WHERE p.user_id=:owner AND p.last_opened_at IS NOT NULL AND
                  (:everywhere OR EXISTS (SELECT FROM library_entry e WHERE e.user_id=p.user_id AND e.novel_id=c.novel_id))
                GROUP BY c.novel_id ORDER BY opened DESC,c.novel_id LIMIT :limit
                """).param("owner",owner).param("everywhere",scope == ResumeScopeType.ALL_READINGS).param("limit",limit)
                .query((r,i) -> new Opening(r.getLong(1),r.getObject(2,OffsetDateTime.class).toInstant())).list();
        var novels = catalog.novelsByIds(opened.stream().map(Opening::novel).toList());
        return opened.stream().map(row -> new LibraryResumeResponse(Objects.requireNonNull(novels.get(row.novel())), row.opened(),
                resolver.resolve(owner,row.novel()))).toList();
    }
}
