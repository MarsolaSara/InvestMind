package com.investmind.dto;

import java.math.BigDecimal;

public record AssistenteIndicadoresDTO(
        String competencia,
        BigDecimal receitas,
        BigDecimal despesas,
        BigDecimal saldoLivre,
        BigDecimal variacaoDespesasPercentual,
        BigDecimal patrimonioTotal,
        BigDecimal faturasEmAberto,
        Integer quantidadeAtivos,
        Long metasAtivas,
        Integer orcamentosEmAlerta,
        Integer orcamentosExcedidos
) {
}
