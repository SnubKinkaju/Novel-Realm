package com.novelrealm.module.passage.annotation;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.platform.web.ApiException;

/**
 * The blocks of the current version of a chapter, against which the anchors are checked and the stored ones resolve.
 * An app that hashes its blocks writes the anchor of the text the member reads, which may be its site's rather than the
 * one the server holds: that anchor is the one kept, and the server's text only checks it. An older app sends only the
 * indexes it displays, in the server's text, whose anchors the server computes. A chapter the server holds no text of
 * takes the anchor and the excerpt the app sends as they are, and a stored anchor stands there where it was written.
 */
@Service
public class PassageAnchorService {

    private static final String ELLIPSIS = "…";

    private final ChapterCatalogService chapterCatalog;
    private final PassageHashValidator hashValidator;

    public PassageAnchorService(ChapterCatalogService chapterCatalog, PassageHashValidator hashValidator) {
        this.chapterCatalog = chapterCatalog;
        this.hashValidator = hashValidator;
    }

    /**
     * The anchors of the blocks of a chapter.
     *
     * @throws com.novelrealm.module.catalog.chapter.ChapterNotFoundException when the chapter does not exist
     */
    public ChapterAnchors anchorsOf(Long chapterId) {
        String content = chapterCatalog.requireContent(chapterId);

        return new ChapterAnchors(chapterId, ChapterCatalogService.splitBlocks(content), hashValidator);
    }

    /** Where a stored annotation stands in the current version of its chapter, empty when its block is gone. */
    public Optional<Integer> displayedIndexOf(PassageAnnotationEntity annotation) {
        int resolved = anchorsOf(annotation.getChapterId()).resolve(annotation);

        return resolved == ChapterAnchors.DEAD ? Optional.empty() : Optional.of(resolved);
    }

    /**
     * The start of a block, as a comment keeps it: the whole block when it is short enough, else its first characters
     * and an ellipsis, without cutting a character in two.
     */
    public static String excerptOf(String block) {
        String cleaned = block.strip();

        if (cleaned.length() <= PassageAnnotationEntity.MAX_EXCERPT_LENGTH) {
            return cleaned;
        }

        int end = PassageAnnotationEntity.MAX_EXCERPT_LENGTH - ELLIPSIS.length();

        if (Character.isHighSurrogate(cleaned.charAt(end - 1))) {
            end--;
        }

        return cleaned.substring(0, end) + ELLIPSIS;
    }

    /** The hash of a range of blocks, from the hashes of its blocks put end to end. */
    public static String rangeHash(List<String> hashes) {
        return ChapterCatalogService.hashBlock(String.join("", hashes));
    }

    /** The anchors of one chapter, for the time of one request. */
    public static final class ChapterAnchors {

        /** The resolved index of an anchor whose block is no longer in the chapter. */
        public static final int DEAD = -1;

        private final Long chapterId;
        private final List<String> blocks;
        private final List<String> hashes;
        private final PassageHashValidator hashValidator;
        private final Map<StoredAnchor, Integer> resolvedAnchors = new HashMap<>();

        private ChapterAnchors(Long chapterId, List<String> blocks, PassageHashValidator hashValidator) {
            this.chapterId = chapterId;
            this.blocks = List.copyOf(blocks);
            this.hashes = blocks.stream().map(ChapterCatalogService::hashBlock).toList();
            this.hashValidator = hashValidator;
        }

        /**
         * The anchor of the block the reader points at, with the hashes of its neighbours.
         *
         * @throws ApiException when the chapter has no such block: the app and the API split it
         *         differently, or it changed under the reader, and a message must not land on a random paragraph
         */
        public Anchor requireAnchor(int blockIndex) {
            if (!inChapter(blockIndex)) {
                throw new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
            }

            return anchorAt(blockIndex);
        }

        /**
         * The anchor of the block the app names: the one it sent, which names the text the member reads, else, from an
         * older app, the one the server's text gives at its index. {@link #compareWithText} checks what it sent.
         *
         * @throws ApiException when the app sent no hash of a block the server's text does not hold
         */
        public Anchor anchorFor(AnchorRequest request) {
            return request.sentAnchor(chapterId).orElseGet(() -> requireAnchor(request.blockIndex()));
        }

        /**
         * Compares an anchor the app wrote with the server's text, which the app may not have read: a difference is
         * reported, never refused.
         */
        public void compareWithText(Anchor written) {
            hashValidator.compare(this, written);
        }

        /** Compares a selection over several blocks the app wrote with the server's text, its last block too. */
        public void compareRangeWithText(
                Anchor first, int last, @Nullable String endTextHash, @Nullable String rangeHash) {
            hashValidator.compareRange(this, first, last, endTextHash, rangeHash);
        }

        /** Whether the server's text holds this anchor as written: its block at its index, between its neighbours. */
        public boolean holds(Anchor anchor) {
            return inChapter(anchor.blockIndex()) && anchorAt(anchor.blockIndex()).equals(anchor);
        }

        /**
         * Whether the server's text holds a selection as the app wrote it, from its {@code first} block to its
         * {@code last}: the anchor of the first, and the hashes the app sent of the last and of the range.
         */
        public boolean holdsRange(Anchor first, int last, @Nullable String endTextHash, @Nullable String rangeHash) {
            return holds(first)
                    && (endTextHash == null || endTextHash.equals(hashAt(last)))
                    && (rangeHash == null || rangeHash.equals(rangeHashOf(first.blockIndex(), last)));
        }

