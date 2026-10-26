package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public class OrcamentoMensalCadastroDTO {

    @NotNull(message = "A categoria é obrigatória")
    private CategoriaFinanceira categoria;

    @NotNull(message = "O ano é obrigatório")
    @Min(value = 2000, message = "O ano deve ser igual ou posterior a 2000")
    @Max(value = 2100, message = "O ano deve ser igual ou anterior a 2100")
    private Integer ano;

    @NotNull(message = "O mês é obrigatório")
    @Min(value = 1, message = "O mês deve estar entre 1 e 12")
    @Max(value = 12, message = "O mês deve estar entre 1 e 12")
    private Integer mes;

    @NotNull(message = "O valor limite é obrigatório")
    @DecimalMin(value = "0.01", message = "O valor limite deve ser maior que zero")
    @Digits(integer = 17, fraction = 2, message = "O valor limite possui formato inválido")
    private BigDecimal valorLimite;

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaFinanceira categoria) {
        this.categoria = categoria;
    }

    public Integer getAno() {
        return ano;
    }

    public void setAno(Integer ano) {
        this.ano = ano;
    }

    public Integer getMes() {
        return mes;
    }

    public void setMes(Integer mes) {
        this.mes = mes;
    }

    public BigDecimal getValorLimite() {
        return valorLimite;
    }

    public void setValorLimite(BigDecimal valorLimite) {
        this.valorLimite = valorLimite;
    }
}
