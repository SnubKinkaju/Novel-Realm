package com.novelrealm.module.catalog.edition;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/**
 * The chapters of an edition as the reports of its sheet write them, and those an app does not hold yet. A report
 * carries no text: the server stores a reported chapter with an empty text, which the app reads from the source. A
 * chapter the report of one member alone vouches for reaches the other members once another member lists it.
 */
@Service
public class EditionChapterService {

    private final EditionChapterRepository chapterRepository;
    private final EditionRepository editionRepository;

    EditionChapterService(EditionChapterRepository chapterRepository, EditionRepository editionRepository) {
        this.chapterRepository = chapterRepository;
        this.editionRepository = editionRepository;
    }

    /** The chapters of an edition, without their text. */
    @Transactional(readOnly = true)
    public List<EditionChapterProjection> chaptersOf(Long editionId) {
        return chapterRepository.findKeys(editionId).stream().map(EditionChapterService::projectionOf).toList();
    }

    /**
     * Stores, without their text, chapters a member reported in an edition of a work.
     *
     * @param unconfirmedBy the member whose report alone vouches for them, null when the member needs no other
     * @return the chapters stored: a chapter whose address or ordinal a concurrent writer took first is left out
     */
    @Transactional
    public List<EditionChapterProjection> addReportedChapters(
            Long novelId, Long editionId, List<ReportedChapterRequest> chapters, @Nullable Long unconfirmedBy) {
        if (chapters.isEmpty()) {
            return List.of();
        }

        List<ChapterRow> rows = chapters.stream()
                .map(chapter -> new ChapterRow(chapter.chapterNumber(), chapter.title(),
                        plainOrNull(chapter.sourceNumber()), chapter.address(), textOrNull(chapter.publishedAt()),
                        chapter.listedLate()))
                .toList();
        List<EditionChapterRepository.ChapterKey> stored = chapterRepository.insert(
                novelId, editionId, JsonMapper.shared().writeValueAsString(rows), memberOrNone(unconfirmedBy));

        return stored.stream().map(EditionChapterService::projectionOf).toList();
    }

    @Transactional
    public void confirmReportedChapters(Long editionId, Collection<Long> chapterIds) {
        if (!chapterIds.isEmpty()) {
            chapterRepository.confirm(editionId, chapterIds.toArray(Long[]::new));
        }
    }

    /**
     * Writes again, as a member listed them, chapters that the report of another member alone vouched for.
     *
     * @param chapters      the chapter as listed, by the id of the stored chapter it revises
     * @param unconfirmedBy the member whose report alone vouches for them now, null when the member needs no other
     */
    @Transactional
    public void reviseReportedChapters(
            Long editionId, Map<Long, ReportedChapterRequest> chapters, @Nullable Long unconfirmedBy) {
        if (chapters.isEmpty()) {
            return;
        }

        List<RevisionRow> rows = chapters.entrySet().stream()
                .map(revision -> new RevisionRow(revision.getKey(), revision.getValue().title(),
                        plainOrNull(revision.getValue().sourceNumber()),
                        textOrNull(revision.getValue().publishedAt())))
                .toList();

        chapterRepository.revise(
                editionId, JsonMapper.shared().writeValueAsString(rows), memberOrNone(unconfirmedBy));
    }

    /**
     * Removes the chapters of an edition that the report of one member alone vouches for, as an administrator does with
     * the chapters a lying member made up; those that exist at the source come back with the next report.
     *
     * @return how many went
     */
    @Transactional
    public int removeUnconfirmedChapters(Long editionId) {
        return chapterRepository.deleteUnconfirmed(editionId);
    }

    /**
     * Gives the address a member reported to chapters of an edition stored without one, such as those of the
     * ingestion, and their publication date when they have none.
     *
     * @param chapters the reported chapter of each stored chapter, by the id of the stored one
     */
    @Transactional
    public void linkReportedChapters(Long editionId, Map<Long, ReportedChapterRequest> chapters) {
        if (chapters.isEmpty()) {
            return;
        }

        List<Map.Entry<Long, ReportedChapterRequest>> links = List.copyOf(chapters.entrySet());
        List<ReportedChapterRequest> reported = links.stream().map(Map.Entry::getValue).toList();

        chapterRepository.link(editionId,
                links.stream().map(Map.Entry::getKey).toArray(Long[]::new),
                reported.stream().map(ReportedChapterRequest::address).toArray(String[]::new),
                publicationsOf(reported));
    }

