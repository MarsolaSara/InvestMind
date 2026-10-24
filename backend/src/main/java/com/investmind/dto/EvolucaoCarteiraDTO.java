package com.investmind.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class EvolucaoCarteiraDTO {

    private LocalDate data;
    private BigDecimal patrimonioTotal;
    private BigDecimal valorInvestido;
    private BigDecimal lucroTotal;
    private BigDecimal rentabilidadePercentual;

    public EvolucaoCarteiraDTO(
            LocalDate data,
            BigDecimal patrimonioTotal,
            BigDecimal valorInvestido,
            BigDecimal lucroTotal,
            BigDecimal rentabilidadePercentual
    ) {
        this.data = data;
        this.patrimonioTotal = patrimonioTotal;
        this.valorInvestido = valorInvestido;
        this.lucroTotal = lucroTotal;
        this.rentabilidadePercentual = rentabilidadePercentual;
    }

    public LocalDate getData() {
        return data;
    }

    public BigDecimal getPatrimonioTotal() {
        return patrimonioTotal;
    }

    public BigDecimal getValorInvestido() {
        return valorInvestido;
    }

    public BigDecimal getLucroTotal() {
        return lucroTotal;
    }

    public BigDecimal getRentabilidadePercentual() {
        return rentabilidadePercentual;
    }
}