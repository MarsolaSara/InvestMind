package com.investmind.dto;

import com.investmind.enums.TipoContaFinanceira;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class ContaFinanceiraResponseDTO {

    private final Long id;
    private final String nome;
    private final TipoContaFinanceira tipo;
    private final String instituicao;
    private final BigDecimal saldoInicial;
    private final LocalDate dataSaldoInicial;
    private final BigDecimal saldoAtual;
    private final Boolean incluirPatrimonio;
    private final Boolean ativa;
    private final LocalDateTime dataCriacao;

    public ContaFinanceiraResponseDTO(
            Long id,
            String nome,
            TipoContaFinanceira tipo,
            String instituicao,
            BigDecimal saldoInicial,
            LocalDate dataSaldoInicial,
            BigDecimal saldoAtual,
            Boolean incluirPatrimonio,
            Boolean ativa,
            LocalDateTime dataCriacao
    ) {
        this.id = id;
        this.nome = nome;
        this.tipo = tipo;
        this.instituicao = instituicao;
        this.saldoInicial = saldoInicial;
        this.dataSaldoInicial = dataSaldoInicial;
        this.saldoAtual = saldoAtual;
        this.incluirPatrimonio = incluirPatrimonio;
        this.ativa = ativa;
        this.dataCriacao = dataCriacao;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public TipoContaFinanceira getTipo() {
        return tipo;
    }

    public String getInstituicao() {
        return instituicao;
    }

    public BigDecimal getSaldoInicial() {
        return saldoInicial;
    }

    public LocalDate getDataSaldoInicial() {
        return dataSaldoInicial;
    }

    public BigDecimal getSaldoAtual() {
        return saldoAtual;
    }

    public Boolean getIncluirPatrimonio() {
        return incluirPatrimonio;
    }

    public Boolean getAtiva() {
        return ativa;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }
}
