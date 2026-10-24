package com.investmind.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class MetaFinanceiraResponseDTO {

    private Long id;
    private String nome;
    private BigDecimal valorAlvo;
    private BigDecimal valorAtual;
    private BigDecimal valorRestante;
    private BigDecimal percentualConcluido;
    private BigDecimal valorMensalNecessario;
    private Long mesesRestantes;
    private LocalDate dataLimite;
    private Boolean concluida;

    public MetaFinanceiraResponseDTO(
            Long id,
            String nome,
            BigDecimal valorAlvo,
            BigDecimal valorAtual,
            BigDecimal valorRestante,
            BigDecimal percentualConcluido,
            BigDecimal valorMensalNecessario,
            Long mesesRestantes,
            LocalDate dataLimite,
            Boolean concluida
    ) {
        this.id = id;
        this.nome = nome;
        this.valorAlvo = valorAlvo;
        this.valorAtual = valorAtual;
        this.valorRestante = valorRestante;
        this.percentualConcluido = percentualConcluido;
        this.valorMensalNecessario = valorMensalNecessario;
        this.mesesRestantes = mesesRestantes;
        this.dataLimite = dataLimite;
        this.concluida = concluida;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public BigDecimal getValorAlvo() {
        return valorAlvo;
    }

    public BigDecimal getValorAtual() {
        return valorAtual;
    }

    public BigDecimal getValorRestante() {
        return valorRestante;
    }

    public BigDecimal getPercentualConcluido() {
        return percentualConcluido;
    }

    public BigDecimal getValorMensalNecessario() {
        return valorMensalNecessario;
    }

    public Long getMesesRestantes() {
        return mesesRestantes;
    }

    public LocalDate getDataLimite() {
        return dataLimite;
    }

    public Boolean getConcluida() {
        return concluida;
    }
}