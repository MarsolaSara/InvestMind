package com.investmind.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MercadoHistoricoPontoDTO(
        LocalDate data,
        BigDecimal abertura,
        BigDecimal maxima,
        BigDecimal minima,
        BigDecimal fechamento,
        BigDecimal fechamentoAjustado,
        Long volume
) {
}
