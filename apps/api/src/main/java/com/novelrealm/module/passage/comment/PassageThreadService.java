package com.novelrealm.module.passage.comment;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

/** The thread of a passage, loaded only when a reader opens it: most blocks with activity are never unfolded. */
@Service
class PassageThreadService {

    private final PassageAnnotationRepository annotationRepository;
    private final PassageAnchorService anchorService;
    private final UserDirectoryService userDirectory;
    private final PassageCommentResponseService responses;

    PassageThreadService(
            PassageAnnotationRepository annotationRepository,
            PassageAnchorService anchorService,
            UserDirectoryService userDirectory,
            PassageCommentResponseService responses) {
        this.annotationRepository = annotationRepository;
        this.anchorService = anchorService;
        this.userDirectory = userDirectory;
        this.responses = responses;
    }

    /**
     * The thread of the block the reader displays. It is looked up by the hash of the text, then the comments of an
     * identical block elsewhere in the chapter are set aside, so that their threads do not mix.
     */
    @Transactional(readOnly = true)
    List<PassageCommentResponse> thread(String email, Long chapterId, int blockIndex) {
        Long readerId = userDirectory.requireIdByEmail(email);

        return responses.threads(commentsOf(chapterId, blockIndex), readerId);
    }

    @Transactional(readOnly = true)
    List<PassageAnnotationEntity> commentsOf(Long chapterId, int blockIndex) {
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        String textHash = anchors.requireAnchor(blockIndex).textHash();

        return annotationRepository.findThread(chapterId, textHash).stream()
                .filter(comment -> anchors.resolvesTo(comment.getBlockIndex(), comment.getTextHash(), blockIndex))
                .toList();
    }
}
