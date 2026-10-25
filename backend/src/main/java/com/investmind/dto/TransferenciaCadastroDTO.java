package com.investmind.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public class TransferenciaCadastroDTO {

    @NotNull(message = "A conta de origem é obrigatória")
    private Long contaOrigemId;

    @NotNull(message = "A conta de destino é obrigatória")
    private Long contaDestinoId;

    @NotNull(message = "O valor é obrigatório")
    @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero")
    @Digits(integer = 17, fraction = 2, message = "O valor possui formato inválido")
    private BigDecimal valor;

    @Size(max = 200, message = "A descrição deve possuir no máximo 200 caracteres")
    private String descricao;

    @NotNull(message = "A data da transferência é obrigatória")
    @PastOrPresent(message = "A data da transferência não pode estar no futuro")
    private LocalDate dataTransferencia;

    public Long getContaOrigemId() {
        return contaOrigemId;
    }

    public void setContaOrigemId(Long contaOrigemId) {
        this.contaOrigemId = contaOrigemId;
    }

    public Long getContaDestinoId() {
        return contaDestinoId;
    }

    public void setContaDestinoId(Long contaDestinoId) {
        this.contaDestinoId = contaDestinoId;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDate getDataTransferencia() {
        return dataTransferencia;
    }

    public void setDataTransferencia(LocalDate dataTransferencia) {
        this.dataTransferencia = dataTransferencia;
    }
}
