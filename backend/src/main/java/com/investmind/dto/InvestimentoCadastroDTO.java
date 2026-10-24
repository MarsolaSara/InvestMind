package com.investmind.dto;

import com.investmind.enums.TipoAtivo;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public class InvestimentoCadastroDTO {

    @NotBlank(message = "O ticker é obrigatório")
    private String ticker;

    @NotNull(message = "O tipo do ativo é obrigatório")
    private TipoAtivo tipoAtivo;

    @NotNull(message = "A quantidade é obrigatória")
    @DecimalMin(
            value = "0.00000001",
            message = "A quantidade deve ser maior que zero"
    )
    private BigDecimal quantidade;

    @NotNull(message = "O preço médio é obrigatório")
    @DecimalMin(
            value = "0.01",
            message = "O preço médio deve ser maior que zero"
    )
    private BigDecimal precoMedio;

    private LocalDate dataCompra;

    public String getTicker() {
        return ticker;
    }

    public void setTicker(String ticker) {
        this.ticker = ticker;
    }

    public TipoAtivo getTipoAtivo() {
        return tipoAtivo;
    }

    public void setTipoAtivo(TipoAtivo tipoAtivo) {
        this.tipoAtivo = tipoAtivo;
    }

    public BigDecimal getQuantidade() {
        return quantidade;
    }

    public void setQuantidade(BigDecimal quantidade) {
        this.quantidade = quantidade;
    }

    public BigDecimal getPrecoMedio() {
        return precoMedio;
    }

    public void setPrecoMedio(BigDecimal precoMedio) {
        this.precoMedio = precoMedio;
    }

    public LocalDate getDataCompra() {
        return dataCompra;
    }

    public void setDataCompra(LocalDate dataCompra) {
        this.dataCompra = dataCompra;
    }
}
