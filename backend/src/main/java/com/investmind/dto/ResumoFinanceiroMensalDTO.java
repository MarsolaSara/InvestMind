package com.investmind.dto;

import java.math.BigDecimal;

public class ResumoFinanceiroMensalDTO {

    private Integer ano;
    private Integer mes;

    private BigDecimal receitas;
    private BigDecimal despesas;

    private BigDecimal aportes;
    private BigDecimal resgates;

    private BigDecimal investimentoLiquido;
    private BigDecimal saldoLivre;

    public ResumoFinanceiroMensalDTO(
            Integer ano,
            Integer mes,
            BigDecimal receitas,
            BigDecimal despesas,
            BigDecimal aportes,
            BigDecimal resgates,
            BigDecimal investimentoLiquido,
            BigDecimal saldoLivre
    ) {
        this.ano = ano;
        this.mes = mes;
        this.receitas = receitas;
        this.despesas = despesas;
        this.aportes = aportes;
        this.resgates = resgates;
        this.investimentoLiquido = investimentoLiquido;
        this.saldoLivre = saldoLivre;
    }

    public Integer getAno() {
        return ano;
    }

    public Integer getMes() {
        return mes;
    }

    public BigDecimal getReceitas() {
        return receitas;
    }

    public BigDecimal getDespesas() {
        return despesas;
    }

    public BigDecimal getAportes() {
        return aportes;
    }

    public BigDecimal getResgates() {
        return resgates;
    }

    public BigDecimal getInvestimentoLiquido() {
        return investimentoLiquido;
    }

    public BigDecimal getSaldoLivre() {
        return saldoLivre;
    }
}