package com.investmind.dto;

import com.investmind.enums.TipoMovimentacao;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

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
    private BigDecimal quantidade;

    @NotNull(message = "O preço unitário é obrigatório")
    @DecimalMin(
            value = "0.01",
            message = "O preço deve ser maior que zero"
    )
    private BigDecimal precoUnitario;

    private LocalDateTime dataMovimentacao;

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
}