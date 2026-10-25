package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.TipoLancamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class RecorrenciaFinanceiraResponseDTO {

    private final Long id;
    private final Long contaId;
    private final String contaNome;
    private final TipoLancamento tipo;
    private final CategoriaFinanceira categoria;
    private final String descricao;
    private final BigDecimal valor;
    private final Integer diaDoMes;
    private final LocalDate dataInicio;
    private final LocalDate dataFim;
    private final LocalDate proximaDataGeracao;
    private final Boolean ativa;
    private final LocalDateTime dataCriacao;

    public RecorrenciaFinanceiraResponseDTO(
            Long id,
            Long contaId,
            String contaNome,
            TipoLancamento tipo,
            CategoriaFinanceira categoria,
            String descricao,
            BigDecimal valor,
            Integer diaDoMes,
            LocalDate dataInicio,
            LocalDate dataFim,
            LocalDate proximaDataGeracao,
            Boolean ativa,
            LocalDateTime dataCriacao
    ) {
        this.id = id;
        this.contaId = contaId;
        this.contaNome = contaNome;
        this.tipo = tipo;
        this.categoria = categoria;
        this.descricao = descricao;
        this.valor = valor;
        this.diaDoMes = diaDoMes;
        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
        this.proximaDataGeracao = proximaDataGeracao;
        this.ativa = ativa;
        this.dataCriacao = dataCriacao;
    }

    public Long getId() { return id; }
    public Long getContaId() { return contaId; }
    public String getContaNome() { return contaNome; }
    public TipoLancamento getTipo() { return tipo; }
    public CategoriaFinanceira getCategoria() { return categoria; }
    public String getDescricao() { return descricao; }
    public BigDecimal getValor() { return valor; }
    public Integer getDiaDoMes() { return diaDoMes; }
    public LocalDate getDataInicio() { return dataInicio; }
    public LocalDate getDataFim() { return dataFim; }
    public LocalDate getProximaDataGeracao() { return proximaDataGeracao; }
    public Boolean getAtiva() { return ativa; }
    public LocalDateTime getDataCriacao() { return dataCriacao; }
}
