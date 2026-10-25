package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.TipoLancamento;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public class RecorrenciaFinanceiraCadastroDTO {

    @NotNull(message = "A conta é obrigatória")
    private Long contaId;

    @NotNull(message = "O tipo é obrigatório")
    private TipoLancamento tipo;

    @NotNull(message = "A categoria é obrigatória")
    private CategoriaFinanceira categoria;

    @NotBlank(message = "A descrição é obrigatória")
    @Size(max = 200, message = "A descrição deve possuir no máximo 200 caracteres")
    private String descricao;

    @NotNull(message = "O valor é obrigatório")
    @DecimalMin(value = "0.01", message = "O valor deve ser maior que zero")
    @Digits(integer = 17, fraction = 2, message = "O valor possui formato inválido")
    private BigDecimal valor;

    @NotNull(message = "O dia do mês é obrigatório")
    @Min(value = 1, message = "O dia do mês deve ser no mínimo 1")
    @Max(value = 31, message = "O dia do mês deve ser no máximo 31")
    private Integer diaDoMes;

    @NotNull(message = "A data inicial é obrigatória")
    private LocalDate dataInicio;

    private LocalDate dataFim;

    public Long getContaId() {
        return contaId;
    }

    public void setContaId(Long contaId) {
        this.contaId = contaId;
    }

    public TipoLancamento getTipo() {
        return tipo;
    }

    public void setTipo(TipoLancamento tipo) {
        this.tipo = tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public void setCategoria(CategoriaFinanceira categoria) {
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

    public Integer getDiaDoMes() {
        return diaDoMes;
    }

    public void setDiaDoMes(Integer diaDoMes) {
        this.diaDoMes = diaDoMes;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(LocalDate dataInicio) {
        this.dataInicio = dataInicio;
    }

    public LocalDate getDataFim() {
        return dataFim;
    }

    public void setDataFim(LocalDate dataFim) {
        this.dataFim = dataFim;
    }
}
