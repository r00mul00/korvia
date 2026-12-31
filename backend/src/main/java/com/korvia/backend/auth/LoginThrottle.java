package com.korvia.backend.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginThrottle {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_CLIENT = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private static final int PRUNE_THRESHOLD = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle() {
        this(Clock.systemUTC());
    }

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    public void ensureNotBlocked(String clientAddress, String email) {
        Instant now = clock.instant();
        Duration retryAfter = retryAfter(accountKey(email), MAX_FAILURES_PER_ACCOUNT, now);
        Duration clientRetry = retryAfter(clientKey(clientAddress), MAX_FAILURES_PER_CLIENT, now);
        if (clientRetry.compareTo(retryAfter) > 0) {
            retryAfter = clientRetry;
        }
        if (!retryAfter.isZero()) {
            throw new TooManyLoginAttemptsException(retryAfter);
        }
    }

    public void recordFailure(String clientAddress, String email) {
        Instant now = clock.instant();
        increment(accountKey(email), now);
        increment(clientKey(clientAddress), now);
        if (windows.size() > PRUNE_THRESHOLD) {
            windows.values().removeIf(window -> window.isExpiredAt(now));
        }
    }

    public void recordSuccess(String email) {
        windows.remove(accountKey(email));
    }

    private void increment(String key, Instant now) {
        windows.compute(key, (k, current) -> {
            if (current == null || current.isExpiredAt(now)) {
                return new Window(1, now.plus(WINDOW));
            }
            return new Window(current.failures() + 1, current.resetsAt());
        });
    }

    private Duration retryAfter(String key, int maxFailures, Instant now) {
        Window window = windows.get(key);
        if (window == null || window.isExpiredAt(now) || window.failures() < maxFailures) {
            return Duration.ZERO;
        }
        return Duration.between(now, window.resetsAt());
    }

    private static String accountKey(String email) {
        return "account:" + email.trim().toLowerCase(Locale.ROOT);
    }

    private static String clientKey(String clientAddress) {
        return "client:" + (clientAddress == null ? "desconhecido" : clientAddress);
    }

    private record Window(int failures, Instant resetsAt) {

        boolean isExpiredAt(Instant now) {
            return !now.isBefore(resetsAt);
        }
    }
}
