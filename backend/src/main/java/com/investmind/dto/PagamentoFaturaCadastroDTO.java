package com.investmind.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.LocalDate;

public class PagamentoFaturaCadastroDTO {

    private Long contaId;

    @NotNull(message = "A data de pagamento é obrigatória")
    @PastOrPresent(message = "A data de pagamento não pode estar no futuro")
    private LocalDate dataPagamento;

    public Long getContaId() {
        return contaId;
    }

    public void setContaId(Long contaId) {
        this.contaId = contaId;
    }

    public LocalDate getDataPagamento() {
        return dataPagamento;
    }

    public void setDataPagamento(LocalDate dataPagamento) {
        this.dataPagamento = dataPagamento;
    }
}
