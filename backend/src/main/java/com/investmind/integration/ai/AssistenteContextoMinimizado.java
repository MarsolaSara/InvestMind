package com.investmind.integration.ai;

import com.investmind.enums.TipoPerfilInvestidor;

import java.math.BigDecimal;

public record AssistenteContextoMinimizado(
        String competencia,
        TipoPerfilInvestidor perfilInvestidor,
        BigDecimal receitas,
        BigDecimal despesas,
        BigDecimal despesasMesAnterior,
        BigDecimal saldoLivre,
        BigDecimal aportes,
        BigDecimal resgates,
        BigDecimal patrimonioTotal,
        BigDecimal saldoContas,
        BigDecimal valorInvestimentos,
        BigDecimal faturasEmAberto,
        Integer quantidadeAtivos,
        Long metasAtivas,
        Long metasConcluidas,
        BigDecimal valorMensalMetas,
        Integer orcamentosTotal,
        Integer orcamentosEmAlerta,
        Integer orcamentosExcedidos
) {
}
