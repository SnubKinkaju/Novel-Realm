package com.novelrealm.module.passage.comment;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.passage.annotation.AnchorRequest;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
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
     * The thread of the block the reader displays. The comments, reactions and votes of the members hidden from the
     * reader are left out.
     */
    @Transactional(readOnly = true)
    List<PassageCommentResponse> thread(String email, Long chapterId, AnchorRequest passage) {
        Long readerId = userDirectory.requireIdByEmail(email);
        HiddenMembersProjection hidden = userDirectory.hiddenFrom(readerId);

        return responses.threads(commentsOf(chapterId, passage, hidden), readerId, hidden);
    }

    /**
     * The comments of a passage, oldest first. An app that names the passage by its hash names it as stored: the index
     * it was written at and its neighbours, a neighbour it leaves out being one the block does not have, at an end of
     * the chapter. It gets the comments written there with that hash and those neighbours, without the text being read,
     * which tells apart identical blocks, even a run of identical lines whose neighbours are identical too. A comment
     * that knows no neighbour, written before the anchors kept them, needs the index alone. An app that names the block
     * by its index only gets the comments that resolve to it on the current text, those of an identical block elsewhere
     * in the chapter set aside.
     */
    @Transactional(readOnly = true)
    List<PassageAnnotationEntity> commentsOf(Long chapterId, AnchorRequest passage, HiddenMembersProjection hidden) {
        String textHash = passage.textHash();

        if (textHash != null) {
            return annotationRepository.findThread(chapterId, textHash, hidden.asParameter()).stream()
                    .filter(comment -> comment.getBlockIndex() == passage.blockIndex())
                    .filter(comment -> neighboursMatch(comment.anchor(), passage))
                    .toList();
        }

        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        String displayedHash = anchors.requireAnchor(passage.blockIndex()).textHash();

        return annotationRepository.findThread(chapterId, displayedHash, hidden.asParameter()).stream()
                .filter(comment -> anchors.resolvesTo(
                        comment.getBlockIndex(), comment.getTextHash(), passage.blockIndex()))
                .toList();
    }

    private static boolean neighboursMatch(Anchor stored, AnchorRequest named) {
        boolean writtenBefore = stored.prevHash() == null && stored.nextHash() == null;

        return writtenBefore || (Objects.equals(stored.prevHash(), named.prevHash())
                && Objects.equals(stored.nextHash(), named.nextHash()));
    }
}
