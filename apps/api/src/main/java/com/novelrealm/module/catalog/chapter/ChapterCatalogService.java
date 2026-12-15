package com.novelrealm.module.catalog.chapter;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.hibernate.exception.ConstraintViolationException;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

/**
 * The chapters as readers and the other modules see them, the text of a chapter apart from its summary, being large;
 * and the blocks of a chapter that a passage anchor stands on.
 *
 * <p>A block is a non-blank line of the content, stripped of its surrounding spaces. The mobile app applies the same
 * rule ({@code ReaderScreen.ChapterBody}): both must stay identical, otherwise a block index does not name the same
 * text on both sides, so a change of the rule is made here and there in the same change.
 *
 * <p>The hash of a block is computed on the text with its runs of spaces collapsed, so that a reformatting of the
 * source does not kill the anchors. It keeps {@value #BLOCK_HASH_LENGTH} hexadecimal characters: 64 bits tell apart
 * the few hundred blocks of a chapter and stay short to store.
 */
@Service
public class ChapterCatalogService {

    static final int BLOCK_HASH_LENGTH = 16;

    /** The width of the title column, in characters. */
    static final int TITLE_MAX_LENGTH = 255;

    /** A number taken twice in an edition breaks its key. */
    private static final String CHAPTER_NUMBER_CONSTRAINT = "chapters_edition_chapter_uq";

    private static final Logger log = LoggerFactory.getLogger(ChapterCatalogService.class);

    /**
     * How far from the stored index a block is looked for before the whole chapter: a chapter ingested again usually
     * gains or loses a few blocks.
     */
    private static final int NEIGHBOUR_RADIUS = 5;

    private static final String LINE_BREAK = "\n";
    private static final String SPACES = "\\s+";
    private static final String SINGLE_SPACE = " ";
    private static final String HASH_ALGORITHM = "SHA-256";

    private final ChapterRepository chapterRepository;
    private final ChapterIndexService chapterIndex;
    private final EditionService editions;
    private final WorkMergeLogService mergeLog;
    private final ApplicationEventPublisher events;

    ChapterCatalogService(ChapterRepository chapterRepository, ChapterIndexService chapterIndex,
            EditionService editions, WorkMergeLogService mergeLog, ApplicationEventPublisher events) {
        this.chapterRepository = chapterRepository;
        this.chapterIndex = chapterIndex;
        this.editions = editions;
        this.mergeLog = mergeLog;
        this.events = events;
    }

    /**
     * The chapter of this id.
     *
     * @throws ChapterNotFoundException when the chapter does not exist
     */
    @Transactional(readOnly = true)
    public ChapterResponse requireChapter(Long chapterId) {
        return chapterRepository.findSummaryById(chapterId).orElseThrow(() -> new ChapterNotFoundException(chapterId));
    }

    /**
     * The text of the chapter of this id.
     *
     * @throws ChapterNotFoundException when the chapter does not exist
     */
    @Transactional(readOnly = true)
    public String requireContent(Long chapterId) {
        return requireEntity(chapterId).getContent();
    }

    /** Whether the chapter exists, without loading it: its text can be large. */
    @Transactional(readOnly = true)
    public boolean exists(Long chapterId) {
        return chapterRepository.existsById(chapterId);
    }

    /** The chapters that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, ChapterResponse> chaptersByIds(Collection<Long> chapterIds) {
        if (chapterIds.isEmpty()) {
            return Map.of();
        }

        return chapterRepository.findSummariesByIdIn(chapterIds).stream()
                .collect(Collectors.toUnmodifiableMap(ChapterResponse::id, Function.identity()));
    }

    /** The texts of the chapters that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, String> contentsByIds(Collection<Long> chapterIds) {
        return chapterRepository.findContentByIdIn(chapterIds).stream()
                .collect(Collectors.toUnmodifiableMap(
                        ChapterRepository.ContentProjection::getId,
                        ChapterRepository.ContentProjection::getContent));
    }

    /** The chapters of every edition of a work in reading order, from the memory of {@link ChapterIndexService}. */
    @Transactional(readOnly = true)
    public List<ChapterResponse> chaptersOfNovel(Long novelId) {
        return chapterIndex.of(novelId).chapters();
    }

