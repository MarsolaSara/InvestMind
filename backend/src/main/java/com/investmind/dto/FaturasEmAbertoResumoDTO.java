package com.investmind.dto;

import java.math.BigDecimal;

public record FaturasEmAbertoResumoDTO(
        long quantidade,
        BigDecimal valorTotal
) {
}
