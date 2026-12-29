package com.investmind.dto;

import java.math.BigDecimal;

public class CarteiraResumoDTO {

    private BigDecimal patrimonioTotal;
    private BigDecimal saldoContas;
    private BigDecimal valorAtualInvestimentos;
    private BigDecimal faturasEmAberto;
    private BigDecimal valorInvestido;
    private BigDecimal lucroPrejuizo;
    private BigDecimal rentabilidadePercentual;
    private Integer quantidadeAtivos;
    private BigDecimal lucroRealizado;
    private BigDecimal lucroNaoRealizado;
    private boolean rentabilidadeCalculavel;

    public CarteiraResumoDTO(
            BigDecimal patrimonioTotal,
            BigDecimal saldoContas,
            BigDecimal valorAtualInvestimentos,
            BigDecimal faturasEmAberto,
            BigDecimal valorInvestido,
            BigDecimal lucroPrejuizo,
            BigDecimal rentabilidadePercentual,
            Integer quantidadeAtivos,
            BigDecimal lucroRealizado,
            BigDecimal lucroNaoRealizado,
            boolean rentabilidadeCalculavel
    ) {
        this.patrimonioTotal = patrimonioTotal;
        this.saldoContas = saldoContas;
        this.valorAtualInvestimentos = valorAtualInvestimentos;
        this.faturasEmAberto = faturasEmAberto;
        this.valorInvestido = valorInvestido;
        this.lucroPrejuizo = lucroPrejuizo;
        this.rentabilidadePercentual = rentabilidadePercentual;
        this.quantidadeAtivos = quantidadeAtivos;
        this.lucroRealizado = lucroRealizado;
        this.lucroNaoRealizado = lucroNaoRealizado;
        this.rentabilidadeCalculavel = rentabilidadeCalculavel;
    }

    public BigDecimal getPatrimonioTotal() {
        return patrimonioTotal;
    }

    public BigDecimal getSaldoContas() {
        return saldoContas;
    }

    public BigDecimal getValorAtualInvestimentos() {
        return valorAtualInvestimentos;
    }

    public BigDecimal getFaturasEmAberto() {
        return faturasEmAberto;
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

    public boolean isRentabilidadeCalculavel() {
        return rentabilidadeCalculavel;
    }
}
