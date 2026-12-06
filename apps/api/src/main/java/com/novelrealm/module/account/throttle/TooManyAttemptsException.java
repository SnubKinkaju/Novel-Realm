package com.novelrealm.module.account.throttle;

import java.time.Duration;

/** An attempt over its limit: {@link #retryAfter()} is when its window closes and the attempts are counted again. */
public class TooManyAttemptsException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final long SECONDS_PER_MINUTE = 60;

    private final Duration retryAfter;

    public TooManyAttemptsException(Duration retryAfter) {
        super(message(retryAfter));
        this.retryAfter = retryAfter;
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    /** The minutes are rounded up, so that a member who waits as long as told is let in. */
    private static String message(Duration retryAfter) {
        long minutes = Math.max(1, (retryAfter.toSeconds() + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE);

        return "Trop de tentatives. Réessayez dans " + minutes + (minutes == 1 ? " minute." : " minutes.");
    }
}
