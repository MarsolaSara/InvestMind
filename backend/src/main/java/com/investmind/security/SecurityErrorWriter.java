package com.investmind.security;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

final class SecurityErrorWriter {

    private SecurityErrorWriter() {
    }

    static void escrever(
            HttpServletResponse response,
            HttpStatus status,
            String erro,
            String mensagem
    ) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write(
                """
                {"timestamp":"%s","status":%d,"erro":"%s","mensagem":"%s"}
                """.formatted(
                        LocalDateTime.now(),
                        status.value(),
                        erro,
                        mensagem
                ).trim()
        );
    }
}
