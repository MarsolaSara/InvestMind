package com.investmind.dto;

import com.investmind.enums.TipoAtivo;

import java.math.BigDecimal;

public record MercadoAtivoResumoDTO(
        String ticker,
        String nome,
        TipoAtivo tipoAtivo,
        BigDecimal preco,
        BigDecimal variacaoPercentual,
        String moeda,
        String setor,
        Long volume
) {
}
