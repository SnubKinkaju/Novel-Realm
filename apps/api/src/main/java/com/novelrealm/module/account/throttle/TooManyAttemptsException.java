package com.novelrealm.module.account.throttle;

import java.time.Duration;

import com.novelrealm.module.account.failure.AccountErrorKind;

/** An attempt over its limit: {@link #retryAfter()} is when its window closes and the attempts are counted again. */
public class TooManyAttemptsException extends com.novelrealm.platform.web.ApiException {

    private static final long serialVersionUID = 1L;
    private static final long SECONDS_PER_MINUTE = 60;

    private final Duration retryAfter;

    public TooManyAttemptsException(Duration retryAfter) {
        super(com.novelrealm.module.account.failure.AccountErrorKind.TOO_MANY_ATTEMPTS,
                java.util.Map.of("minutes", minutes(retryAfter)));
        this.retryAfter = retryAfter;
        getHeaders().set(org.springframework.http.HttpHeaders.RETRY_AFTER,
                String.valueOf(retryAfter.toSeconds()));
    }

    public Duration retryAfter() {
        return retryAfter;
    }

    /** The minutes are rounded up, so that a member who waits as long as told is let in. */
    private static long minutes(Duration retryAfter) {
        return Math.max(1, (retryAfter.toSeconds() + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE);
    }
}
