package com.novelrealm.module.library.ordering;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.membership.SelectionValidator;
import com.novelrealm.module.library.membership.ShelfException;
import com.novelrealm.module.library.ordering.ShelfSummaryResponse.ShelfRowResponse;

@Service
public class ShelfOrderService {
    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final LibraryMembershipService memberships;

    public ShelfOrderService(JdbcClient jdbc, UserDirectoryService users, LibraryMembershipService memberships) {
        this.jdbc = jdbc;
        this.users = users;
        this.memberships = memberships;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ShelfSummaryResponse summary(String email) {
        return summary(users.requireIdByEmail(email));
    }

    public ShelfSummaryResponse summary(long owner) {
        var shelves = jdbc.sql("""
                SELECT c.id, c.name, row_number() OVER (ORDER BY c.position) - 1 AS ordinal,
                       (SELECT count(*) FROM category_novel cn JOIN library_entry le USING (user_id, novel_id)
                        WHERE cn.category_id = c.id) AS members
                  FROM categories c WHERE c.user_id = ? ORDER BY c.position
                """).param(owner).query((r, i) -> new ShelfRowResponse(r.getLong(1), r.getString(2),
                        r.getInt(3), r.getLong(4))).list();
        List<Object> fields = new ArrayList<>();
        shelves.forEach(shelf -> {
            fields.add(shelf.id());
            fields.add(shelf.name());
        });

        return jdbc.sql("""
                SELECT count(*), count(*) FILTER (WHERE NOT EXISTS (SELECT FROM category_novel cn
                           WHERE cn.user_id = le.user_id AND cn.novel_id = le.novel_id)),
                       coalesce(sum((SELECT count(*) FROM chapters c WHERE c.edition_id = le.edition_id
                           AND NOT EXISTS (SELECT FROM chapter_progress p WHERE p.user_id = le.user_id
                               AND p.chapter_id = c.id AND p.is_read))),0)
                  FROM library_entry le WHERE le.user_id = ?
                """).param(owner).query((r,i) -> new ShelfSummaryResponse(SelectionValidator.fingerprint(fields),
                        shelves, r.getLong(1), r.getLong(2), r.getLong(3))).single();
    }

    public void requireOwned(long owner, Collection<Long> ids) {
        if (!ids.isEmpty() && jdbc.sql("SELECT count(*) FROM categories WHERE user_id = :owner AND id IN (:ids)")
                .param("owner", owner).param("ids", ids).query(Long.class).single() != ids.size()) {
            throw ShelfException.missing();
        }
    }

    @Transactional
    public ShelfSummaryResponse reorder(String email, ShelfOrderRequest request) {
        long owner = users.requireIdByEmail(email);
        memberships.lock(owner);
        List<Long> ids = SelectionValidator.ids(request.categoryIds());
        var current = summary(owner);
        var ordered = current.categories().stream().map(ShelfRowResponse::id).toList();

        if (ordered.equals(ids)) {
            return current;
        }

        SelectionValidator.version(current.shelfVersion(), request.expectedShelfVersion());
        requireOwned(owner, ids);

        if (!new HashSet<>(ordered).equals(new HashSet<>(ids))) {
            throw ShelfException.invalid();
        }

        var ranks = jdbc.sql("SELECT position FROM categories WHERE user_id = ? ORDER BY position")
                .param(owner).query(Long.class).list();
        jdbc.sql("SET CONSTRAINTS categories_user_position_uq DEFERRED").update();

        for (int i = 0; i < ids.size(); i++) {
            jdbc.sql("UPDATE categories SET position = ? WHERE user_id = ? AND id = ?")
                    .param(ranks.get(i)).param(owner).param(ids.get(i)).update();
        }

        return summary(owner);
    }

    public String name(String raw) {
        String name = raw.strip();

        if (name.isEmpty() || name.length() > 100) {
            throw ShelfException.invalid();
        }

        return name;
    }

    public java.util.Optional<Long> findName(long owner, String name) {
        return jdbc.sql("SELECT id FROM categories WHERE user_id = ? AND name = ?")
                .param(owner).param(name).query(Long.class).optional();
    }

    public long getOrCreate(long owner, String name) {
        return findName(owner, name).orElseGet(() -> jdbc.sql(
                "INSERT INTO categories (user_id, name) VALUES (?, ?) RETURNING id")
                .param(owner).param(name).query(Long.class).single());
    }

    @Transactional
    public ShelfRowResponse byName(String email, String raw, String version) {
        long owner = users.requireIdByEmail(email);
        memberships.lock(owner);
        String name = name(raw);
        var current = summary(owner);
        return current.categories().stream().filter(s -> s.name().equals(name)).findFirst().orElseGet(() -> {
            SelectionValidator.version(current.shelfVersion(), version);
            long id = getOrCreate(owner, name);

            return new ShelfRowResponse(id, name, current.categories().size(), 0);
        });
    }
}
