package br.com.bymed.logistica.auth;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Implementa as regras de negócio relacionadas a `LoginAttempt`.
 */
@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_SECONDS = 900L;
    private static final int MAX_TRACKED_KEYS = 10_000;
    private final ConcurrentHashMap<String, AttemptWindow> attempts = new ConcurrentHashMap<>();

    public void checkAllowed(String email, String remoteAddr) {
        String key = buildKey(email, remoteAddr);
        AttemptWindow window = attempts.get(key);
        if (window == null) return;
        long now = Instant.now().getEpochSecond();
        if (now - window.firstAttemptEpoch > WINDOW_SECONDS) {
            attempts.remove(key);
            return;
        }
        if (window.count >= MAX_ATTEMPTS) {
            throw new ResponseStatusException(
                HttpStatus.TOO_MANY_REQUESTS,
                "Muitas tentativas de login falharam. Aguarde alguns minutos e tente novamente."
            );
        }
    }

    public void recordFailure(String email, String remoteAddr) {
        long now = Instant.now().getEpochSecond();
        if (attempts.size() >= MAX_TRACKED_KEYS) {
            attempts.entrySet().removeIf(e -> now - e.getValue().firstAttemptEpoch > WINDOW_SECONDS);
        }
        String key = buildKey(email, remoteAddr);
        attempts.compute(key, (k, existing) -> {
            if (existing == null || now - existing.firstAttemptEpoch > WINDOW_SECONDS) {
                return new AttemptWindow(1, now);
            }
            return new AttemptWindow(existing.count + 1, existing.firstAttemptEpoch);
        });
    }

    public void recordSuccess(String email, String remoteAddr) {
        attempts.remove(buildKey(email, remoteAddr));
    }

    private String buildKey(String email, String remoteAddr) {
        String cleanEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        String cleanIp = remoteAddr == null ? "unknown" : remoteAddr.trim();
        return cleanEmail + "|" + cleanIp;
    }

    /**
     * Transporta os dados de `AttemptWindow` como um valor imutável.
     */
    private record AttemptWindow(int count, long firstAttemptEpoch) {}
}
