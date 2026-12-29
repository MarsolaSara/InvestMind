package com.investmind.dto;

import com.investmind.enums.ResultadoLogin;

import java.time.LocalDateTime;

public record HistoricoLoginResponseDTO(
        ResultadoLogin resultado,
        LocalDateTime data,
        String ip,
        String userAgent
) {
}
