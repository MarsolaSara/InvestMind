package com.investmind.dto;

import com.investmind.enums.StatusTransferencia;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class TransferenciaResponseDTO {

    private final Long id;
    private final Long contaOrigemId;
    private final String contaOrigemNome;
    private final Long contaDestinoId;
    private final String contaDestinoNome;
    private final BigDecimal valor;
    private final String descricao;
    private final LocalDate dataTransferencia;
    private final StatusTransferencia status;
    private final LocalDateTime dataCriacao;

    public TransferenciaResponseDTO(
            Long id,
            Long contaOrigemId,
            String contaOrigemNome,
            Long contaDestinoId,
            String contaDestinoNome,
            BigDecimal valor,
            String descricao,
            LocalDate dataTransferencia,
            StatusTransferencia status,
            LocalDateTime dataCriacao
    ) {
        this.id = id;
        this.contaOrigemId = contaOrigemId;
        this.contaOrigemNome = contaOrigemNome;
        this.contaDestinoId = contaDestinoId;
        this.contaDestinoNome = contaDestinoNome;
        this.valor = valor;
        this.descricao = descricao;
        this.dataTransferencia = dataTransferencia;
        this.status = status;
        this.dataCriacao = dataCriacao;
    }

    public Long getId() {
        return id;
    }

    public Long getContaOrigemId() {
        return contaOrigemId;
    }

    public String getContaOrigemNome() {
        return contaOrigemNome;
    }

    public Long getContaDestinoId() {
        return contaDestinoId;
    }

    public String getContaDestinoNome() {
        return contaDestinoNome;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataTransferencia() {
        return dataTransferencia;
    }

    public StatusTransferencia getStatus() {
        return status;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }
}
