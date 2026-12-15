package com.novelrealm.module.library.migration;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.library.entry.ReadingStatus;
import com.novelrealm.module.library.failure.LibraryErrorKind;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.migration.LibraryEditionMoveRequest.ChapterPairRequest;
import com.novelrealm.module.library.migration.LibraryEditionMovedEvent.ChapterPair;

/**
 * Mihon's migration on the server: a library entry moves to another edition, of its work or of another work, with its
 * status and, as the member chose, its shelves and what was read of the chapters the app paired. Within one work the
 * entry changes edition; to another work, a new entry follows that work, and the old one leaves the library unless the
 * member keeps it, as Mihon's copy does. The reviews and comments of the old work stay with it.
 */
@Service
class LibraryEditionMoveService {

    private static final String ENTRY = """
            SELECT novel_id, edition_id, status, added_at FROM library_entry WHERE user_id = ? AND novel_id = ?
            """;

    private static final String FOLLOWS =
            "SELECT EXISTS (SELECT 1 FROM library_entry WHERE user_id = ? AND novel_id = ?)";

    private static final String IN_EDITION =
            "SELECT count(*) FROM chapters WHERE edition_id = ? AND id = ANY(CAST(? AS bigint[]))";

    private static final String CHANGE_EDITION =
            "UPDATE library_entry SET edition_id = :edition WHERE user_id = :member AND novel_id = :novel";

    // A copy joins the library now, or keeps the date of an entry the member already had; a move keeps the old date.
    private static final String FOLLOW_THE_OTHER_WORK = """
            INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
            SELECT user_id, :to, :edition, status,
                   CASE WHEN :keep THEN timezone('UTC', clock_timestamp()) ELSE added_at END
            FROM library_entry WHERE user_id = :member AND novel_id = :from
            ON CONFLICT (user_id, novel_id) DO UPDATE SET edition_id = EXCLUDED.edition_id, status = EXCLUDED.status,
                added_at = CASE WHEN :keep THEN library_entry.added_at ELSE EXCLUDED.added_at END
            """;

    private static final String SHELVE_THE_OTHER_WORK = """
            INSERT INTO category_novel (category_id, novel_id, user_id)
            SELECT category_id, :to, user_id FROM category_novel WHERE user_id = :member AND novel_id = :from
            ON CONFLICT DO NOTHING
            """;

    private static final String UNSHELVE_THE_OLD_WORK =
            "DELETE FROM category_novel WHERE user_id = :member AND novel_id = :from";

    private static final String LEAVE_THE_OLD_WORK =
            "DELETE FROM library_entry WHERE user_id = :member AND novel_id = :from";

    private final JdbcClient jdbc;
    private final UserDirectoryService userDirectory;
    private final EditionService editions;
    private final LibraryMembershipService memberships;
    private final ApplicationEventPublisher events;

    LibraryEditionMoveService(JdbcClient jdbc, UserDirectoryService userDirectory, EditionService editions,
            LibraryMembershipService memberships, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.userDirectory = userDirectory;
        this.editions = editions;
        this.memberships = memberships;
        this.events = events;
    }

    /**
     * Moves the entry of {@code novelId} to the edition the request names. A move to the edition the entry follows
     * already changes nothing, so a move sent twice within one work answers the same entry.
     *
     * @throws LibraryMoveRefusedException when the novel is not in the member's library, or when a chapter of the map
     *                                     is not of the entry's edition or of the new one, or comes twice
     */
    @Transactional
    LibraryEditionMoveResponse move(String email, Long novelId, LibraryEditionMoveRequest request) {
        Long memberId = userDirectory.requireIdByEmail(email);
        memberships.lock(memberId);
        Entry entry = requireEntry(memberId, novelId);
        EditionResponse target = editions.requireEdition(request.toEditionId());

        if (target.id().equals(entry.editionId())) {
            return entry.response();
        }

        List<ChapterPair> chapters = checkedMap(request.chapterMap(), entry.editionId(), target.id());
        boolean sameWork = target.novelId().equals(novelId);
        boolean keepsOld = request.keepOldEntry() && !sameWork;

        if (sameWork) {
            jdbc.sql(CHANGE_EDITION).param("edition", target.id()).param("member", memberId).param("novel", novelId)
                    .update();
        } else {
            followTheOtherWork(memberId, novelId, target, request);
        }

        events.publishEvent(new LibraryEditionMovedEvent(memberId, novelId, target.novelId(), chapters,
                request.readChapters(), keepsOld));

        if (!sameWork && !keepsOld) {
            List.of(UNSHELVE_THE_OLD_WORK, LEAVE_THE_OLD_WORK)
                    .forEach(step -> jdbc.sql(step).param("member", memberId).param("from", novelId).update());
        }

        return requireEntry(memberId, target.novelId()).response();
    }

    private void followTheOtherWork(Long memberId, Long novelId, EditionResponse target,
            LibraryEditionMoveRequest request) {
        if (!jdbc.sql(FOLLOWS).params(memberId, target.novelId()).query(Boolean.class).single()) {
            memberships.clearLinks(memberId, target.novelId());
        }

        jdbc.sql(FOLLOW_THE_OTHER_WORK).param("member", memberId).param("from", novelId).param("to", target.novelId())
                .param("edition", target.id()).param("keep", request.keepOldEntry()).update();

        if (request.categories()) {
            jdbc.sql(SHELVE_THE_OTHER_WORK).param("member", memberId).param("from", novelId)
                    .param("to", target.novelId()).update();
        }
    }

    /** The pairs of the map, once each chapter was found in its edition and named once. */
    private List<ChapterPair> checkedMap(List<ChapterPairRequest> map, Long fromEditionId, Long toEditionId) {
        Long[] from = map.stream().map(ChapterPairRequest::fromChapterId).toArray(Long[]::new);
        Long[] to = map.stream().map(ChapterPairRequest::toChapterId).toArray(Long[]::new);
        boolean fits = distinct(from) && distinct(to) && countIn(fromEditionId, from) == from.length
                && countIn(toEditionId, to) == to.length;

        if (!fits) {
            throw new LibraryMoveRefusedException(LibraryErrorKind.CHAPTER_MAP_MISMATCH);
        }

        return map.stream().map(pair -> new ChapterPair(pair.fromChapterId(), pair.toChapterId())).toList();
    }

    private long countIn(Long editionId, Long[] chapterIds) {
        return chapterIds.length == 0 ? 0
                : jdbc.sql(IN_EDITION).params(editionId, chapterIds).query(Long.class).single();
    }

    private Entry requireEntry(Long memberId, Long novelId) {
        return jdbc.sql(ENTRY).params(memberId, novelId).query((row, index) -> entryOf(row)).optional()
                .orElseThrow(() -> new LibraryMoveRefusedException(LibraryErrorKind.LIBRARY_ENTRY_NOT_FOUND));
    }

    private static boolean distinct(Long[] ids) {
        return new HashSet<>(List.of(ids)).size() == ids.length;
    }

    private static Entry entryOf(ResultSet row) throws SQLException {
        return new Entry(row.getLong("novel_id"), row.getLong("edition_id"),
                ReadingStatus.valueOf(row.getString("status")), row.getObject("added_at", LocalDateTime.class));
    }

    /** A library entry as its row holds it: the time it joined the library is in UTC. */
    private record Entry(Long novelId, Long editionId, ReadingStatus status, LocalDateTime addedAt) {

        LibraryEditionMoveResponse response() {
            return new LibraryEditionMoveResponse(novelId, editionId, status, addedAt.toInstant(ZoneOffset.UTC));
        }
    }
}
