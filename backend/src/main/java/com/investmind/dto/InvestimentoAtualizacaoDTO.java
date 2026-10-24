package com.investmind.dto;

import com.investmind.enums.TipoAtivo;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class InvestimentoAtualizacaoDTO {

    @NotNull(message = "O tipo do ativo é obrigatório")
    private TipoAtivo tipoAtivo;

    private LocalDate dataCompra;

    public TipoAtivo getTipoAtivo() {
        return tipoAtivo;
    }

    public void setTipoAtivo(TipoAtivo tipoAtivo) {
        this.tipoAtivo = tipoAtivo;
    }

    public LocalDate getDataCompra() {
        return dataCompra;
    }

    public void setDataCompra(LocalDate dataCompra) {
        this.dataCompra = dataCompra;
    }
}