package com.novelrealm.module.ingestion.source;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.catalog.edition.SourceFreshnessProjection;
import com.novelrealm.module.catalog.novel.NovelImportRequest;
import com.novelrealm.module.catalog.novel.NovelStatus;

/**
 * A novel as a source describes it, in a shape independent of the provider's JSON. A novel of a catalogue page lacks
 * the author, the description and the genres, which its detail gives.
 *
 * @param sourceId      its stable id at the source, 0 when the source gives none
 * @param slug          its slug at the source, which also addresses it in the reader of the source
 * @param author        its one author, blank when the source names none
 * @param coverUrl      the absolute address of its cover, null when it has none
 * @param rawStatus     the status in the words of the source, such as {@code releasing}
 * @param chapterCount  the number of chapters the source announces
 * @param latestNumber  the number of the latest chapter the source announces
 * @param lastChapterAt when the latest chapter came out
 * @param genres        the names of its genres
 */
public record SourceNovelResponse(
        long sourceId,
        String slug,
        String title,
        String author,
        String description,
        @Nullable String coverUrl,
        String rawStatus,
        boolean nsfw,
        int chapterCount,
        @Nullable BigDecimal latestNumber,
        @Nullable Instant lastChapterAt,
        List<String> genres) {

    private static final Pattern WORD_SEPARATOR = Pattern.compile("[^\\p{L}]+");
    private static final Set<String> COMPLETED_WORDS = Set.of("end", "ended");
    private static final List<String> COMPLETED_WORD_STARTS = List.of("complet", "finish");

    /**
     * {@link NovelStatus#COMPLETED} when a word of the status says the novel is over ({@code completed},
     * {@code finished}, {@code ended}), {@link NovelStatus#ONGOING} otherwise ({@code releasing}, {@code hiatus},
     * {@code suspended}). Whole words, since {@code suspended} contains {@code end}.
     */
    public NovelStatus novelStatus() {
        if (rawStatus == null) {
            return NovelStatus.ONGOING;
        }

        boolean over = Arrays.stream(WORD_SEPARATOR.split(rawStatus.toLowerCase(Locale.ROOT)))
                .anyMatch(SourceNovelResponse::meansOver);
        return over ? NovelStatus.COMPLETED : NovelStatus.ONGOING;
    }

    public SourceFreshnessProjection freshness() {
        return new SourceFreshnessProjection(chapterCount, latestNumber, lastChapterAt);
    }

    /** The novel as the catalogue stores it for this source, at its address there. */
    public NovelImportRequest toImport(String source, String address) {
        return new NovelImportRequest(source, sourceId, slug, address, title, author, description, coverUrl,
                novelStatus(), nsfw, genres, freshness());
    }

    private static boolean meansOver(String word) {
        return COMPLETED_WORDS.contains(word) || COMPLETED_WORD_STARTS.stream().anyMatch(word::startsWith);
    }
}
