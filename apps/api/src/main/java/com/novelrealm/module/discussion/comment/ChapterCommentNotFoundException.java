package com.novelrealm.module.discussion.comment;

/** The message under a chapter does not exist, or was deleted. */
public class ChapterCommentNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ChapterCommentNotFoundException(Long commentId) {
        super("Commentaire introuvable (id " + commentId + ")");
    }
}
