package com.novelrealm.module.library.filing;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.library.filing.FilingRequest.ShelfPlacementRequest;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.membership.SelectionValidator;
import com.novelrealm.module.library.membership.ShelfException;
import com.novelrealm.module.library.ordering.ShelfOrderService;
import com.novelrealm.module.library.preference.ShelfPreferenceService;

@Service
class LibraryFilingService {
    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final NovelCatalogService novels;
    private final LibraryMembershipService memberships;
    private final ShelfPreferenceService preferences;
    private final ShelfOrderService shelves;
    private final LibraryItemRepository items;
    private final WorkMergeLogService mergeLog;

    LibraryFilingService(JdbcClient jdbc, UserDirectoryService users, NovelCatalogService novels, LibraryMembershipService memberships,
                         ShelfPreferenceService preferences, ShelfOrderService shelves, LibraryItemRepository items,
                         WorkMergeLogService mergeLog) {
        this.jdbc = jdbc;
        this.users = users;
        this.novels = novels;
        this.memberships = memberships;
        this.preferences = preferences;
        this.shelves = shelves;
        this.items = items;
        this.mergeLog = mergeLog;
    }

    /** The novel as the member files it; an id a merge absorbed answers the work it went to, as the entry did. */
    @Transactional(readOnly = true)
    public LibraryItemResponse get(String email, long novel) {
        return require(users.requireIdByEmail(email), mergeLog.currentWorkOf(novel));
    }

    private LibraryItemResponse require(long owner, long novel) {
        return Optional.ofNullable(items.items(owner, List.of(novel)).get(novel)).orElseThrow(ShelfException::missing);
    }

    @Transactional
    public LibraryItemResponse file(String email, long novel, FilingRequest body, boolean initial) {
        long owner = users.requireIdByEmail(email);
        memberships.lock(owner);
        var current = items.items(owner, List.of(novel)).get(novel);

        if (initial && current != null) {
            return current;
        }

        if (!initial && current == null) {
            throw ShelfException.missing();
        }

        novels.requireNovel(novel);
        ShelfPlacementRequest placement = body.placement();

        if (placement == null) {
            if (!initial) {
                throw ShelfException.invalid();
            }

            placement = defaultPlacement(owner);
        }

        Set<Long> selected = new TreeSet<>(SelectionValidator.ids(placement.categoryIds()));
        shelves.requireOwned(owner, selected);
        var names = placement.newCategoryNames().stream().map(shelves::name).toList();

        if (new HashSet<>(names).size() != names.size()) {
            throw ShelfException.invalid();
        }

        var newNames = names.stream().filter(name -> {
            var id = shelves.findName(owner, name);
            id.ifPresent(selected::add);

            return id.isEmpty();
        }).toList();

        if (current != null) {
            if (newNames.isEmpty() && selected.equals(new HashSet<>(current.categoryIds()))) {
                return current;
            }

            SelectionValidator.version(current.membershipVersion(), body.expectedMembershipVersion());
        }

        if (!newNames.isEmpty()) {
            SelectionValidator.version(shelves.summary(owner).shelfVersion(), body.expectedShelfVersion());
            newNames.forEach(name -> selected.add(shelves.getOrCreate(owner, name)));
        }

        memberships.ensureFollow(owner, novel);

        if (selected.isEmpty()) {
            memberships.clearLinks(owner, novel);
        } else {
            jdbc.sql("DELETE FROM category_novel WHERE user_id=:owner AND novel_id=:novel AND category_id NOT IN (:ids)")
                    .param("owner", owner).param("novel", novel).param("ids", selected).update();
            jdbc.sql("""
                    INSERT INTO category_novel(user_id, category_id, novel_id)
                    SELECT user_id,id,:novel FROM categories WHERE user_id=:owner AND id IN (:ids)
                    ON CONFLICT (category_id,novel_id) DO NOTHING
                    """).param("owner", owner).param("novel", novel).param("ids", selected).update();
        }

        return require(owner, novel);
    }

    private ShelfPlacementRequest defaultPlacement(long owner) {
        var value = preferences.get(owner);

        return switch (value.mode()) {
            case UNCATEGORIZED -> new ShelfPlacementRequest(List.of(), List.of());
            case CATEGORY -> new ShelfPlacementRequest(List.of(value.categoryId()), List.of());
            case ASK -> {
                if (!shelves.summary(owner).categories().isEmpty()) {
                    throw ShelfException.choose();
                }

                yield new ShelfPlacementRequest(List.of(), List.of());
            }
        };
    }
}
