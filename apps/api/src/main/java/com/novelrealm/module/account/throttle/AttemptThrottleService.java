package com.novelrealm.module.account.throttle;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.http.HttpServletRequest;

import com.novelrealm.module.account.throttle.ThrottleProperties.Limit;

/**
 * Bounds the password guesses, the accounts one client creates, the sheets one member reports with the works and the
 * chapters those reports add, and the chapter lists one member reads: a fixed window per key, opened by its first
 * attempt, counted in memory. The counters belong to the single API container and start again when it restarts.
 *
 * <p>The address of a client is the {@value #CLIENT_ADDRESS_HEADER} header that Cloudflare writes over whatever the
 * client sent. {@code getRemoteAddr()} cannot be trusted behind it: the {@code framework} strategy of
 * {@code server.request.header.forwarded.strategy} makes it the leftmost {@code X-Forwarded-For}, which the client
 * writes. It is the fallback only for a call that bypasses Cloudflare, such as one on the server or in development.
 */
public class AttemptThrottleService {

    static final String CLIENT_ADDRESS_HEADER = "CF-Connecting-IP";

    private static final Duration SWEEP_INTERVAL = Duration.ofMinutes(1);
    private static final String EVERY_ACCOUNT = "*";

    private final ThrottleProperties limits;
    private final Clock clock;
    private final Map<Key, Window> windows = new ConcurrentHashMap<>();
    private final AtomicReference<Instant> lastSweep;

    AttemptThrottleService(ThrottleProperties limits, Clock clock) {
        this.limits = limits;
        this.clock = clock;
        this.lastSweep = new AtomicReference<>(clock.instant());
    }

    /**
     * Counts a sign-in of this client and of this email, unknown emails included, so that the answer tells nobody
     * whether the address has an account. The attempt of the email is counted before its password is checked, and a
     * success clears it: concurrent guesses would all pass a limit that only failures already checked had counted.
     *
     * @throws TooManyAttemptsException when the client or the email is over its limit
     */
    public void requireLoginAllowed(HttpServletRequest request, String email) {
        countWithinLimit(Kind.LOGIN_ADDRESS, clientAddress(request));
        countWithinLimit(Kind.LOGIN_EMAIL, email);
    }

    public void loginSucceeded(String email) {
        windows.remove(new Key(Kind.LOGIN_EMAIL, email));
    }

    /**
     * Counts an account creation of this client before it runs.
     *
     * @throws TooManyAttemptsException when this client created too many accounts in the window
     */
    public void requireRegistrationAllowed(HttpServletRequest request) {
        countWithinLimit(Kind.REGISTRATION_ADDRESS, clientAddress(request));
    }

    /**
     * Counts a check of the current password of this account before it runs, as for a sign-in, and a success clears
     * it.
     *
     * @throws TooManyAttemptsException when the current password of this account was mistyped too often
     */
    public void requirePasswordCheckAllowed(long accountId) {
        countWithinLimit(Kind.PASSWORD_ACCOUNT, String.valueOf(accountId));
    }

    public void passwordCheckSucceeded(long accountId) {
        windows.remove(new Key(Kind.PASSWORD_ACCOUNT, String.valueOf(accountId)));
    }

    /**
     * Counts a report of a sheet by this member before it runs. The library update of an app reports each novel it
     * checks, most of them adding nothing, so the limit stands well above a library; the reports that create a work
     * have their own, {@link #requireSheetCreationAllowed}.
     *
     * @throws TooManyAttemptsException when this member reported too many sheets in the window
     */
    public void requireSheetReportAllowed(long memberId) {
        countWithinLimit(Kind.SHEET_REPORT_MEMBER, String.valueOf(memberId));
    }

    /**
     * Counts a work that a report of this member creates, before it is created: a work is visible to every member, and
     * a member opens a bounded number of novels nobody reported within the window.
     *
     * @throws TooManyAttemptsException when this member created too many works in the window
     */
    public void requireSheetCreationAllowed(long memberId) {
        countWithinLimit(Kind.SHEET_CREATION_MEMBER, String.valueOf(memberId));
    }

    /**
     * Counts the chapters a report of this member adds, before they are stored: what a report costs is the chapters it
     * stores, up to thousands, where a library update adds a few to each novel.
     *
     * @throws TooManyAttemptsException when this member added too many chapters in the window
     */
    public void requireSheetChaptersAllowed(long memberId, int chapters) {
        countWithinLimit(Kind.SHEET_CHAPTERS_MEMBER, String.valueOf(memberId), chapters);
    }

