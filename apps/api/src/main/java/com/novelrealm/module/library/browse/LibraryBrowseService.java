package com.novelrealm.module.library.browse;

import java.util.EnumMap;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.library.browse.LibraryBrowseRequest.LibraryBrowseSort;
import com.novelrealm.module.library.browse.LibraryBrowseRequest.LibrarySortDirection;
import com.novelrealm.module.library.entry.ReadingStatus;
import com.novelrealm.module.library.filing.LibraryItemRepository;
import com.novelrealm.module.library.membership.ShelfException;
import com.novelrealm.module.library.ordering.ShelfOrderService;
import com.novelrealm.platform.web.PageResponse;

/**
 * Pages the library of a member. Its sorts follow Mihon's: a missing value ranks lowest, unread novels stay ahead of
 * finished ones in both directions, and ties fall back to the title in ascending order.
 */
@Service
class LibraryBrowseService {
    private static final String CHAPTERS = "FROM chapters c WHERE c.edition_id=e.edition_id";
    private static final String SCOPED = """
            WITH scoped AS (
                SELECT e.novel_id, e.status, e.added_at, n.title, n.author, %s AS sort_key,
                    (SELECT count(*) FROM chapters c WHERE c.edition_id=e.edition_id AND NOT EXISTS
                       (SELECT FROM chapter_progress p WHERE p.user_id=e.user_id AND p.chapter_id=c.id AND p.is_read)) AS unread
                FROM library_entry e JOIN novels n ON n.id=e.novel_id WHERE e.user_id=:owner
            """;
    private static final String FOLDED = "lower(regexp_replace(normalize(%s, NFD), '[\\u0300-\\u036f]', '', 'g'))";
    private static final String FILTER = """
            ), results AS (SELECT *, (strpos(%1$s,%3$s)>0 OR strpos(%2$s,%3$s)>0)
                AND (NOT :unread OR unread>0) AS matches FROM scoped)
            """.formatted(FOLDED.formatted("title"), FOLDED.formatted("author"), FOLDED.formatted("CAST(:q AS text)"));
    private final JdbcClient jdbc;
    private final LibraryItemRepository items;
    private final UserDirectoryService users;
    private final ShelfOrderService shelves;

    LibraryBrowseService(JdbcClient jdbc, LibraryItemRepository items, UserDirectoryService users, ShelfOrderService shelves) {
        this.jdbc = jdbc;
        this.items = items;
        this.users = users;
        this.shelves = shelves;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public LibraryBrowseResponse browse(String email, LibraryBrowseRequest req) {
        long owner = users.requireIdByEmail(email);
        boolean personal = req.scope() == LibraryBrowseRequest.ShelfScopeType.CATEGORY;

        if (personal != (req.categoryId() != null) || req.page() < 0 || req.size() < 1 || req.size() > 100) {
            throw ShelfException.invalid();
        }

        if (personal) {
            shelves.requireOwned(owner, List.of(req.categoryId()));
        }

        String scoped = SCOPED.formatted(sortKey(req.sort())) + switch (req.scope()) {
            case ALL -> "";
            case UNCATEGORIZED -> " AND NOT EXISTS (SELECT FROM category_novel cn WHERE cn.user_id=e.user_id AND cn.novel_id=n.id)";
            case CATEGORY -> " AND EXISTS (SELECT FROM category_novel cn WHERE cn.user_id=e.user_id AND cn.novel_id=n.id AND cn.category_id=:category)";
        } + FILTER;

        var params = new java.util.HashMap<String,Object>();
        params.put("owner", owner);
        params.put("q", req.q().strip());
        params.put("unread", req.unreadOnly());
        params.put("seed", req.seed());

        if (personal) {
            params.put("category", req.categoryId());
        }

        record Count(ReadingStatus status, long scoped, long filtered) {}
        var counts = jdbc.sql(scoped + " SELECT status,count(*),count(*) FILTER (WHERE matches) FROM results GROUP BY status")
                .params(params).query((r,i) -> new Count(ReadingStatus.valueOf(r.getString(1)), r.getLong(2), r.getLong(3))).list();
        var byStatus = new EnumMap<ReadingStatus,Long>(ReadingStatus.class);

        for (var status : ReadingStatus.values()) {
            byStatus.put(status, 0L);
        }
        counts.forEach(count -> byStatus.put(count.status(), count.filtered()));
        long filtered = req.status() == null ? counts.stream().mapToLong(Count::filtered).sum() : byStatus.getOrDefault(req.status(), 0L);
        String order = sortOrder(req.sort(), req.effectiveDirection());

        String statusFilter = "";

        if (req.status() != null) {
            statusFilter = " AND status=:status";
            params.put("status", req.status().name());
        }

        var ids = jdbc.sql(scoped + " SELECT novel_id FROM results WHERE matches" + statusFilter
                + " ORDER BY " + order + " LIMIT :size OFFSET :offset").params(params)
                .param("size", req.size()).param("offset", (long) req.page()*req.size()).query((row, index) -> row.getLong(1)).list();
        var found = items.items(owner, ids);
        var page = new PageResponse<>(ids.stream().map(found::get).toList(), req.page(), req.size(), filtered,
                (int) Math.ceilDiv(filtered, req.size()));
        return new LibraryBrowseResponse(page, counts.stream().mapToLong(Count::scoped).sum(), byStatus);
    }

    /** The value a followed novel is ranked by, over {@code library_entry e} joined to {@code novels n}. */
    private static String sortKey(LibraryBrowseSort sort) {
        return switch (sort) {
            case ADDED -> "e.added_at";
            case TOTAL_CHAPTERS -> "(SELECT count(*) " + CHAPTERS + ")";
            case LAST_READ -> """
                    (SELECT max(p.read_at) FROM chapter_progress p JOIN chapters c ON c.id=p.chapter_id
                     WHERE p.user_id=e.user_id AND c.novel_id=n.id)""";
            case LAST_UPDATE -> "coalesce(n.last_synced_at, n.updated_at AT TIME ZONE 'UTC')";
            case LATEST_CHAPTER -> "coalesce(n.source_last_chapter_at, (SELECT max(c.created_at) " + CHAPTERS
                    + ") AT TIME ZONE 'UTC')";
            case CHAPTER_FETCH_DATE -> "(SELECT max(c.created_at) " + CHAPTERS + ")";
            case TITLE, UNREAD, RANDOM -> "NULL::int";
        };
    }

    /** The ORDER BY of the scoped rows, which carry {@code sort_key}, {@code unread}, {@code title} and {@code novel_id}. */
    private static String sortOrder(LibraryBrowseSort sort, LibrarySortDirection direction) {
        boolean ascending = direction == LibrarySortDirection.ASCENDING;
        String way = ascending ? " ASC" : " DESC";

        return switch (sort) {
            case TITLE -> "title" + way + ",novel_id";
            case UNREAD -> "unread=0,unread" + way + ",title,novel_id";
            case RANDOM -> "md5(concat(novel_id, ':', :seed)),novel_id";
            default -> "sort_key" + way + (ascending ? " NULLS FIRST" : " NULLS LAST") + ",title,novel_id";
        };
    }
}
