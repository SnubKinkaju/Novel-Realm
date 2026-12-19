package com.novelrealm.module.passage.authored;

import java.util.List;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

/** The comments a reader wrote on passages, for the page that gathers everything the reader wrote. */
@Service
public class AuthoredPassageCommentService {

    private final PassageAnnotationRepository annotationRepository;

    AuthoredPassageCommentService(PassageAnnotationRepository annotationRepository) {
        this.annotationRepository = annotationRepository;
    }

    /** The latest {@code limit} comments of the user, the newest first. */
    @Transactional(readOnly = true)
    public List<AuthoredPassageCommentProjection> latest(Long userId, int limit) {
        return annotationRepository
                .findByUserIdAndKindAndDeletedAtIsNullOrderByCreatedAtDesc(
                        userId, PassageAnnotationKind.COMMENT, PageRequest.of(0, limit))
                .stream()
                .map(AuthoredPassageCommentService::toProjection)
                .toList();
    }

    @Transactional(readOnly = true)
    public long count(Long userId) {
        return annotationRepository.countByUserIdAndKindAndDeletedAtIsNull(userId, PassageAnnotationKind.COMMENT);
    }

    private static AuthoredPassageCommentProjection toProjection(PassageAnnotationEntity comment) {
        Anchor anchor = comment.anchor();

        return new AuthoredPassageCommentProjection(
                comment.getId(),
                comment.getBody(),
                comment.getGifUrl(),
                comment.getGifPreviewUrl(),
                comment.isSpoiler(),
                !comment.isRoot(),
                comment.getChapterId(),
                anchor.blockIndex(),
                anchor.textHash(),
                anchor.prevHash(),
                anchor.nextHash(),
                comment.getExcerpt(),
                comment.getCreatedAt());
    }
}
