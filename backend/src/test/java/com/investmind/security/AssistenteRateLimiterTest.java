package com.investmind.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssistenteRateLimiterTest {

    @Test
    void deveIsolarLimitePorUsuario() {
        AssistenteRateLimiter limiter = new AssistenteRateLimiter(
                true,
                100,
                2,
                Duration.ofMinutes(10)
        );

        assertTrue(limiter.consumir(1L).allowed());
        assertTrue(limiter.consumir(1L).allowed());
        AssistenteRateLimiter.RateLimitDecision bloqueada =
                limiter.consumir(1L);
        assertFalse(bloqueada.allowed());
        assertEquals(0, bloqueada.remaining());

        AssistenteRateLimiter.RateLimitDecision outroUsuario =
                limiter.consumir(2L);
        assertTrue(outroUsuario.allowed());
        assertEquals(1, outroUsuario.remaining());
    }
}
