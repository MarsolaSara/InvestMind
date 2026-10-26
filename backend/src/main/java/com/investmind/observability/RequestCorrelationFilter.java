package com.investmind.observability;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestCorrelationFilter extends OncePerRequestFilter {

    public static final String REQUEST_ID_HEADER = "X-Request-ID";
    private static final String REQUEST_ID_MDC = "requestId";
    private static final Pattern REQUEST_ID_VALIDO = Pattern.compile(
            "[A-Za-z0-9._-]{1,100}"
    );
    private static final Logger LOGGER = LoggerFactory.getLogger(
            RequestCorrelationFilter.class
    );

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String requestId = obterRequestId(request);
        long inicio = System.nanoTime();
        MDC.put(REQUEST_ID_MDC, requestId);
        response.setHeader(REQUEST_ID_HEADER, requestId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            long duracaoMs = TimeUnit.NANOSECONDS.toMillis(
                    System.nanoTime() - inicio
            );
            int status = response.getStatus();
            Level nivel = status >= 500
                    ? Level.ERROR
                    : status >= 400 ? Level.WARN : Level.INFO;

            LOGGER.atLevel(nivel)
                    .addKeyValue("event", "http_request_completed")
                    .addKeyValue("http.method", request.getMethod())
                    .addKeyValue("url.path", request.getRequestURI())
                    .addKeyValue("http.status_code", status)
                    .addKeyValue("duration_ms", duracaoMs)
                    .log("Requisição HTTP concluída");
            MDC.remove(REQUEST_ID_MDC);
        }
    }

    private String obterRequestId(HttpServletRequest request) {
        String recebido = request.getHeader(REQUEST_ID_HEADER);
        if (recebido != null
                && REQUEST_ID_VALIDO.matcher(recebido).matches()) {
            return recebido;
        }
        return UUID.randomUUID().toString();
    }
}
