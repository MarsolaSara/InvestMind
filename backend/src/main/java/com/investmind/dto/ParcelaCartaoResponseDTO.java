package com.investmind.dto;

import com.investmind.enums.StatusParcelaCartao;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ParcelaCartaoResponseDTO(
        Long id,
        Integer numeroParcela,
        Integer totalParcelas,
        BigDecimal valor,
        LocalDate dataVencimento,
        Long faturaId,
        StatusParcelaCartao status
) {
}