    /** The chapters of an edition in reading order; an unknown edition throws {@code EditionNotFoundException}. */
    @Transactional(readOnly = true)
    public List<ChapterResponse> chaptersOfEdition(Long editionId) {
        return indexOfEdition(editionId).chapters();
    }

    /**
     * The chapters of the default edition of a work, with the tag the clients revalidate the list by. An id a merge
     * absorbed answers the work that holds its editions now.
     */
    @Transactional(readOnly = true)
    ChapterIndexService.ChapterIndex indexOf(Long novelId) {
        ChapterIndexService.ChapterIndex index = chapterIndex.of(novelId);
        Long workId = index.chapters().isEmpty() ? mergeLog.currentWorkOf(novelId) : novelId;
        ChapterIndexService.ChapterIndex ofWork = workId.equals(novelId) ? index : chapterIndex.of(workId);

        return ofWork.ofDefaultEdition(() -> editions.defaultEditionOf(workId));
    }

    /** The chapters of an edition, as {@link #indexOf}; an unknown edition throws {@code EditionNotFoundException}. */
    @Transactional(readOnly = true)
    ChapterIndexService.ChapterIndex indexOfEdition(Long editionId) {
        return chapterIndex.of(editions.requireEdition(editionId).novelId()).ofEdition(editionId);
    }

    /** The caller's batch transaction needs these chapters to remain in the novel until the write completes. */
    @Transactional
    public List<Long> lockIdsInNovel(long novelId, Collection<Long> ids) {
        return chapterRepository.lockIdsInNovel(novelId, ids.toArray(Long[]::new));
    }

    /** The numbers of the chapters stored in an edition: those of two editions of a work overlap. */
    @Transactional(readOnly = true)
    public Set<Integer> chapterNumbers(Long editionId) {
        return Set.copyOf(chapterRepository.findChapterNumbersByEditionId(editionId));
    }

    /** The highest chapter number stored in an edition, 0 when it has none. */
    @Transactional(readOnly = true)
    public int highestChapterNumber(Long editionId) {
        return chapterRepository.findMaxChapterNumber(editionId);
    }

    @Transactional(readOnly = true)
    public boolean hasChapter(Long editionId, int chapterNumber) {
        return chapterRepository.existsByEditionIdAndChapterNumber(editionId, chapterNumber);
    }

    /**
     * Whether members' reports stored chapters in the edition, which they number in the order of the site: a report
     * stores a chapter without its text, the ingestion never stores one so.
     */
    @Transactional(readOnly = true)
    public boolean holdsReportedChapters(Long editionId) {
        return chapterRepository.holdsTextless(editionId);
    }

    /** The chapters of the absorbed work follow its editions to the kept work, in the transaction of the merge. */
    @Transactional
    public void moveToWork(Long absorbedNovelId, Long keptNovelId) {
        chapterRepository.moveToWork(absorbedNovelId, keptNovelId);
    }

    /**
     * Stores a chapter in an edition of its novel, without a transaction: the save commits on its own, and the unique
     * constraint of a chapter that a concurrent run stored first surfaces from it, where it can be caught, rather than
     * from the commit of an enclosing transaction. An import cut short so keeps the chapters it stored. A title longer
     * than its column is cut.
     *
     * @return false when another run stored the same chapter first
     * @throws DataIntegrityViolationException when the chapter breaks another rule of the table, such as a source
     *     number out of range or a NUL character in the text
     */
    public boolean addChapter(Long editionId, ChapterImportRequest imported) {
        ChapterEntity chapter = new ChapterEntity(editionId, imported, fittedTitle(imported.title()));

        try {
            chapterRepository.save(chapter);
            chapterIndex.forget(imported.novelId());

            return true;
        } catch (DataIntegrityViolationException ex) {
            if (!storedMeanwhile(ex)) {
                throw ex;
            }

            log.debug("Chapter {} of novel {} already stored by a concurrent run, skipped.", imported.chapterNumber(),
                    imported.novelId());
            return false;
        }
    }

    private static String fittedTitle(String title) {
        if (title.codePointCount(0, title.length()) <= TITLE_MAX_LENGTH) {
            return title;
        }

        return title.substring(0, title.offsetByCodePoints(0, TITLE_MAX_LENGTH)).strip();
    }

