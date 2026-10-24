package com.investmind.dto;

import jakarta.validation.constraints.NotNull;

public class RespostaPerfilDTO {

    @NotNull(message = "A alternativa é obrigatória")
    private Long alternativaId;

    public Long getAlternativaId() {
        return alternativaId;
    }

    public void setAlternativaId(Long alternativaId) {
        this.alternativaId = alternativaId;
    }
}
