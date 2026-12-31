package com.korvia.backend.auth;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de tentativas de login falhas (decisão D65).
 *
 * Conta falhas em duas chaves, dentro de uma janela fixa:
 * - por conta (e-mail): protege uma conta específica contra tentativas de senha;
 * - por cliente (endereço de origem): protege contra varredura de muitas contas a partir de um mesmo ponto.
 *
 * O contador fica em memória: some ao reiniciar a aplicação e não é compartilhado entre várias instâncias.
 * Para múltiplas instâncias, o contador precisaria ir para o banco ou para um cache compartilhado.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES_PER_ACCOUNT = 5;
    static final int MAX_FAILURES_PER_CLIENT = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);

    /** Acima deste número de chaves, as janelas já expiradas são descartadas, para limitar o uso de memória. */
    private static final int PRUNE_THRESHOLD = 10_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle() {
        this(Clock.systemUTC());
    }

    LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Lança TooManyLoginAttemptsException se a conta ou o cliente já atingiu o limite na janela atual. */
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

    /** Registra uma falha de login para a conta e para o cliente. */
    public void recordFailure(String clientAddress, String email) {
        Instant now = clock.instant();
        increment(accountKey(email), now);
        increment(clientKey(clientAddress), now);
        if (windows.size() > PRUNE_THRESHOLD) {
            windows.values().removeIf(window -> window.isExpiredAt(now));
        }
    }

    /** Login bem-sucedido zera o contador da conta. O contador do cliente segue a janela normal. */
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

    /** Tempo até a janela reabrir, ou zero se a chave não está bloqueada. */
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
