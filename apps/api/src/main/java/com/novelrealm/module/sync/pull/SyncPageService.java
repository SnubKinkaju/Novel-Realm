package com.novelrealm.module.sync.pull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.category.MemberCategoryProjection;
import com.novelrealm.module.sync.category.MemberCategoryRepository;
import com.novelrealm.module.sync.category.MembershipProjection;
import com.novelrealm.module.sync.category.MembershipRepository;
import com.novelrealm.module.sync.chapter.MemberChapterProjection;
import com.novelrealm.module.sync.chapter.MemberChapterRepository;
import com.novelrealm.module.sync.novel.MemberNovelProjection;
import com.novelrealm.module.sync.novel.MemberNovelRepository;
import com.novelrealm.module.sync.pull.SyncCursorId.Phase;
import com.novelrealm.module.sync.setting.HistoryClearProjection;
import com.novelrealm.module.sync.setting.HistoryClearRepository;
import com.novelrealm.module.sync.setting.MemberPreferenceProjection;
import com.novelrealm.module.sync.setting.MemberPreferenceRepository;

/**
 * The page of a pull: the rows past the cursor, at most {@value #PAGE_NOVELS} novel documents and
 * {@value #PAGE_CHAPTERS} chapters, read a kind at a time with one query each, never a query per row. The rows the
 * batch itself changed, past the last seq before it, are left out: the echo carries them.
 */
@Service
public class SyncPageService {

    static final int PAGE_NOVELS = 200;
    static final int PAGE_CHAPTERS = 5_000;
    static final int PAGE_MEMBERSHIPS = 5_000;
    static final int PAGE_SETTINGS = 1_000;

    /** The categories and settings of a first pull come in one page whatever their number. */
    static final int ALL_SETTINGS = 100_000;

    private final MemberNovelRepository novels;
    private final MemberChapterRepository chapters;
    private final MemberCategoryRepository categories;
    private final MembershipRepository memberships;
    private final HistoryClearRepository clears;
    private final MemberPreferenceRepository preferences;

    SyncPageService(MemberNovelRepository novels, MemberChapterRepository chapters,
            MemberCategoryRepository categories, MembershipRepository memberships, HistoryClearRepository clears,
            MemberPreferenceRepository preferences) {
        this.novels = novels;
        this.chapters = chapters;
        this.categories = categories;
        this.memberships = memberships;
        this.clears = clears;
        this.preferences = preferences;
    }

    /**
     * The page past the cursor.
     *
     * @param seqs the last seq of the member's rows before the batch applied, which the page reads up to, and after
     */
    public SyncPage page(long userId, SyncCursorId cursor, Seqs seqs) {
        PageBuilder page = new PageBuilder();
        SyncCursorId at = cursor;
        boolean finished = true;

        while (finished && at.phase() != Phase.CHANGES) {
            at = switch (at.phase()) {
                case SETTINGS -> settings(userId, at, page);
                case NOVELS -> firstNovels(userId, at, page);
                case CHAPTERS -> firstChapters(userId, at, page);
                case CHANGES -> at;
            };

            finished = !page.full();
        }

        if (finished) {
            at = changes(userId, at, seqs, page);
            finished = !page.full() && at.after() == seqs.after() && !seqs.changedUnnamedRows();
        }

        page.complete(novels);

        return new SyncPage(page.rows(), at, !finished);
    }

    private SyncCursorId settings(long userId, SyncCursorId at, PageBuilder page) {
        page.categories.addAll(categories.findChanged(userId, 0, at.snapshot(), ALL_SETTINGS));
        page.clears.addAll(clears.findOfMember(userId, at.snapshot()));
        page.preferences.addAll(preferences.findChanged(userId, 0, at.snapshot(), ALL_SETTINGS));

        return at.next(Phase.NOVELS, 0);
    }

    private SyncCursorId firstNovels(long userId, SyncCursorId at, PageBuilder page) {
        int room = PAGE_NOVELS - page.documents.size();
        List<MemberNovelProjection> rows = novels.findChanged(userId, at.after(), at.snapshot(), room);
        rows.forEach(page::addNovel);
        page.memberships.addAll(memberships.findOfNovels(rows.stream().map(MemberNovelProjection::id).toList(),
                at.snapshot()));

        if (rows.size() < room) {
            return at.next(Phase.CHAPTERS, 0);
        }

        page.markFull();

        return at.next(Phase.NOVELS, rows.getLast().seq());
    }

    private SyncCursorId firstChapters(long userId, SyncCursorId at, PageBuilder page) {
        int room = PAGE_CHAPTERS - page.chapters.size();
        List<MemberChapterProjection> rows = chapters.findChanged(userId, at.after(), at.snapshot(), room);

        for (MemberChapterProjection chapter : rows) {
            if (!page.fits(chapter.novelRowId())) {
                page.markFull();

                return at.next(Phase.CHAPTERS, page.lastChapterSeq(at.after()));
            }

            page.addChapter(chapter);
        }

        if (rows.size() < room) {
            return at.next(Phase.CHANGES, at.snapshot());
        }

        page.markFull();

        return at.next(Phase.CHAPTERS, rows.getLast().seq());
    }

