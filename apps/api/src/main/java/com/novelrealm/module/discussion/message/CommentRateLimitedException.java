package com.novelrealm.module.discussion.message;

/** A user posting again before the minimal interval between two messages. Answers 429. */
public class CommentRateLimitedException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CommentRateLimitedException(long seconds) {
        super("Doucement — attends " + seconds + " secondes avant de publier à nouveau");
    }
}
