package com.novelrealm.module.discussion.comment;

/** The message exists, but another user wrote it: unlike a missing message, the answer is forbidden. */
public class CommentNotOwnedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CommentNotOwnedException() {
        super("Vous ne pouvez modifier que vos propres commentaires");
    }
}