        /**
         * The excerpt a comment keeps of the block an anchor names: cut from the server's text when it holds the
         * anchor, an excerpt the app sent that differs being logged; else the one the app sent, cut from the text the
         * member read, or from the block the server's text holds elsewhere when the app sent none.
         */
        public @Nullable String excerptFor(Anchor written, @Nullable String sent) {
            if (holds(written)) {
                String excerpt = excerptAt(written.blockIndex());

                hashValidator.compareText(chapterId, written.blockIndex(), "excerpt", excerpt, sent);

                return excerpt;
            }

            if (sent != null && !sent.isBlank()) {
                return sent.strip();
            }

            int found = hasText() ? resolve(written.blockIndex(), written.textHash()) : DEAD;

            return found == DEAD ? null : excerptAt(found);
        }

        /** The blocks of the chapter, in order; none when the server holds no text of it. */
        public List<String> blocks() {
            return blocks;
        }

        /** Whether the server holds the text of the chapter, which a chapter read on its site lacks. */
        public boolean hasText() {
            return !blocks.isEmpty();
        }

        /**
         * Where a stored anchor stands today, or {@link #DEAD}. Resolving may scan the whole chapter, and many rows
         * share an anchor, so each anchor is resolved once. Without the text, an anchor stands where it was written.
         */
        public int resolve(int storedIndex, String storedHash) {
            if (!hasText()) {
                return storedIndex;
            }

            return resolvedAnchors.computeIfAbsent(
                    new StoredAnchor(storedIndex, storedHash),
                    anchor -> ChapterCatalogService.resolveBlock(blocks, storedIndex, storedHash).blockIndex());
        }

        /**
         * Where a stored annotation stands today, or {@link #DEAD}: a passage over several blocks is found whole, by
         * the hash of its range, nearest its stored index, and one of its blocks edited, it is gone.
         */
        public int resolve(PassageAnnotationEntity annotation) {
            QuoteSpan span = annotation.getQuoteSpan();

            if (span == null || !hasText()) {
                return resolve(annotation.getBlockIndex(), annotation.getTextHash());
            }

            int width = span.endBlockIndex() - annotation.getBlockIndex() + 1;

            return resolveRange(annotation.getBlockIndex(), annotation.getTextHash(), width, span.hash());
        }

        /** Whether a stored anchor resolves to this block, and not to an identical block elsewhere in the chapter. */
        public boolean resolvesTo(int storedIndex, String storedHash, int blockIndex) {
            return resolve(storedIndex, storedHash) == blockIndex;
        }

        /**
         * Whether a stored anchor names the block the app displays. When the server's text holds the displayed anchor,
         * the block the stored one resolves to on that text. Otherwise the app reads another text and names a passage
         * as it is stored, which it placed on its text itself: the anchors are then the same, index included, which
         * tells apart the lines of a run of identical ones.
         */
        public boolean standsOn(Anchor stored, Anchor displayed) {
            return holds(displayed)
                    ? resolvesTo(stored.blockIndex(), stored.textHash(), displayed.blockIndex())
                    : stored.equals(displayed);
        }

        /**
         * The anchor of the block a stored annotation stands on today, with its neighbours; empty when it is gone, and
         * without the text, which alone gives the neighbours.
         */
        public Optional<Anchor> currentAnchorOf(PassageAnnotationEntity annotation) {
            if (!hasText()) {
                return Optional.empty();
            }

            int resolved = resolve(annotation);

            return resolved == DEAD ? Optional.empty() : Optional.of(anchorAt(resolved));
        }

        /** The excerpt of the block at this index, which must be in the chapter. */
        public String excerptAt(int blockIndex) {
            return excerptOf(blocks.get(blockIndex));
        }

        private boolean inChapter(int blockIndex) {
            return blockIndex >= 0 && blockIndex < blocks.size();
        }

        private Anchor anchorAt(int blockIndex) {
            return new Anchor(chapterId, blockIndex, hashes.get(blockIndex), hashAt(blockIndex - 1),
                    hashAt(blockIndex + 1));
        }

        @Nullable String hashAt(int blockIndex) {
            return inChapter(blockIndex) ? hashes.get(blockIndex) : null;
        }

        @Nullable String rangeHashOf(int first, int last) {
            return inChapter(first) && inChapter(last) && first <= last
                    ? rangeHash(hashes.subList(first, last + 1))
                    : null;
        }

        /** The index of a passage of {@code width} blocks found whole nearest its stored index, or {@link #DEAD}. */
        int resolveRange(int storedIndex, String firstHash, int width, String rangeHash) {
            return IntStream.rangeClosed(0, hashes.size() - width)
                    .filter(index -> hashes.get(index).equals(firstHash))
                    .filter(index -> rangeHash(hashes.subList(index, index + width)).equals(rangeHash))
                    .boxed()
                    .min(Comparator.comparingLong(index -> Math.abs((long) index - storedIndex)))
                    .orElse(DEAD);
        }

        /** Whether a block of the chapter holds this text, wherever it stands. */
        boolean holdsHash(String hash) {
            return hashes.contains(hash);
        }

        private record StoredAnchor(int index, String hash) {
        }
    }
}
