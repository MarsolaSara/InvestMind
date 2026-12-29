package com.investmind.dto;

import java.time.LocalDateTime;

public record AssistenteRespostaDTO(
        String resposta,
        String provedor,
        LocalDateTime geradoEm,
        boolean persistida,
        String aviso
) {
}
