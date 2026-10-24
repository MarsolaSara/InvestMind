package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.TipoLancamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public class LancamentoFinanceiroResponseDTO {

    private Long id;
    private TipoLancamento tipo;
    private CategoriaFinanceira categoria;
    private String descricao;
    private BigDecimal valor;
    private LocalDate dataLancamento;

    public LancamentoFinanceiroResponseDTO(
            Long id,
            TipoLancamento tipo,
            CategoriaFinanceira categoria,
            String descricao,
            BigDecimal valor,
            LocalDate dataLancamento
    ) {
        this.id = id;
        this.tipo = tipo;
        this.categoria = categoria;
        this.descricao = descricao;
        this.valor = valor;
        this.dataLancamento = dataLancamento;
    }

    public Long getId() {
        return id;
    }

    public TipoLancamento getTipo() {
        return tipo;
    }

    public CategoriaFinanceira getCategoria() {
        return categoria;
    }

    public String getDescricao() {
        return descricao;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public LocalDate getDataLancamento() {
        return dataLancamento;
    }
}
