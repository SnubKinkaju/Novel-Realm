package com.novelrealm.module.account.throttle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.novelrealm.module.account.throttle.ThrottleProperties.Limit;

class AttemptThrottleServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final long ACCOUNT = 7L;
    private static final long MEMBER_ID = 21L;

    private final SteppedClock clock = new SteppedClock();
    private final AttemptThrottleService throttle = new AttemptThrottleService(new ThrottleProperties(
            new Limit(3, Duration.ofMinutes(15)),
            new Limit(5, Duration.ofMinutes(1)),
            new Limit(2, Duration.ofHours(1)),
            new Limit(3, Duration.ofMinutes(15)),
            new Limit(2, Duration.ofHours(1)),
            new Limit(2, Duration.ofHours(1)),
            new Limit(1, Duration.ofHours(1)),
            new Limit(100, Duration.ofHours(1)),
            new Limit(2, Duration.ofHours(1))), clock);

    @Test
    void aMemberReportsSheetsUpToTheLimitWithinTheHourThenAgainOnceItCloses() {
        throttle.requireSheetReportAllowed(MEMBER_ID);
        throttle.requireSheetReportAllowed(MEMBER_ID);

        assertThatThrownBy(() -> throttle.requireSheetReportAllowed(MEMBER_ID))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThatCode(() -> throttle.requireSheetReportAllowed(MEMBER_ID + 1)).doesNotThrowAnyException();

        clock.advance(Duration.ofHours(1));

        assertThatCode(() -> throttle.requireSheetReportAllowed(MEMBER_ID)).doesNotThrowAnyException();
    }

    @Test
    void aMemberCreatesWorksUpToTheirOwnLimitWhichTheReportsLeave() {
        throttle.requireSheetReportAllowed(MEMBER_ID);
        throttle.requireSheetCreationAllowed(MEMBER_ID);

        assertThatThrownBy(() -> throttle.requireSheetCreationAllowed(MEMBER_ID))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThatCode(() -> throttle.requireSheetReportAllowed(MEMBER_ID)).doesNotThrowAnyException();
    }

    @Test
    void aMemberAddsChaptersUpToTheLimitWithinTheHourCountedByTheirNumber() {
        throttle.requireSheetChaptersAllowed(MEMBER_ID, 60);
        throttle.requireSheetChaptersAllowed(MEMBER_ID, 40);

        assertThatThrownBy(() -> throttle.requireSheetChaptersAllowed(MEMBER_ID, 1))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThatCode(() -> throttle.requireSheetChaptersAllowed(MEMBER_ID + 1, 100)).doesNotThrowAnyException();

        clock.advance(Duration.ofHours(1));

        assertThatCode(() -> throttle.requireSheetChaptersAllowed(MEMBER_ID, 100)).doesNotThrowAnyException();
    }

    @Test
    void aMemberReadsChapterListsUpToTheLimitWithinTheHourThenAgainOnceItCloses() {
        throttle.requireChapterListAllowed(MEMBER_ID);
        throttle.requireChapterListAllowed(MEMBER_ID);

        assertThatThrownBy(() -> throttle.requireChapterListAllowed(MEMBER_ID))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThatCode(() -> throttle.requireChapterListAllowed(MEMBER_ID + 1)).doesNotThrowAnyException();

        clock.advance(Duration.ofHours(1));

        assertThatCode(() -> throttle.requireChapterListAllowed(MEMBER_ID)).doesNotThrowAnyException();
    }

    @Test
    void anEmailIsRefusedOnceItsFailuresReachTheLimitUntilItsWindowCloses() {
        failLogins(EMAIL, 3);
        clock.advance(Duration.ofMinutes(5));

        assertThatThrownBy(() -> throttle.requireLoginAllowed(client("203.0.113.9"), EMAIL))
                .isInstanceOfSatisfying(TooManyAttemptsException.class, refused -> {
                    assertThat(refused.retryAfter()).isEqualTo(Duration.ofMinutes(10));
                    assertThat(refused.code().name()).isEqualTo("TOO_MANY_ATTEMPTS");
                    assertThat(refused.args()).extractingByKey("minutes").isEqualTo(10L);
                });

        clock.advance(Duration.ofMinutes(10));

        assertThatCode(() -> throttle.requireLoginAllowed(client("203.0.113.9"), EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void anUnknownEmailIsLimitedLikeAKnownOneSoThatTheAnswerTellsNothing() {
        failLogins("nobody@example.com", 3);

        assertThatThrownBy(() -> throttle.requireLoginAllowed(client("203.0.113.9"), "nobody@example.com"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void anAttemptOfAnEmailCountsBeforeItsPasswordIsCheckedSoThatConcurrentGuessesCannotAllPass() {
        failLogins(EMAIL, 3);

        assertThatThrownBy(() -> throttle.requireLoginAllowed(client("198.51.100.200"), EMAIL))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void aSuccessfulSignInClearsTheFailuresOfItsEmail() {
        failLogins(EMAIL, 2);
        throttle.loginSucceeded(EMAIL);
        failLogins(EMAIL, 2);

        assertThatCode(() -> throttle.requireLoginAllowed(client("203.0.113.9"), EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void aClientIsRefusedPastItsSignInsOfTheMinuteWhateverEmailsItTries() {
        for (int attempt = 0; attempt < 5; attempt++) {
            throttle.requireLoginAllowed(client("203.0.113.9"), "member" + attempt + "@example.com");
        }

        assertThatThrownBy(() -> throttle.requireLoginAllowed(client("203.0.113.9"), "other@example.com"))
                .isInstanceOfSatisfying(TooManyAttemptsException.class,
                        refused -> assertThat(refused.code().name()).isEqualTo("TOO_MANY_ATTEMPTS"));
        assertThatCode(() -> throttle.requireLoginAllowed(client("198.51.100.4"), "other@example.com"))
                .doesNotThrowAnyException();
    }

    @Test
    void theAddressCloudflareWritesKeysTheClientWhateverForwardedAddressItForges() {
        for (int attempt = 0; attempt < 5; attempt++) {
            MockHttpServletRequest forged = client("203.0.113.9");
            forged.setRemoteAddr("10.0.0." + attempt);
            throttle.requireLoginAllowed(forged, "member" + attempt + "@example.com");
        }

        MockHttpServletRequest forged = client("203.0.113.9");
        forged.setRemoteAddr("6.6.6.6");

        assertThatThrownBy(() -> throttle.requireLoginAllowed(forged, "other@example.com"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void withoutCloudflareTheSocketAddressKeysTheClient() {
        MockHttpServletRequest direct = new MockHttpServletRequest();
        direct.setRemoteAddr("192.168.1.20");

        for (int attempt = 0; attempt < 5; attempt++) {
            throttle.requireLoginAllowed(direct, "member" + attempt + "@example.com");
        }

        assertThatThrownBy(() -> throttle.requireLoginAllowed(direct, "other@example.com"))
                .isInstanceOf(TooManyAttemptsException.class);
    }

    @Test
    void aClientCreatesALimitedNumberOfAccountsAnHour() {
        throttle.requireRegistrationAllowed(client("203.0.113.9"));
        throttle.requireRegistrationAllowed(client("203.0.113.9"));

        assertThatThrownBy(() -> throttle.requireRegistrationAllowed(client("203.0.113.9")))
                .isInstanceOfSatisfying(TooManyAttemptsException.class,
                        refused -> assertThat(refused.retryAfter()).isEqualTo(Duration.ofHours(1)));

        clock.advance(Duration.ofHours(1));

        assertThatCode(() -> throttle.requireRegistrationAllowed(client("203.0.113.9"))).doesNotThrowAnyException();
    }

    @Test
    void theCurrentPasswordOfAnAccountIsRefusedAfterTooManyChecksWithoutSuccessAndASuccessClearsThem() {
        throttle.requirePasswordCheckAllowed(ACCOUNT);
        throttle.requirePasswordCheckAllowed(ACCOUNT);
        throttle.passwordCheckSucceeded(ACCOUNT);
        throttle.requirePasswordCheckAllowed(ACCOUNT);
        throttle.requirePasswordCheckAllowed(ACCOUNT);

        assertThatCode(() -> throttle.requirePasswordCheckAllowed(ACCOUNT)).doesNotThrowAnyException();
        assertThatThrownBy(() -> throttle.requirePasswordCheckAllowed(ACCOUNT))
                .isInstanceOf(TooManyAttemptsException.class);
        assertThatCode(() -> throttle.requirePasswordCheckAllowed(ACCOUNT + 1)).doesNotThrowAnyException();
    }

    @Test
    void theWelcomeMailsStopAtTheirCapUntilTheWindowCloses() {
        assertThat(throttle.welcomeMailAllowed()).isTrue();
        assertThat(throttle.welcomeMailAllowed()).isTrue();
        assertThat(throttle.welcomeMailAllowed()).isFalse();

        clock.advance(Duration.ofHours(1));

        assertThat(throttle.welcomeMailAllowed()).isTrue();
    }

    @Test
    void theDelayIsRoundedUpToTheSecond() {
        throttle.requireRegistrationAllowed(client("203.0.113.9"));
        throttle.requireRegistrationAllowed(client("203.0.113.9"));
        clock.advance(Duration.ofMinutes(59).plusSeconds(58).plusMillis(500));

        assertThatThrownBy(() -> throttle.requireRegistrationAllowed(client("203.0.113.9")))
                .isInstanceOfSatisfying(TooManyAttemptsException.class, refused -> {
                    assertThat(refused.retryAfter()).isEqualTo(Duration.ofSeconds(2));
                    assertThat(refused.code().name()).isEqualTo("TOO_MANY_ATTEMPTS");
                });
    }

    /** Attempts that no success follows, each from an address of its own so that only the email is limited. */
    private void failLogins(String email, int failures) {
        for (int failure = 0; failure < failures; failure++) {
            throttle.requireLoginAllowed(client("198.51.100." + failure), email);
        }
    }

    private static MockHttpServletRequest client(String cloudflareAddress) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(AttemptThrottleService.CLIENT_ADDRESS_HEADER, cloudflareAddress);

        return request;
    }

    private static final class SteppedClock extends Clock {

        private Instant now = Instant.parse("2026-12-06T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}
