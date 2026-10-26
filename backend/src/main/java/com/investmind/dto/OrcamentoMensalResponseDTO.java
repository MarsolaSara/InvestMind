package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusOrcamentoMensal;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrcamentoMensalResponseDTO(
        Long id,
        CategoriaFinanceira categoria,
        Integer ano,
        Integer mes,
        BigDecimal valorLimite,
        BigDecimal valorConsumido,
        BigDecimal valorDisponivel,
        BigDecimal percentualConsumido,
        StatusOrcamentoMensal status,
        LocalDateTime dataCriacao,
        LocalDateTime dataAtualizacao
) {
}
