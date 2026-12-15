package com.novelrealm.module.catalog.chapter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.novelrealm.module.catalog.merge.WorksMergedEvent;

/**
 * The list of the chapters of each novel, without their text, kept in memory: a novel page asked for it up to three
 * times (the list, the resume point, the comment counts) and the library once per novel, 3,144 rows for the longest
 * novel, which made it the first query of the database in the load test once the Fil was fixed.
 *
 * <p>The ingestion writes the chapters through {@link ChapterCatalogService#addChapter}, which forgets the novel's list
 * after each chapter it stores, and a sheet report through the edition, then {@link #forgetAfterCommit}; a merge of two
 * works moves chapters too, and both lists are forgotten once it commits. A list read while a chapter was being stored
 * is not kept, so that it cannot outlive that change, nor one read from a snapshot older than the change. A list is
 * read again after {@link #LIFETIME} all the same, for a change made in the database by hand, such as a migration.
 */
@Service
public class ChapterIndexService {

    /**
     * The chapters kept, of all novels, about 36 MB at some 180 bytes a row: the development catalogue holds 5,676 and its
     * longest novel 3,144. Past it the lists least recently read go first.
     */
    static final int CHAPTERS = 200_000;

    static final Duration LIFETIME = Duration.ofMinutes(10);

    private final ChapterRepository chapterRepository;
    private final LongSupplier nanoTime;
    private final int budget;
    private final Map<Long, Long> versions = new ConcurrentHashMap<>();
    // In the order of their last reading, the least recent first; it guards keptChapters as well as itself.
    private final Map<Long, Kept> kept = new LinkedHashMap<>(16, 0.75f, true);
    private int keptChapters;

    @Autowired
    ChapterIndexService(ChapterRepository chapterRepository) {
        this(chapterRepository, System::nanoTime, CHAPTERS);
    }

    ChapterIndexService(ChapterRepository chapterRepository, LongSupplier nanoTime, int budget) {
        this.chapterRepository = chapterRepository;
        this.nanoTime = nanoTime;
        this.budget = budget;
    }

    /** The chapters of the novel in reading order, and the tag that names this version of them. */
    ChapterIndex of(long novelId) {
        Kept known;

        synchronized (kept) {
            known = kept.get(novelId);
        }

        if (known != null && nanoTime.getAsLong() - known.readAt() < LIFETIME.toNanos()) {
            return known.index();
        }

        long version = versions.getOrDefault(novelId, 0L);
        long readAt = nanoTime.getAsLong();
        List<ChapterResponse> chapters = List.copyOf(chapterRepository.summaries(novelId));
        ChapterIndex index = new ChapterIndex(chapters, tagOf(novelId, chapters));

        // An empty list is not kept: it costs nothing of the budget, so ids of novels that do not exist would add up.
        if (chapters.isEmpty() || readFromAnOlderSnapshot()) {
            return index;
        }

        synchronized (kept) {
            if (versions.getOrDefault(novelId, 0L) == version) {
                remove(novelId);
                kept.put(novelId, new Kept(index, readAt));
                keptChapters += chapters.size();
                keepWithinBudget(novelId);
            }
        }

        return index;
    }

    /** A merge moved the chapters of the absorbed work to the kept one. */
    @TransactionalEventListener
    void onWorksMerged(WorksMergedEvent merge) {
        forget(merge.keptNovelId());
        forget(merge.absorbedNovelId());
    }

    /** The novel's chapters changed: its list is read again, and a reading under way is not kept. */
    void forget(long novelId) {
        synchronized (kept) {
            versions.merge(novelId, 1L, Long::sum);
            remove(novelId);
        }
    }

    /**
     * {@link #forget}, once the transaction under way commits, or at once outside one: a list read before the commit,
     * which does not hold the change, must not be kept after it.
     */
    public void forgetAfterCommit(long novelId) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            forget(novelId);

            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                forget(novelId);
            }
        });
    }

    /**
     * Whether the list was read in a transaction whose snapshot may predate the version read before it: REPEATABLE_READ
     * takes its snapshot at its first statement, so a chapter stored and forgotten since would be missing from a list
     * kept under the new version.
     */
    private static boolean readFromAnOlderSnapshot() {
        Integer isolation = TransactionSynchronizationManager.getCurrentTransactionIsolationLevel();

        return TransactionSynchronizationManager.isActualTransactionActive() && isolation != null
                && isolation >= Connection.TRANSACTION_REPEATABLE_READ;
    }

    private void remove(long novelId) {
        Kept gone = kept.remove(novelId);

        if (gone != null) {
            keptChapters -= gone.index().chapters().size();
        }
    }

    /** Drops the lists least recently read until the chapters kept fit, the one just read last of all. */
    private void keepWithinBudget(long justRead) {
        Iterator<Map.Entry<Long, Kept>> eldest = kept.entrySet().iterator();

        while (keptChapters > budget && eldest.hasNext()) {
            Map.Entry<Long, Kept> entry = eldest.next();

            if (entry.getKey() != justRead) {
                keptChapters -= entry.getValue().index().chapters().size();
                eldest.remove();
            }
        }
    }

    /** A weak tag, as Tomcat compresses no response with a strong one, of what the clients see of each chapter. */
    private static String tagOf(long novelId, List<ChapterResponse> chapters) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update(Long.toString(novelId).getBytes(StandardCharsets.UTF_8));

            for (ChapterResponse chapter : chapters) {
                String row = "\n" + chapter.id() + "|" + chapter.editionId() + "|" + chapter.chapterNumber() + "|"
                        + chapter.createdAt() + "|" + chapter.address() + "|" + chapter.title() + "|"
                        + chapter.publishedAt();
                digest.update(row.getBytes(StandardCharsets.UTF_8));
            }

            return "W/\"" + HexFormat.of().formatHex(digest.digest(), 0, 16) + "\"";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is part of every JVM", impossible);
        }
    }

    /** The chapters of a novel without their text, and their tag for the revalidation of the clients. */
    record ChapterIndex(List<ChapterResponse> chapters, String tag) {

        /**
         * The chapters of one edition of the novel, under the tag of the novel's list: a change of the edition's
         * chapters changes that list, and so its tag, and a tag is compared only with those of the same address.
         */
        ChapterIndex ofEdition(long editionId) {
            return new ChapterIndex(chapters.stream().filter(chapter -> chapter.editionId() == editionId).toList(),
                    tag);
        }

        /**
         * The chapters of the default edition of the novel, under the tag of the novel's list as {@link #ofEdition}:
         * the whole list while its chapters belong to one edition, the default edition being asked of
         * {@code defaultEdition} only once a merge brought in others.
         */
        ChapterIndex ofDefaultEdition(LongSupplier defaultEdition) {
            boolean oneEdition = chapters.stream().map(ChapterResponse::editionId).distinct().limit(2).count() < 2;

            return oneEdition ? this : ofEdition(defaultEdition.getAsLong());
        }
    }

    private record Kept(ChapterIndex index, long readAt) {}
}
