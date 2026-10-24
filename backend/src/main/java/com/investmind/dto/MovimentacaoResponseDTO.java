package com.investmind.dto;

import com.investmind.enums.TipoMovimentacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MovimentacaoResponseDTO {

    private Long id;
    private TipoMovimentacao tipo;
    private BigDecimal quantidade;
    private BigDecimal precoUnitario;
    private BigDecimal valorTotal;
    private BigDecimal lucroRealizado;
    private LocalDateTime dataMovimentacao;

    public MovimentacaoResponseDTO(
            Long id,
            TipoMovimentacao tipo,
            BigDecimal quantidade,
            BigDecimal precoUnitario,
            BigDecimal valorTotal,
            BigDecimal lucroRealizado,
            LocalDateTime dataMovimentacao
    ) {
        this.id = id;
        this.tipo = tipo;
        this.quantidade = quantidade;
        this.precoUnitario = precoUnitario;
        this.valorTotal = valorTotal;
        this.lucroRealizado = lucroRealizado;
        this.dataMovimentacao = dataMovimentacao;
    }

    public Long getId() {
        return id;
    }

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public BigDecimal getPrecoUnitario() {
        return precoUnitario;
    }

    public BigDecimal getValorTotal() {
        return valorTotal;
    }

    public BigDecimal getLucroRealizado() {
        return lucroRealizado;
    }

    public LocalDateTime getDataMovimentacao() {
        return dataMovimentacao;
    }
}
