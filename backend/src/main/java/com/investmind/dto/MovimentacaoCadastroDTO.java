package com.investmind.dto;

import com.investmind.enums.TipoMovimentacao;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MovimentacaoCadastroDTO {

    @NotNull(message = "O tipo da movimentação é obrigatório")
    private TipoMovimentacao tipo;

    @NotNull(message = "A quantidade é obrigatória")
    @DecimalMin(
            value = "0.00000001",
            message = "A quantidade deve ser maior que zero"
    )
    @Digits(integer = 11, fraction = 8, message = "A quantidade possui formato inválido")
    private BigDecimal quantidade;

    @NotNull(message = "O preço unitário é obrigatório")
    @DecimalMin(
            value = "0.0001",
            message = "O preço deve ser maior que zero"
    )
    @Digits(integer = 15, fraction = 4, message = "O preço possui formato inválido")
    private BigDecimal precoUnitario;

    @PastOrPresent(message = "A data da movimentação não pode estar no futuro")
    private LocalDateTime dataMovimentacao;

    @NotNull(message = "A conta financeira é obrigatória")
    private Long contaId;

    public TipoMovimentacao getTipo() {
        return tipo;
    }

    public void setTipo(TipoMovimentacao tipo) {
        this.tipo = tipo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(BigDecimal quantidade) {
        this.quantidade = quantidade;
    }

    public BigDecimal getPrecoUnitario() {
        return precoUnitario;
    }

    public void setPrecoUnitario(BigDecimal precoUnitario) {
        this.precoUnitario = precoUnitario;
    }

    public LocalDateTime getDataMovimentacao() {
        return dataMovimentacao;
    }

    public void setDataMovimentacao(LocalDateTime dataMovimentacao) {
        this.dataMovimentacao = dataMovimentacao;
    }

    public Long getContaId() {
        return contaId;
    }

    public void setContaId(Long contaId) {
        this.contaId = contaId;
    }
}
