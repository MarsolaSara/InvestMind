package com.investmind.dto;

import com.investmind.enums.TipoAtivo;

import java.math.BigDecimal;

public class DistribuicaoAtivoDTO {

    private TipoAtivo tipo;
    private BigDecimal valor;
    private BigDecimal percentual;

    public DistribuicaoAtivoDTO(
            TipoAtivo tipo,
            BigDecimal valor,
            BigDecimal percentual
    ) {
        this.tipo = tipo;
        this.valor = valor;
        this.percentual = percentual;
    }

    public TipoAtivo getTipo() {
        return tipo;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public BigDecimal getPercentual() {
        return percentual;
    }
}