    /**
     * The changes past the cursor in the order of their seqs. Each kind is read up to its limit; a kind that reached
     * it may hold rows the page did not read, so the page takes nothing past the last row it read of that kind.
     */
    private SyncCursorId changes(long userId, SyncCursorId at, Seqs seqs, PageBuilder page) {
        int novelRoom = PAGE_NOVELS - page.documents.size();
        int chapterRoom = PAGE_CHAPTERS - page.chapters.size();

        if (novelRoom <= 0 || chapterRoom <= 0) {
            page.markFull();

            return at;
        }

        List<List<? extends Record>> kinds = List.of(
                novels.findChanged(userId, at.after(), seqs.before(), novelRoom),
                chapters.findChanged(userId, at.after(), seqs.before(), chapterRoom),
                memberships.findChanged(userId, at.after(), seqs.before(), PAGE_MEMBERSHIPS),
                categories.findChanged(userId, at.after(), seqs.before(), PAGE_SETTINGS),
                clears.findChanged(userId, at.after(), seqs.before(), PAGE_SETTINGS),
                preferences.findChanged(userId, at.after(), seqs.before(), PAGE_SETTINGS));
        List<Integer> limits = List.of(novelRoom, chapterRoom, PAGE_MEMBERSHIPS, PAGE_SETTINGS, PAGE_SETTINGS,
                PAGE_SETTINGS);
        long readUpTo = seqs.before();

        for (int kind = 0; kind < kinds.size(); kind++) {
            List<? extends Record> rows = kinds.get(kind);

            if (!rows.isEmpty() && rows.size() >= limits.get(kind)) {
                readUpTo = Math.min(readUpTo, PulledRowsProjection.seqOf(rows.getLast()));
            }
        }

        long last = page.takeInOrder(kinds, readUpTo, at.after());
        boolean everything = !page.full() && readUpTo == seqs.before();

        if (!everything) {
            page.markFull();
        }

        return at.next(Phase.CHANGES, everything ? seqs.resumeFrom() : last);
    }

    /**
     * The last seq of the member's rows around a batch.
     *
     * @param before             the last before the batch applied, which a page reads up to
     * @param after              the last once it applied
     * @param changedUnnamedRows whether the batch changed rows it did not name, which its echo does not carry
     */
    public record Seqs(long before, long after, boolean changedUnnamedRows) {

        /**
         * Where a pull that read everything goes on from: past the batch's seqs when its echo carries every row it
         * changed, else from before them, so that the next page brings the rows a clear or a merge changed.
         */
        long resumeFrom() {
            return changedUnnamedRows ? before : after;
        }
    }

    /**
     * A page of a pull.
     *
     * @param next where the next page starts
     * @param more whether rows remain past this page
     */
    public record SyncPage(PulledRowsProjection rows, SyncCursorId next, boolean more) {}

    /** The rows of a page as it fills, within its limits. */
    private static final class PageBuilder {

        private final Set<Long> documents = new LinkedHashSet<>();
        private final List<MemberNovelProjection> novelRows = new ArrayList<>();
        private final List<MemberChapterProjection> chapters = new ArrayList<>();
        private final List<MembershipProjection> memberships = new ArrayList<>();
        private final List<MemberCategoryProjection> categories = new ArrayList<>();
        private final List<HistoryClearProjection> clears = new ArrayList<>();
        private final List<MemberPreferenceProjection> preferences = new ArrayList<>();
        private boolean full;

        boolean full() {
            return full;
        }

        void markFull() {
            full = true;
        }

        boolean fits(long novelRowId) {
            return documents.contains(novelRowId) || documents.size() < PAGE_NOVELS;
        }

        void addNovel(MemberNovelProjection novel) {
            documents.add(novel.id());
            novelRows.add(novel);
        }

        void addChapter(MemberChapterProjection chapter) {
            documents.add(chapter.novelRowId());
            chapters.add(chapter);
        }

        long lastChapterSeq(long otherwise) {
            return chapters.isEmpty() ? otherwise : chapters.getLast().seq();
        }

        /** Adds a change when the page has room for it. */
        boolean take(Record row) {
            switch (row) {
                case MemberNovelProjection novel when fits(novel.id()) -> addNovel(novel);
                case MemberChapterProjection chapter when fits(chapter.novelRowId())
                        && chapters.size() < PAGE_CHAPTERS -> addChapter(chapter);
                case MembershipProjection membership when fits(membership.novelRowId()) -> {
                    documents.add(membership.novelRowId());
                    memberships.add(membership);
                }
                case MemberCategoryProjection category -> categories.add(category);
                case HistoryClearProjection clear -> clears.add(clear);
                case MemberPreferenceProjection preference -> preferences.add(preference);
                default -> {
                    return false;
                }
            }

            return true;
        }

        /**
         * Takes the changes up to a seq in their order while the page has room, and answers the seq of the last one
         * it took.
         */
        long takeInOrder(List<List<? extends Record>> kinds, long readUpTo, long after) {
            List<Record> ordered = kinds.stream().flatMap(List::stream).map(Record.class::cast)
                    .filter(row -> PulledRowsProjection.seqOf(row) <= readUpTo)
                    .sorted(Comparator.comparingLong(PulledRowsProjection::seqOf))
                    .toList();
            long last = after;

            for (Record row : ordered) {
                if (!take(row)) {
                    markFull();

                    return last;
                }

                last = PulledRowsProjection.seqOf(row);
            }

            return last;
        }

        /** Reads the novels whose chapters or memberships the page holds without the novel's own row. */
        void complete(MemberNovelRepository novels) {
            Set<Long> missing = new LinkedHashSet<>(documents);
            novelRows.forEach(novel -> missing.remove(novel.id()));
            novelRows.addAll(novels.findByIds(missing));
        }

        PulledRowsProjection rows() {
            return new PulledRowsProjection(List.copyOf(novelRows), List.copyOf(memberships), List.copyOf(chapters),
                    List.copyOf(categories), List.copyOf(clears), List.copyOf(preferences));
        }
    }
}