    /** Whether the violation is the one of a chapter number already taken, and no other. */
    private static boolean storedMeanwhile(DataIntegrityViolationException violation) {
        for (Throwable cause = violation; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException constraint) {
                String name = constraint.getConstraintName();

                return name != null && CHAPTER_NUMBER_CONSTRAINT.equals(name.toLowerCase(Locale.ROOT));
            }
        }

        return false;
    }

    /**
     * Tells the other modules, in one event, of the chapters a run of the ingestion stored in an edition. An edition
     * that holds no chapter but these was imported for the first time, and nothing is told.
     *
     * @param chapterNumbers the numbers of the chapters the run stored
     */
    @Transactional
    public void announceAdded(Long editionId, Collection<Integer> chapterNumbers) {
        if (chapterNumbers.isEmpty() || chapterRepository.countByEditionId(editionId) <= chapterNumbers.size()) {
            return;
        }

        int firstNumber = Collections.min(chapterNumbers);
        chapterRepository.findSummaryByEditionIdAndChapterNumber(editionId, firstNumber)
                .ifPresent(first -> events.publishEvent(
                        new ChaptersAddedEvent(first.novelId(), editionId, first.id(), chapterNumbers.size())));
    }

    /** The blocks of a chapter, in order. */
    public static List<String> splitBlocks(@Nullable String content) {
        List<String> blocks = new ArrayList<>();

        if (content == null) {
            return blocks;
        }

        for (String line : content.split(LINE_BREAK, -1)) {
            String trimmed = line.strip();

            if (!trimmed.isEmpty()) {
                blocks.add(trimmed);
            }
        }

        return blocks;
    }

    /** The hash of a block, blind to changes of spacing. */
    public static String hashBlock(String block) {
        String normalized = block == null ? "" : block.strip().replaceAll(SPACES, SINGLE_SPACE);

        try {
            byte[] digest = MessageDigest.getInstance(HASH_ALGORITHM)
                    .digest(normalized.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, BLOCK_HASH_LENGTH);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /**
     * Where the block an anchor names sits in the current version of the chapter: at its stored index, else among its
     * neighbours, else anywhere. When the hash matches nowhere the anchor is dead: losing the passage is better than
     * pointing at a text that is not the original.
     */
    public static BlockResolution resolveBlock(List<String> blocks, int storedIndex, @Nullable String storedHash) {
        if (storedHash == null || blocks.isEmpty()) {
            return BlockResolution.dead();
        }

        OptionalInt found = findNear(blocks, storedIndex, storedHash);

        if (found.isEmpty()) {
            found = IntStream.range(0, blocks.size()).filter(index -> matches(blocks, index, storedHash)).findFirst();
        }

        return found.isPresent() ? new BlockResolution(true, found.getAsInt()) : BlockResolution.dead();
    }

    /** The stored index first, then the neighbours one step further each time, the earlier one first. */
    private static OptionalInt findNear(List<String> blocks, int storedIndex, String storedHash) {
        if (matches(blocks, storedIndex, storedHash)) {
            return OptionalInt.of(storedIndex);
        }

        for (int radius = 1; radius <= NEIGHBOUR_RADIUS; radius++) {
            if (matches(blocks, storedIndex - radius, storedHash)) {
                return OptionalInt.of(storedIndex - radius);
            }

            if (matches(blocks, storedIndex + radius, storedHash)) {
                return OptionalInt.of(storedIndex + radius);
            }
        }

        return OptionalInt.empty();
    }

    private static boolean matches(List<String> blocks, int index, String storedHash) {
        return index >= 0 && index < blocks.size() && hashBlock(blocks.get(index)).equals(storedHash);
    }

    /** @throws ChapterNotFoundException when the chapter does not exist */
    @Transactional(readOnly = true)
    ChapterDetailResponse requireDetail(Long chapterId) {
        return ChapterDetailResponse.from(requireEntity(chapterId));
    }

    private ChapterEntity requireEntity(Long chapterId) {
        return chapterRepository.findById(chapterId).orElseThrow(() -> new ChapterNotFoundException(chapterId));
    }

    /** Whether the block of an anchor was found, and at which index. */
    public record BlockResolution(boolean alive, int blockIndex) {

        private static final int NO_INDEX = -1;

        public static BlockResolution dead() {
            return new BlockResolution(false, NO_INDEX);
        }
    }
}
