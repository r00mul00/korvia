package com.korvia.backend.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Regras do limite de tentativas de login (D65), com relógio controlado. */
class LoginThrottleTest {

    private static final String IP = "10.0.0.1";
    private static final String EMAIL = "ana@korvia.test";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-31T10:00:00Z"));
    private final LoginThrottle throttle = new LoginThrottle(clock);

    @Test
    void allowsAttemptsBelowTheAccountLimit() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT - 1; i++) {
            throttle.recordFailure(IP, EMAIL);
        }
        assertThatCode(() -> throttle.ensureNotBlocked(IP, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void blocksAccountAfterTooManyFailuresAndInformsRetryAfter() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT; i++) {
            throttle.recordFailure(IP, EMAIL);
        }
        clock.advance(Duration.ofMinutes(1));

        assertThatThrownBy(() -> throttle.ensureNotBlocked(IP, EMAIL))
                .isInstanceOf(TooManyLoginAttemptsException.class)
                .satisfies(ex -> assertThat(((TooManyLoginAttemptsException) ex).retryAfterSeconds())
                        .isEqualTo(Duration.ofMinutes(14).getSeconds()));
    }

    @Test
    void accountLimitIsCaseInsensitiveAndTrimmed() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT; i++) {
            throttle.recordFailure(IP, "  ANA@korvia.test ");
        }
        assertThatThrownBy(() -> throttle.ensureNotBlocked("10.0.0.2", EMAIL))
                .isInstanceOf(TooManyLoginAttemptsException.class);
    }

    @Test
    void successfulLoginClearsAccountCounter() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT - 1; i++) {
            throttle.recordFailure(IP, EMAIL);
        }
        throttle.recordSuccess(EMAIL);
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT - 1; i++) {
            throttle.recordFailure(IP, EMAIL);
        }
        assertThatCode(() -> throttle.ensureNotBlocked(IP, EMAIL)).doesNotThrowAnyException();
    }

    @Test
    void clientLimitBlocksManyAccountsFromSameAddress() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_CLIENT; i++) {
            throttle.recordFailure(IP, "conta" + i + "@korvia.test");
        }
        assertThatThrownBy(() -> throttle.ensureNotBlocked(IP, "outra@korvia.test"))
                .isInstanceOf(TooManyLoginAttemptsException.class);
        assertThatCode(() -> throttle.ensureNotBlocked("10.0.0.9", "outra@korvia.test"))
                .doesNotThrowAnyException();
    }

    @Test
    void windowReopensAfterItExpires() {
        for (int i = 0; i < LoginThrottle.MAX_FAILURES_PER_ACCOUNT; i++) {
            throttle.recordFailure(IP, EMAIL);
        }
        clock.advance(LoginThrottle.WINDOW);
        assertThatCode(() -> throttle.ensureNotBlocked(IP, EMAIL)).doesNotThrowAnyException();
    }

    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }
    }
}
