package com.novelrealm.module.passage.annotation;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.catalog.chapter.ChapterLookupService;
import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.platform.web.ApiException;

/**
 * The anchors of the passages. The server holds no text of a chapter: the app splits and hashes the text the member
 * reads, and names the block a reaction, a comment or a quote hangs on by its index, its hash and those of its
 * neighbours. The anchor is stored as the app wrote it, and stands where it was written: the app places it on its own
 * blocks.
 */
@Service
public class PassageAnchorService {

    private final ChapterLookupService chapters;

    public PassageAnchorService(ChapterLookupService chapters) {
        this.chapters = chapters;
    }

    /**
     * The anchor the app wrote on a block of a chapter.
     *
     * @throws ChapterNotFoundException when the chapter does not exist
     * @throws ApiException {@code PASSAGE_NOT_IN_CHAPTER} when the app sent no hash of the block
     */
    public Anchor requireAnchor(Long chapterId, AnchorRequest request) {
        requireChapter(chapterId);

        return request.anchorIn(chapterId);
    }

    /**
     * Requires the chapter to exist.
     *
     * @throws ChapterNotFoundException when the chapter does not exist
     */
    public void requireChapter(Long chapterId) {
        if (!chapters.exists(chapterId)) {
            throw new ChapterNotFoundException(chapterId);
        }
    }

    /** The excerpt a comment keeps of its block: the one the app sent, cut from the text the member read. */
    public static @Nullable String excerptOf(@Nullable String sent) {
        return sent == null || sent.isBlank() ? null : sent.strip();
    }
}
