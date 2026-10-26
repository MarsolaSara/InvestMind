package com.investmind.dto;

import com.investmind.enums.TipoAtivo;
import jakarta.validation.constraints.NotNull;

public class InvestimentoAtualizacaoDTO {

    @NotNull(message = "O tipo do ativo é obrigatório")
    private TipoAtivo tipoAtivo;

    public TipoAtivo getTipoAtivo() {
        return tipoAtivo;
    }

    public void setTipoAtivo(TipoAtivo tipoAtivo) {
        this.tipoAtivo = tipoAtivo;
    }

}
