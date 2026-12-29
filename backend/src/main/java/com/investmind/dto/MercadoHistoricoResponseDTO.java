package com.investmind.dto;

import java.util.List;

public record MercadoHistoricoResponseDTO(
        String ticker,
        String periodo,
        String intervalo,
        String atualizadoEm,
        List<MercadoHistoricoPontoDTO> pontos
) {
}