    /**
     * What the server holds of these editions past the chapters the app of a member holds of them: at most
     * {@code limit} chapters per edition, numbered after the last one the app holds, and what the source showed at the
     * last check. A chapter that the report of another member alone vouches for is not news for this one.
     *
     * @param heldUpTo the highest chapter number the app holds of each edition, by the id of the edition
     * @return the news of each edition that exists, in the order of {@code heldUpTo}
     */
    @Transactional(readOnly = true)
    public List<EditionNewsProjection> newsOf(Long memberId, Map<Long, Integer> heldUpTo, int limit) {
        if (heldUpTo.isEmpty()) {
            return List.of();
        }

        Map<Long, EditionEntity> editions = editionRepository.findAllById(heldUpTo.keySet()).stream()
                .collect(Collectors.toMap(EditionEntity::getId, Function.identity()));
        Map<Long, List<EditionNewsProjection.NewChapter>> chapters = chaptersAfter(memberId, heldUpTo, limit + 1);
        List<EditionNewsProjection> news = new ArrayList<>(editions.size());

        for (Long editionId : heldUpTo.keySet()) {
            EditionEntity edition = editions.get(editionId);

            if (edition != null) {
                news.add(newsOfEdition(edition, chapters.getOrDefault(editionId, List.of()), limit));
            }
        }

        return news;
    }

    /** The chapters of each edition after the number the app holds, at most {@code limit} each, by edition. */
    private Map<Long, List<EditionNewsProjection.NewChapter>> chaptersAfter(
            Long memberId, Map<Long, Integer> heldUpTo, int limit) {
        Long[] editionIds = heldUpTo.keySet().toArray(Long[]::new);
        Integer[] chapterNumbers = heldUpTo.values().toArray(Integer[]::new);

        return chapterRepository.findChaptersAfter(memberId, editionIds, chapterNumbers, limit).stream()
                .collect(Collectors.groupingBy(EditionChapterRepository.NewChapterRow::getEdition,
                        Collectors.mapping(EditionChapterService::newChapterOf, Collectors.toList())));
    }

    /** The news of an edition, its chapters cut to {@code limit} when the query read one more to tell. */
    private static EditionNewsProjection newsOfEdition(
            EditionEntity edition, List<EditionNewsProjection.NewChapter> chapters, int limit) {
        boolean truncated = chapters.size() > limit;

        return new EditionNewsProjection(edition.getId(), edition.getFreshness(), edition.getLastCheckedAt(),
                truncated ? List.copyOf(chapters.subList(0, limit)) : chapters, truncated);
    }

    private static EditionNewsProjection.NewChapter newChapterOf(EditionChapterRepository.NewChapterRow row) {
        return new EditionNewsProjection.NewChapter(row.getId(), row.getOrdinal(), row.getNumber(), row.getTitle(),
                row.getAddress(), row.getPublished());
    }

    private static EditionChapterProjection projectionOf(EditionChapterRepository.ChapterKey key) {
        return new EditionChapterProjection(key.getId(), key.getOrdinal(), key.getTitle(), key.getNumber(),
                key.getAddress(), key.getUnconfirmedBy(), Boolean.TRUE.equals(key.getListedLate()));
    }

    private static long memberOrNone(@Nullable Long memberId) {
        return memberId == null ? EditionChapterRepository.NO_MEMBER : memberId;
    }

    private static @Nullable String plainOrNull(@Nullable BigDecimal number) {
        return number == null ? null : number.toPlainString();
    }

    private static @Nullable String textOrNull(@Nullable Instant instant) {
        return instant == null ? null : instant.toString();
    }

    /** The publication dates in ISO 8601, which SQL reads, null where the source gave none. */
    private static @Nullable String[] publicationsOf(List<ReportedChapterRequest> chapters) {
        @Nullable String[] publications = new String[chapters.size()];

        for (int index = 0; index < publications.length; index++) {
            publications[index] = textOrNull(chapters.get(index).publishedAt());
        }

        return publications;
    }

    /**
     * A chapter as SQL reads it from JSON: its number in plain decimal notation and its publication date in ISO 8601,
     * which keep their precision through JSON.
     */
    record ChapterRow(
            int ordinal, String title, @Nullable String number, String address, @Nullable String published,
            boolean late) {}

    /** A chapter as a report revises it, read by SQL from JSON as {@link ChapterRow} is. */
    record RevisionRow(long id, String title, @Nullable String number, @Nullable String published) {}
}
