package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;

import java.math.BigDecimal;
import java.time.LocalDate;

public class LancamentoFinanceiroResponseDTO {

    private Long id;
    private Long contaId;
    private String contaNome;
    private TipoLancamento tipo;
    private CategoriaFinanceira categoria;
    private String descricao;
    private BigDecimal valor;
    private LocalDate dataLancamento;
    private StatusLancamento status;
    private OrigemLancamento origem;

    public LancamentoFinanceiroResponseDTO(
            Long id,
            Long contaId,
            String contaNome,
            TipoLancamento tipo,
            CategoriaFinanceira categoria,
            String descricao,
            BigDecimal valor,
            LocalDate dataLancamento,
            StatusLancamento status,
            OrigemLancamento origem
    ) {
        this.id = id;
        this.contaId = contaId;
        this.contaNome = contaNome;
        this.tipo = tipo;
        this.categoria = categoria;
        this.descricao = descricao;
        this.valor = valor;
        this.dataLancamento = dataLancamento;
        this.status = status;
        this.origem = origem;
    }

    public Long getId() {
        return id;
    }

    public Long getContaId() {
        return contaId;
    }

    public String getContaNome() {
        return contaNome;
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

    public StatusLancamento getStatus() {
        return status;
    }

    public OrigemLancamento getOrigem() {
        return origem;
    }
}
