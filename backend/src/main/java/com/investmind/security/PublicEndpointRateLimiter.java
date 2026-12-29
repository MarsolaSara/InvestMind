package com.investmind.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Component
public class PublicEndpointRateLimiter {

    private static final Pattern MATRIX_PARAMETERS = Pattern.compile(";[^/]*");

    private final boolean enabled;
    private final Map<RequestKey, RatePolicy> policies;
    private final Cache<String, RateWindow> windows;

    public PublicEndpointRateLimiter(
            @Value("${app.security.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.security.rate-limit.cache-size:20000}") long cacheSize,
            @Value("${app.security.rate-limit.login.max-requests:10}") int loginMaxRequests,
            @Value("${app.security.rate-limit.login.window:60s}") Duration loginWindow,
            @Value("${app.security.rate-limit.verification.max-requests:15}") int verificationMaxRequests,
            @Value("${app.security.rate-limit.verification.window:300s}") Duration verificationWindow,
            @Value("${app.security.rate-limit.email.max-requests:5}") int emailMaxRequests,
            @Value("${app.security.rate-limit.email.window:600s}") Duration emailWindow,
            @Value("${app.security.rate-limit.registration.max-requests:5}") int registrationMaxRequests,
            @Value("${app.security.rate-limit.registration.window:3600s}") Duration registrationWindow
    ) {
        this.enabled = enabled;
        if (cacheSize <= 0) {
            throw new IllegalStateException(
                    "RATE_LIMIT_CACHE_SIZE deve ser positivo"
            );
        }

        RatePolicy login = policy(
                "login",
                loginMaxRequests,
                loginWindow
        );
        RatePolicy verification = policy(
                "verification",
                verificationMaxRequests,
                verificationWindow
        );
        RatePolicy email = policy(
                "email",
                emailMaxRequests,
                emailWindow
        );
        RatePolicy registration = policy(
                "registration",
                registrationMaxRequests,
                registrationWindow
        );

        this.policies = Map.ofEntries(
                route("/api/auth/login", login),
                route("/api/auth/2fa/verificar", verification),
                route("/api/auth/confirmar-email", verification),
                route(
                        "/api/auth/senha/recuperacao/redefinir",
                        verification
                ),
                route("/api/auth/reenviar-codigo", email),
                route("/api/auth/2fa/reenviar", email),
                route(
                        "/api/auth/senha/recuperacao/solicitar",
                        email
                ),
                route("/api/usuarios", registration)
        );

        Duration longestWindow = policies.values()
                .stream()
                .map(RatePolicy::window)
                .max(Duration::compareTo)
                .orElse(Duration.ofHours(1));
        this.windows = Caffeine.newBuilder()
                .maximumSize(cacheSize)
                .expireAfterAccess(longestWindow.plusMinutes(1))
                .build();
    }

    public Optional<RateLimitDecision> consume(HttpServletRequest request) {
        if (!enabled) {
            return Optional.empty();
        }

        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String path = requestUri.startsWith(contextPath)
                ? requestUri.substring(contextPath.length())
                : requestUri;
        path = MATRIX_PARAMETERS.matcher(path).replaceAll("");
        RatePolicy policy = policies.get(
                new RequestKey(request.getMethod(), path)
        );
        if (policy == null) {
            return Optional.empty();
        }

        String clientAddress = normalizeClientAddress(request.getRemoteAddr());
        String key = policy.name() + ':' + clientAddress;
        long now = System.nanoTime();
        RateWindow window = windows.get(
                key,
                ignored -> new RateWindow(now, policy.window())
        );

        return Optional.of(window.consume(policy, now));
    }

    private Map.Entry<RequestKey, RatePolicy> route(
            String path,
            RatePolicy policy
    ) {
        return Map.entry(
                new RequestKey(HttpMethod.POST.name(), path),
                policy
        );
    }

    private RatePolicy policy(
            String name,
            int maxRequests,
            Duration window
    ) {
        if (maxRequests <= 0 || window == null || window.isNegative()
                || window.isZero()) {
            throw new IllegalStateException(
                    "A política de rate limiting " + name + " é inválida"
            );
        }
        return new RatePolicy(name, maxRequests, window);
    }

    private String normalizeClientAddress(String address) {
        if (address == null || address.isBlank()) {
            return "unknown";
        }
        String normalized = address.trim();
        return normalized.length() <= 100
                ? normalized
                : normalized.substring(0, 100);
    }

    public record RateLimitDecision(
            boolean allowed,
            String policy,
            int limit,
            int remaining,
            long secondsUntilReset
    ) {
    }

    private record RequestKey(String method, String path) {
    }

    private record RatePolicy(
            String name,
            int maxRequests,
            Duration window
    ) {
    }

    private static final class RateWindow {

        private long resetAtNanos;
        private int requests;

        private RateWindow(long now, Duration duration) {
            this.resetAtNanos = now + duration.toNanos();
        }

        private synchronized RateLimitDecision consume(
                RatePolicy policy,
                long now
        ) {
            if (now >= resetAtNanos) {
                requests = 0;
                resetAtNanos = now + policy.window().toNanos();
            }

            boolean allowed = requests < policy.maxRequests();
            if (allowed) {
                requests++;
            }

            long remainingNanos = Math.max(0, resetAtNanos - now);
            long secondsUntilReset = Math.max(
                    1,
                    TimeUnit.NANOSECONDS.toSeconds(remainingNanos - 1) + 1
            );
            return new RateLimitDecision(
                    allowed,
                    policy.name(),
                    policy.maxRequests(),
                    Math.max(0, policy.maxRequests() - requests),
                    secondsUntilReset
            );
        }
    }
}
