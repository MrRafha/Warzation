package com.warzation.application.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Trava o login de um e-mail depois de {@link #MAX_FAILURES} senhas erradas em
 * {@link #WINDOW}. Fica em memória: reiniciar o servidor zera as contagens.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private record Failures(int count, Instant since) {
    }

    private final Map<String, Failures> byEmail = new ConcurrentHashMap<>();
    private final Clock clock;

    public LoginThrottle(Clock clock) {
        this.clock = clock;
    }

    /** Recusa a tentativa se o e-mail está travado. */
    public void check(String email) {
        Failures failures = current(email);
        if (failures != null && failures.count() >= MAX_FAILURES) {
            long left = Duration.between(clock.instant(), failures.since().plus(WINDOW)).toSeconds();
            throw new TooManyAttemptsException(
                    "Muitas tentativas erradas. Tente de novo em " + Math.max(1, (left + 59) / 60) + " min.",
                    Math.max(1, left));
        }
    }

    public void failed(String email) {
        Instant now = clock.instant();
        byEmail.compute(email, (key, old) -> old == null || expired(old, now)
                ? new Failures(1, now)
                : new Failures(old.count() + 1, old.since()));
        if (byEmail.size() > 10_000) {
            byEmail.entrySet().removeIf(entry -> expired(entry.getValue(), now));
        }
    }

    public void succeeded(String email) {
        byEmail.remove(email);
    }

    private Failures current(String email) {
        Failures failures = byEmail.get(email);
        if (failures != null && expired(failures, clock.instant())) {
            byEmail.remove(email, failures);
            return null;
        }
        return failures;
    }

    private static boolean expired(Failures failures, Instant now) {
        return !now.isBefore(failures.since().plus(WINDOW));
    }
}
