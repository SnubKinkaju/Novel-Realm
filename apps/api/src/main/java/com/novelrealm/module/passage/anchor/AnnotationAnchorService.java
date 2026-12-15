package com.novelrealm.module.passage.anchor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

/**
 * The stored anchor of an annotation, read without the text of its chapter. A comment or a reaction shows to every
 * reader but those its author, or the author of the thread it answers, is hidden from; a quote shows to its reader
 * only, its publication having an anchor of its own. Past the spoiler gate of the database, {@code spoiler_open}, the
 * anchor waits for the reader to reveal it, as the anchors of a post or a direct message do.
 */
@Service
class AnnotationAnchorService {

    private final PassageAnnotationRepository annotationRepository;
    private final UserDirectoryService userDirectory;
    private final ChapterCatalogService chapterCatalog;

    AnnotationAnchorService(
            PassageAnnotationRepository annotationRepository,
            UserDirectoryService userDirectory,
            ChapterCatalogService chapterCatalog) {
        this.annotationRepository = annotationRepository;
        this.userDirectory = userDirectory;
        this.chapterCatalog = chapterCatalog;
    }

    /**
     * The anchor of the annotation.
     *
     * @throws ApiException {@code ANNOTATION_NOT_FOUND} when the reader may not see it, and
     *         {@code ANNOTATION_SPOILER_HIDDEN} when the spoiler gate keeps it closed and the reader did not reveal it
     */
    @Transactional(readOnly = true)
    AnnotationAnchorResponse anchor(String email, Long annotationId, boolean reveal) {
        Long viewerId = userDirectory.requireIdByEmail(email);
        PassageAnnotationEntity annotation = annotationRepository.findById(annotationId)
                .filter(found -> visible(found, viewerId))
                .orElseThrow(() -> new ApiException(PassageErrorKind.ANNOTATION_NOT_FOUND));

        if (!reveal && !annotationRepository.isSpoilerOpen(annotationId, viewerId)) {
            throw new ApiException(PassageErrorKind.ANNOTATION_SPOILER_HIDDEN);
        }

        long novelId = chapterCatalog.requireChapter(annotation.getChapterId()).novelId();

        return AnnotationAnchorResponse.of(annotation, novelId);
    }

    private boolean visible(PassageAnnotationEntity annotation, Long viewerId) {
        return switch (annotation.getKind()) {
            case COMMENT, REACTION -> {
                HiddenMembersProjection hidden = userDirectory.hiddenFrom(viewerId);

                yield !hidden.hides(annotation.getUserId()) && !hidden.hides(annotation.getThreadRoot().getUserId());
            }
            case QUOTE, HIGHLIGHT -> annotation.getUserId().equals(viewerId);
        };
    }
}
