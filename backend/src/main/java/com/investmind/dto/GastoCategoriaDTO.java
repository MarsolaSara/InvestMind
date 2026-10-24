package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;

import java.math.BigDecimal;

public class GastoCategoriaDTO {

    private CategoriaFinanceira categoria;
    private BigDecimal valor;

    public GastoCategoriaDTO(
            CategoriaFinanceira categoria,
            BigDecimal valor
    ) {
        this.categoria = categoria;
        this.valor = valor;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public BigDecimal getValor() {
        return valor;
    }
}