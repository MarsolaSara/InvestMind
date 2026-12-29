package com.investmind.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Component
public class AssistenteRateLimiter {

    private final boolean enabled;
    private final int maxRequests;
    private final Duration window;
    private final Cache<Long, RateWindow> windows;

    public AssistenteRateLimiter(
            @Value("${app.ai.rate-limit.enabled:true}") boolean enabled,
            @Value("${app.ai.rate-limit.cache-size:10000}") long cacheSize,
            @Value("${app.ai.rate-limit.max-requests:10}") int maxRequests,
            @Value("${app.ai.rate-limit.window:3600s}") Duration window
    ) {
        if (cacheSize <= 0 || maxRequests <= 0 || window == null
                || window.isZero() || window.isNegative()) {
            throw new IllegalStateException(
                    "A configuração de limite do assistente é inválida"
            );
        }
        this.enabled = enabled;
        this.maxRequests = maxRequests;
        this.window = window;
        this.windows = Caffeine.newBuilder()
                .maximumSize(cacheSize)
                .expireAfterAccess(window.plusMinutes(1))
                .build();
    }

    public RateLimitDecision consumir(Long usuarioId) {
        if (!enabled) {
            return new RateLimitDecision(true, maxRequests, maxRequests, 0);
        }

        long now = System.nanoTime();
        RateWindow rateWindow = windows.get(
                usuarioId,
                ignored -> new RateWindow(now, window)
        );
        return rateWindow.consume(maxRequests, window, now);
    }

    public int getMaxRequests() {
        return maxRequests;
    }

    public long getWindowSeconds() {
        return window.toSeconds();
    }

    public record RateLimitDecision(
            boolean allowed,
            int limit,
            int remaining,
            long secondsUntilReset
    ) {
    }

    private static final class RateWindow {

        private long resetAtNanos;
        private int requests;

        private RateWindow(long now, Duration duration) {
            resetAtNanos = now + duration.toNanos();
        }

        private synchronized RateLimitDecision consume(
                int maxRequests,
                Duration duration,
                long now
        ) {
            if (now >= resetAtNanos) {
                requests = 0;
                resetAtNanos = now + duration.toNanos();
            }

            boolean allowed = requests < maxRequests;
            if (allowed) {
                requests++;
            }
            long remainingNanos = Math.max(0, resetAtNanos - now);
            long resetSeconds = Math.max(
                    1,
                    TimeUnit.NANOSECONDS.toSeconds(remainingNanos - 1) + 1
            );
            return new RateLimitDecision(
                    allowed,
                    maxRequests,
                    Math.max(0, maxRequests - requests),
                    resetSeconds
            );
        }
    }
}
