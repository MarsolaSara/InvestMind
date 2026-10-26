package com.investmind.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public class OrcamentoMensalAtualizacaoDTO {

    @NotNull(message = "O valor limite é obrigatório")
    @DecimalMin(value = "0.01", message = "O valor limite deve ser maior que zero")
    @Digits(integer = 17, fraction = 2, message = "O valor limite possui formato inválido")
    private BigDecimal valorLimite;

    public BigDecimal getValorLimite() {
        return valorLimite;
    }

    public void setValorLimite(BigDecimal valorLimite) {
        this.valorLimite = valorLimite;
    }
}
