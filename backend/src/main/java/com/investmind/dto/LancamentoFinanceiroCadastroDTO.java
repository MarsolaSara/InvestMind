package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.TipoLancamento;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;

public class LancamentoFinanceiroCadastroDTO {

    @NotNull(message = "O tipo é obrigatório")
    private TipoLancamento tipo;

    @NotNull(message = "A categoria é obrigatória")
    private CategoriaFinanceira categoria;

    @NotBlank(message = "A descrição é obrigatória")
    private String descricao;

    @NotNull(message = "O valor é obrigatório")
    @DecimalMin(
            value = "0.01",
            message = "O valor deve ser maior que zero"
    )
    private BigDecimal valor;

    @NotNull(message = "A data é obrigatória")
    private LocalDate dataLancamento;

    public TipoLancamento getTipo() {
        return tipo;
    }

    public void setTipo(TipoLancamento tipo) {
        this.tipo = tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public void setCategoria(
            CategoriaFinanceira categoria
    ) {
        this.categoria = categoria;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public LocalDate getDataLancamento() {
        return dataLancamento;
    }

    public void setDataLancamento(
            LocalDate dataLancamento
    ) {
        this.dataLancamento = dataLancamento;
    }
}