package com.novelrealm.module.library.preference;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.membership.ShelfException;
import com.novelrealm.module.library.ordering.ShelfOrderService;
import com.novelrealm.module.library.preference.ShelfPreferenceResponse.ShelfDestinationType;

@Service
public class ShelfPreferenceService {
    private final JdbcClient jdbc;
    private final UserDirectoryService users;
    private final LibraryMembershipService memberships;
    private final ShelfOrderService shelves;

    ShelfPreferenceService(JdbcClient jdbc, UserDirectoryService users, LibraryMembershipService memberships, ShelfOrderService shelves) {
        this.jdbc = jdbc;
        this.users = users;
        this.memberships = memberships;
        this.shelves = shelves;
    }

    public ShelfPreferenceResponse get(long owner) {
        return jdbc.sql("SELECT mode, category_id FROM library_shelf_preference WHERE user_id = ?")
                .param(owner).query((r,i) -> new ShelfPreferenceResponse(ShelfDestinationType.valueOf(r.getString(1)),
                        r.getObject(2, Long.class))).optional().orElse(new ShelfPreferenceResponse(ShelfDestinationType.UNCATEGORIZED, null));
    }

    ShelfPreferenceResponse get(String email) {
        return get(users.requireIdByEmail(email));
    }

    @Transactional
    public ShelfPreferenceResponse set(String email, ShelfPreferenceResponse value) {
        long owner = users.requireIdByEmail(email);
        memberships.lock(owner);

        if ((value.mode() == ShelfDestinationType.CATEGORY) != (value.categoryId() != null)) {
            throw ShelfException.invalid();
        }

        if (value.categoryId() != null) {
            shelves.requireOwned(owner, List.of(value.categoryId()));
        }

        if (value.mode() == ShelfDestinationType.UNCATEGORIZED) {
            jdbc.sql("DELETE FROM library_shelf_preference WHERE user_id = ?").param(owner).update();
        } else {
            jdbc.sql("""
                    INSERT INTO library_shelf_preference (user_id,mode,category_id) VALUES (:owner,:mode,:category)
                    ON CONFLICT (user_id) DO UPDATE SET mode=excluded.mode, category_id=excluded.category_id
                    """).param("owner", owner).param("mode", value.mode().name()).param("category", value.categoryId(), java.sql.Types.BIGINT).update();
        }

        return value;
    }
}
