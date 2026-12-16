package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * The chapters of an edition as the reports of its sheet write them, and those an app does not hold yet. A report
 * carries no text: the server stores a reported chapter with an empty text, which the app reads from the source. One
 * member's report is enough for a chapter to reach every member; chapters are only ever added.
 */
@Service
public class EditionChapterService {

    private final EditionChapterRepository chapterRepository;

    EditionChapterService(EditionChapterRepository chapterRepository) {
        this.chapterRepository = chapterRepository;
    }

    /** The chapters the edition holds at these addresses, by address. */
    @Transactional(readOnly = true)
    public Map<String, EditionChapterProjection> chaptersAt(Long editionId, Collection<String> addresses) {
        if (addresses.isEmpty()) {
            return Map.of();
        }

        return chapterRepository.findAt(editionId, addresses.toArray(String[]::new)).stream()
                .map(EditionChapterService::projectionOf)
                .collect(Collectors.toMap(EditionChapterProjection::address, Function.identity()));
    }

    /** How many chapters the edition holds, and the highest ordinal among them. */
    @Transactional(readOnly = true)
    public EditionExtent extentOf(Long editionId) {
        EditionChapterRepository.ExtentRow extent = chapterRepository.findExtent(editionId);

        return new EditionExtent(extent.getChapters(), extent.getLastOrdinal());
    }

    /**
     * Stores, without their text, chapters a member reported in an edition of a work.
     *
     * @return the chapters stored
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<EditionChapterProjection> insert(
            Long novelId, Long editionId, List<ReportedChapterRequest> chapters, Long reporterId) {
        if (chapters.isEmpty()) {
            return List.of();
        }

        List<ChapterRow> rows = chapters.stream()
                .map(chapter -> new ChapterRow(chapter.chapterNumber(), chapter.title(),
                        plainOrNull(chapter.sourceNumber()), chapter.address(), textOrNull(chapter.publishedAt()),
                        chapter.listedLate()))
                .toList();

        return chapterRepository.insert(novelId, editionId, JsonMapper.shared().writeValueAsString(rows), reporterId)
                .stream().map(EditionChapterService::projectionOf).toList();
    }

    /**
     * The chapters each edition holds past a chapter id, at most {@code limit} per edition and {@code total} in all:
     * those of the lowest ids, the editions in the order of the map, so that the next read starts after the highest id
     * among them. Every member's chapters count, one reporter being enough. One query reads every edition.
     *
     * @param afterIds the chapter id each edition is read after, 0 to read it from its start, by the id of the edition
     */
    @Transactional(readOnly = true)
    public List<ListedChapter> chaptersAfterIds(Map<Long, Long> afterIds, int limit, int total) {
        if (afterIds.isEmpty()) {
            return List.of();
        }

        Long[] editionIds = afterIds.keySet().toArray(Long[]::new);
        Long[] chapterIds = afterIds.values().toArray(Long[]::new);

        return chapterRepository.findChaptersAfterIds(editionIds, chapterIds, limit, total).stream()
                .map(row -> new ListedChapter(row.getEdition(), row.getId(), row.getAddress(), row.getTitle(),
                        row.getNumber(), row.getOrdinal(), row.getPublished(), row.getReported()))
                .toList();
    }

    private static EditionChapterProjection projectionOf(EditionChapterRepository.ChapterKey key) {
        return new EditionChapterProjection(key.getId(), key.getOrdinal(), key.getNumber(), key.getAddress());
    }

    private static @Nullable String plainOrNull(@Nullable BigDecimal number) {
        return number == null ? null : number.toPlainString();
    }

    private static @Nullable String textOrNull(@Nullable Instant instant) {
        return instant == null ? null : instant.toString();
    }

    /**
     * A chapter as SQL reads it from JSON: its number in plain decimal notation and its publication date in ISO 8601,
     * which keep their precision through JSON.
     */
    record ChapterRow(
            int ordinal, String title, @Nullable String number, String address, @Nullable String published,
            boolean late) {}

    /**
     * What an edition holds.
     *
     * @param chapters    how many chapters
     * @param lastOrdinal the highest ordinal among them, 0 when it holds none
     */
    public record EditionExtent(long chapters, int lastOrdinal) {}

    /**
     * A chapter of an edition as the app lists it, without its text.
     *
     * @param title       the name the source gives it, empty when it gave none
     * @param number      the number the source gives it, decimals included, null when it gave none
     * @param ordinal     its place in the edition, which the server gives
     * @param publishedAt when the source published it, null when it does not say
     * @param reportedAt  when a member first reported it
     */
    public record ListedChapter(long editionId, long id, String address, String title, @Nullable BigDecimal number,
            int ordinal, @Nullable Instant publishedAt, Instant reportedAt) {}
}
