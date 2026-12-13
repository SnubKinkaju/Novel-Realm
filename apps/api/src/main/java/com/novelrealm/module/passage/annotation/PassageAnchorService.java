package com.novelrealm.module.passage.annotation;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

/**
 * The blocks of the current version of a chapter, against which the stored anchors resolve. The client only knows the
 * indexes it displays: they are checked here, and the anchors written at other versions are moved onto them.
 */
@Service
public class PassageAnchorService {

    private final ChapterCatalogService chapterCatalog;

    public PassageAnchorService(ChapterCatalogService chapterCatalog) {
        this.chapterCatalog = chapterCatalog;
    }

    /**
     * The anchors of the blocks of a chapter.
     *
     * @throws com.novelrealm.module.catalog.chapter.ChapterNotFoundException when the chapter does not exist
     */
    public ChapterAnchors anchorsOf(Long chapterId) {
        String content = chapterCatalog.requireContent(chapterId);

        return new ChapterAnchors(chapterId, ChapterCatalogService.splitBlocks(content));
    }

    /** Where a stored annotation stands in the current version of its chapter, empty when its block is gone. */
    public Optional<Integer> displayedIndexOf(PassageAnnotationEntity annotation) {
        int resolved = anchorsOf(annotation.getChapterId())
                .resolve(annotation.getBlockIndex(), annotation.getTextHash());

        return resolved == ChapterAnchors.DEAD ? Optional.empty() : Optional.of(resolved);
    }

    /** The anchors of one chapter, for the time of one request. */
    public static final class ChapterAnchors {

        /** The resolved index of an anchor whose block is no longer in the chapter. */
        public static final int DEAD = -1;

        private final Long chapterId;
        private final List<String> blocks;
        private final Map<Anchor, Integer> resolvedAnchors = new HashMap<>();

        private ChapterAnchors(Long chapterId, List<String> blocks) {
            this.chapterId = chapterId;
            this.blocks = blocks;
        }

        /**
         * The anchor of the block the reader points at.
         *
         * @throws ApiException when the chapter has no such block: the app and the API split it
         *         differently, or it changed under the reader, and a message must not land on a random paragraph
         */
        public Anchor requireAnchor(int blockIndex) {
            if (blockIndex < 0 || blockIndex >= blocks.size()) {
                throw new ApiException(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
            }

            return new Anchor(chapterId, blockIndex, ChapterCatalogService.hashBlock(blocks.get(blockIndex)));
        }

        /**
         * Where a stored anchor stands today, or {@link #DEAD}. Resolving may scan the whole chapter, and many rows
         * share an anchor, so each anchor is resolved once.
         */
        public int resolve(int storedIndex, String storedHash) {
            return resolvedAnchors.computeIfAbsent(
                    new Anchor(chapterId, storedIndex, storedHash),
                    anchor -> ChapterCatalogService.resolveBlock(blocks, storedIndex, storedHash).blockIndex());
        }

        /** Whether a stored anchor resolves to this block, and not to an identical block elsewhere in the chapter. */
        public boolean resolvesTo(int storedIndex, String storedHash, int blockIndex) {
            return resolve(storedIndex, storedHash) == blockIndex;
        }
    }
}
