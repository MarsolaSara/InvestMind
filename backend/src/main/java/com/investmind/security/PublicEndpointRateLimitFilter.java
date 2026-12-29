package com.investmind.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;

public class PublicEndpointRateLimitFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(
            PublicEndpointRateLimitFilter.class
    );
    private static final String LIMIT_HEADER = "RateLimit-Limit";
    private static final String REMAINING_HEADER = "RateLimit-Remaining";
    private static final String RESET_HEADER = "RateLimit-Reset";
    private static final String RETRY_AFTER_HEADER = "Retry-After";

    private final PublicEndpointRateLimiter rateLimiter;

    public PublicEndpointRateLimitFilter(
            PublicEndpointRateLimiter rateLimiter
    ) {
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Optional<PublicEndpointRateLimiter.RateLimitDecision> result =
                rateLimiter.consume(request);
        if (result.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        PublicEndpointRateLimiter.RateLimitDecision decision = result.get();
        response.setHeader(LIMIT_HEADER, Integer.toString(decision.limit()));
        response.setHeader(
                REMAINING_HEADER,
                Integer.toString(decision.remaining())
        );
        response.setHeader(
                RESET_HEADER,
                Long.toString(decision.secondsUntilReset())
        );

        if (decision.allowed()) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setHeader(
                RETRY_AFTER_HEADER,
                Long.toString(decision.secondsUntilReset())
        );
        response.setHeader("Cache-Control", "no-store");
        LOGGER.atWarn()
                .addKeyValue("event", "public_endpoint_rate_limited")
                .addKeyValue("rate_limit.policy", decision.policy())
                .addKeyValue("url.path", request.getRequestURI())
                .log("Requisição pública limitada");
        SecurityErrorWriter.escrever(
                response,
                HttpStatus.TOO_MANY_REQUESTS,
                "Limite de requisições excedido",
                "Aguarde antes de tentar novamente"
        );
    }
}
