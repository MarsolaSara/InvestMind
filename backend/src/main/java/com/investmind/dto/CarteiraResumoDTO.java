package com.investmind.dto;

import java.math.BigDecimal;

public class CarteiraResumoDTO {

    private BigDecimal patrimonioTotal;
    private BigDecimal valorInvestido;
    private BigDecimal lucroPrejuizo;
    private BigDecimal rentabilidadePercentual;
    private Integer quantidadeAtivos;
    private BigDecimal lucroRealizado;
    private BigDecimal lucroNaoRealizado;

    public CarteiraResumoDTO(
            BigDecimal patrimonioTotal,
            BigDecimal valorInvestido,
            BigDecimal lucroPrejuizo,
            BigDecimal rentabilidadePercentual,
            Integer quantidadeAtivos,
            BigDecimal lucroRealizado,
            BigDecimal lucroNaoRealizado
    ) {
        this.patrimonioTotal = patrimonioTotal;
        this.valorInvestido = valorInvestido;
        this.lucroPrejuizo = lucroPrejuizo;
        this.rentabilidadePercentual = rentabilidadePercentual;
        this.quantidadeAtivos = quantidadeAtivos;
        this.lucroRealizado = lucroRealizado;
        this.lucroNaoRealizado = lucroNaoRealizado;
    }

    public BigDecimal getPatrimonioTotal() {
        return patrimonioTotal;
    }

    public BigDecimal getValorInvestido() {
        return valorInvestido;
    }

    public BigDecimal getLucroPrejuizo() {
        return lucroPrejuizo;
    }

    public BigDecimal getRentabilidadePercentual() {
        return rentabilidadePercentual;
    }

    public Integer getQuantidadeAtivos() {
        return quantidadeAtivos;
    }

    public BigDecimal getLucroRealizado() {
        return lucroRealizado;
    }

    public BigDecimal getLucroNaoRealizado() {
        return lucroNaoRealizado;
    }
}
