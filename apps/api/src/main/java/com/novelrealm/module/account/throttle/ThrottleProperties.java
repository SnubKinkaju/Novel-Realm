package com.novelrealm.module.account.throttle;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The limits of {@link AttemptThrottleService}, {@code app.auth.throttle}: how many attempts each key may make within
 * its window. The tests and the load test sign in many times from one address and raise them.
 */
@ConfigurationProperties(prefix = "app.auth.throttle")
record ThrottleProperties(
        Limit loginFailuresPerEmail,
        Limit loginAttemptsPerAddress,
        Limit registrationsPerAddress,
        Limit passwordFailuresPerAccount,
        Limit welcomeMails,
        Limit sheetReportsPerMember,
        Limit sheetCreationsPerMember,
        Limit sheetChaptersPerMember,
        Limit chapterListsPerMember
) {

    /** For {@code sheetChaptersPerMember}, the attempts are the chapters the reports add. */
    record Limit(int attempts, Duration window) {}
}
