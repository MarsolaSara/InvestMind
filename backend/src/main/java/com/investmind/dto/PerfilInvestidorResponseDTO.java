package com.investmind.dto;

import com.investmind.enums.TipoPerfilInvestidor;

import java.time.LocalDateTime;

public class PerfilInvestidorResponseDTO {

    private TipoPerfilInvestidor perfil;
    private Integer pontuacao;
    private LocalDateTime dataCalculo;

    public PerfilInvestidorResponseDTO(
            TipoPerfilInvestidor perfil,
            Integer pontuacao,
            LocalDateTime dataCalculo
    ) {
        this.perfil = perfil;
        this.pontuacao = pontuacao;
        this.dataCalculo = dataCalculo;
    }

    public TipoPerfilInvestidor getPerfil() {
        return perfil;
    }

    public Integer getPontuacao() {
        return pontuacao;
    }

    public LocalDateTime getDataCalculo() {
        return dataCalculo;
    }
}