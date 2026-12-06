package com.novelrealm.module.library.batch;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.batch.LibraryBatchRequest.SelectedEntryRequest;
import com.novelrealm.module.library.filing.LibraryItemRepository;
import com.novelrealm.module.library.filing.LibraryItemResponse;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.membership.SelectionValidator;
import com.novelrealm.module.library.membership.ShelfException;
import com.novelrealm.module.library.ordering.ShelfOrderService;

@Service
class LibraryBatchService {
    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final LibraryMembershipService memberships;
    private final LibraryItemRepository items;
    private final ShelfOrderService shelves;

    LibraryBatchService(JdbcClient jdbc, UserDirectoryService users, LibraryMembershipService memberships,
                        LibraryItemRepository items, ShelfOrderService shelves) {
        this.jdbc = jdbc;
        this.users = users;
        this.memberships = memberships;
        this.items = items;
        this.shelves = shelves;
    }

    private long owner(String email) {
        long id = users.requireIdByEmail(email);
        memberships.lock(id);

        return id;
    }

    private List<Long> ids(List<SelectedEntryRequest> entries) {
        return SelectionValidator.ids(entries.stream().map(SelectedEntryRequest::novelId).toList());
    }

    @Transactional
    public List<LibraryItemResponse> file(String email, LibraryBatchRequest request) {
        long owner = owner(email);
        var ids = ids(request.entries());
        var add = SelectionValidator.ids(request.presentCategoryIds());
        var remove = SelectionValidator.ids(request.absentCategoryIds());

        if (!Collections.disjoint(add, remove)) {
            throw ShelfException.invalid();
        }

        shelves.requireOwned(owner, add);
        shelves.requireOwned(owner, remove);
        var entries = items.items(owner, ids);

        for (var selected : request.entries()) {
            var item = entries.get(selected.novelId());

            if (item == null) {
                throw ShelfException.missing();
            }

            if (!item.categoryIds().containsAll(add) || !Collections.disjoint(item.categoryIds(), remove)) {
                SelectionValidator.version(item.membershipVersion(), selected.membershipVersion());
            }
        }

        if (!add.isEmpty()) {
            jdbc.sql("""
                    INSERT INTO category_novel(user_id,category_id,novel_id) SELECT e.user_id,c.id,e.novel_id
                    FROM library_entry e JOIN categories c ON c.user_id=e.user_id
                    WHERE e.user_id=:owner AND c.id IN (:add) AND e.novel_id IN (:ids)
                    ON CONFLICT (category_id,novel_id) DO NOTHING
                    """).param("owner", owner).param("add", add).param("ids", ids).update();
        }

        if (!remove.isEmpty()) {
            jdbc.sql("DELETE FROM category_novel WHERE user_id=:owner AND category_id IN (:remove) AND novel_id IN (:ids)")
                    .param("owner", owner).param("remove", remove).param("ids", ids).update();
        }

        var updated = items.items(owner, ids);

        return ids.stream().map(updated::get).toList();
    }

    @Transactional
    public void remove(String email, List<SelectedEntryRequest> selected) {
        long owner = owner(email);
        var ids = ids(selected);

        if (jdbc.sql("SELECT count(*) FROM novels WHERE id IN (:ids)").param("ids", ids).query(Long.class).single() != ids.size()) {
            throw ShelfException.missing();
        }

        var entries = items.items(owner, ids);

        for (var target : selected) {
            var item = entries.get(target.novelId());

            if (item != null) {
                SelectionValidator.version(item.membershipVersion(), target.membershipVersion());
            }
        }

        deleteRows(owner, ids);
    }

    private void deleteRows(long owner, Collection<Long> ids) {
        jdbc.sql("DELETE FROM category_novel WHERE user_id=:owner AND novel_id IN (:ids)")
                .param("owner", owner).param("ids", ids).update();
        jdbc.sql("DELETE FROM library_entry WHERE user_id=:owner AND novel_id IN (:ids)")
                .param("owner", owner).param("ids", ids).update();
    }
}