    /**
     * Counts a read of the chapter lists of editions by this member: a library update asks once for every novel it
     * follows, and a novel page once when it opens or is refreshed.
     *
     * @throws TooManyAttemptsException when this member read too many lists in the window
     */
    public void requireChapterListAllowed(long memberId) {
        countWithinLimit(Kind.CHAPTER_LIST_MEMBER, String.valueOf(memberId));
    }

    /**
     * Counts a welcome mail against the cap of every account together, which keeps the mailbox of the project from
     * being suspended for sending in bulk.
     */
    public boolean welcomeMailAllowed() {
        return count(Kind.WELCOME_MAIL, EVERY_ACCOUNT).attempts() <= limit(Kind.WELCOME_MAIL).attempts();
    }

    private void countWithinLimit(Kind kind, String subject) {
        countWithinLimit(kind, subject, 1);
    }

    private void countWithinLimit(Kind kind, String subject, int attempts) {
        Window window = count(kind, subject, attempts);
        Limit limit = limit(kind);

        if (window.attempts() > limit.attempts()) {
            throw new TooManyAttemptsException(window.remaining(limit, clock.instant()));
        }
    }

    private Window count(Kind kind, String subject) {
        return count(kind, subject, 1);
    }

    private Window count(Kind kind, String subject, int attempts) {
        Instant now = clock.instant();
        Limit limit = limit(kind);
        sweepIfDue(now);

        return windows.compute(new Key(kind, subject), (key, window) ->
                window != null && window.isOpen(limit, now) ? window.plus(attempts) : new Window(now, attempts));
    }

    /** Drops the closed windows now and then, so that the keys an attacker invents do not pile up. */
    private void sweepIfDue(Instant now) {
        Instant last = lastSweep.get();

        if (now.isBefore(last.plus(SWEEP_INTERVAL)) || !lastSweep.compareAndSet(last, now)) {
            return;
        }

        windows.entrySet().removeIf(entry -> !entry.getValue().isOpen(limit(entry.getKey().kind()), now));
    }

    private Limit limit(Kind kind) {
        return switch (kind) {
            case LOGIN_EMAIL -> limits.loginFailuresPerEmail();
            case LOGIN_ADDRESS -> limits.loginAttemptsPerAddress();
            case REGISTRATION_ADDRESS -> limits.registrationsPerAddress();
            case PASSWORD_ACCOUNT -> limits.passwordFailuresPerAccount();
            case WELCOME_MAIL -> limits.welcomeMails();
            case SHEET_REPORT_MEMBER -> limits.sheetReportsPerMember();
            case SHEET_CREATION_MEMBER -> limits.sheetCreationsPerMember();
            case SHEET_CHAPTERS_MEMBER -> limits.sheetChaptersPerMember();
            case CHAPTER_LIST_MEMBER -> limits.chapterListsPerMember();
        };
    }

    private static String clientAddress(HttpServletRequest request) {
        String cloudflare = request.getHeader(CLIENT_ADDRESS_HEADER);

        return cloudflare == null || cloudflare.isBlank() ? request.getRemoteAddr() : cloudflare.strip();
    }

    private enum Kind {
        LOGIN_EMAIL, LOGIN_ADDRESS, REGISTRATION_ADDRESS, PASSWORD_ACCOUNT, WELCOME_MAIL, SHEET_REPORT_MEMBER,
        SHEET_CREATION_MEMBER, SHEET_CHAPTERS_MEMBER, CHAPTER_LIST_MEMBER
    }

    private record Key(Kind kind, String subject) {}

    private record Window(Instant start, int attempts) {

        boolean isOpen(Limit limit, Instant now) {
            return now.isBefore(start.plus(limit.window()));
        }

        Window plus(int more) {
            return new Window(start, attempts + more);
        }

        /** Rounded up to the second, the unit of {@code Retry-After}. */
        Duration remaining(Limit limit, Instant now) {
            Duration left = Duration.between(now, start.plus(limit.window()));

            return Duration.ofSeconds(Math.max(1, left.toSeconds() + (left.toNanosPart() > 0 ? 1 : 0)));
        }
    }
}
