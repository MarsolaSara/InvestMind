package com.investmind.dto;

import com.investmind.enums.TipoAtivo;

import java.math.BigDecimal;
import java.time.LocalDate;

public class InvestimentoResponseDTO {

    private Long id;
    private String ticker;
    private String nome;
    private TipoAtivo tipoAtivo;
    private BigDecimal quantidade;
    private BigDecimal precoMedio;
    private BigDecimal precoAtual;
    private boolean cotacaoAtualDisponivel;
    private BigDecimal valorInvestido;
    private BigDecimal valorAtual;
    private BigDecimal lucroPrejuizo;
    private BigDecimal rentabilidadePercentual;
    private LocalDate dataCompra;

    public InvestimentoResponseDTO(
            Long id,
            String ticker,
            String nome,
            TipoAtivo tipoAtivo,
            BigDecimal quantidade,
            BigDecimal precoMedio,
            BigDecimal precoAtual,
            boolean cotacaoAtualDisponivel,
            BigDecimal valorInvestido,
            BigDecimal valorAtual,
            BigDecimal lucroPrejuizo,
            BigDecimal rentabilidadePercentual,
            LocalDate dataCompra
    ) {
        this.id = id;
        this.ticker = ticker;
        this.nome = nome;
        this.tipoAtivo = tipoAtivo;
        this.quantidade = quantidade;
        this.precoMedio = precoMedio;
        this.precoAtual = precoAtual;
        this.cotacaoAtualDisponivel = cotacaoAtualDisponivel;
        this.valorInvestido = valorInvestido;
        this.valorAtual = valorAtual;
        this.lucroPrejuizo = lucroPrejuizo;
        this.rentabilidadePercentual = rentabilidadePercentual;
        this.dataCompra = dataCompra;
    }

    public Long getId() {
        return id;
    }

    public String getTicker() {
        return ticker;
    }

    public String getNome() {
        return nome;
    }

    public TipoAtivo getTipoAtivo() {
        return tipoAtivo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public BigDecimal getPrecoMedio() {
        return precoMedio;
    }

    public BigDecimal getPrecoAtual() {
        return precoAtual;
    }

    public boolean isCotacaoAtualDisponivel() {
        return cotacaoAtualDisponivel;
    }

    public BigDecimal getValorInvestido() {
        return valorInvestido;
    }

    public BigDecimal getValorAtual() {
        return valorAtual;
    }

    public BigDecimal getLucroPrejuizo() {
        return lucroPrejuizo;
    }

    public BigDecimal getRentabilidadePercentual() {
        return rentabilidadePercentual;
    }

    public LocalDate getDataCompra() {
        return dataCompra;
    }
}
