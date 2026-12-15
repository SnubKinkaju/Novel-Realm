package com.novelrealm.module.library.membership;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.edition.EditionService;

/** Legacy follow and category writes must take the same reader lock as batch edits. */
@Service
public class LibraryMembershipService {
    private final JdbcClient jdbc;
    private final EditionService editions;

    public LibraryMembershipService(JdbcClient jdbc, EditionService editions) {
        this.jdbc = jdbc;
        this.editions = editions;
    }

    public void lock(long userId) {
        jdbc.sql("SELECT id FROM users WHERE id = ? FOR NO KEY UPDATE").param(userId).query(Long.class).single();
    }

    public void clearLinks(long userId, long novelId) {
        jdbc.sql("DELETE FROM category_novel WHERE user_id = ? AND novel_id = ?")
                .param(userId).param(novelId).update();
    }

    /**
     * The caller must hold the account lock before checking an existing association. A novel the reader did not follow
     * joins their library through its first edition.
     */
    public void ensureFollow(long userId, long novelId) {
        int added = jdbc.sql("""
                INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                VALUES (?, ?, ?, 'PLAN_TO_READ', timezone('UTC', clock_timestamp()))
                ON CONFLICT (user_id, novel_id) DO NOTHING
                """).param(userId).param(novelId).param(editions.defaultEditionOf(novelId)).update();

        if (added != 0) {
            clearLinks(userId, novelId);
        }
    }
}
