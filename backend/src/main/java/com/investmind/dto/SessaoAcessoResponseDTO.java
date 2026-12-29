package com.investmind.dto;

import java.time.LocalDateTime;

public record SessaoAcessoResponseDTO(
        String id,
        LocalDateTime criadaEm,
        LocalDateTime expiraEm,
        String ip,
        String userAgent,
        boolean atual
) {
}
