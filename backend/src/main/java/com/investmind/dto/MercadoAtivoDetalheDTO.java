package com.investmind.dto;

import com.investmind.enums.TipoAtivo;

import java.math.BigDecimal;

public record MercadoAtivoDetalheDTO(
        String ticker,
        String nome,
        String nomeLongo,
        TipoAtivo tipoAtivo,
        String moeda,
        BigDecimal preco,
        BigDecimal variacao,
        BigDecimal variacaoPercentual,
        BigDecimal abertura,
        BigDecimal fechamentoAnterior,
        BigDecimal maximaDia,
        BigDecimal minimaDia,
        BigDecimal maxima52Semanas,
        BigDecimal minima52Semanas,
        BigDecimal valorMercado,
        Long volume,
        String atualizadoEm,
        boolean cotacaoDetalhadaDisponivel,
        Long investimentoId,
        BigDecimal quantidadeCarteira
) {
}
