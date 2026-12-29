package com.investmind.dto;

import com.investmind.enums.TomInsightAssistente;

public record AssistenteInsightDTO(
        String codigo,
        String titulo,
        String descricao,
        TomInsightAssistente tom
) {
}
