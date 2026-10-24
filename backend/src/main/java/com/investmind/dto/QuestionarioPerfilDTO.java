package com.investmind.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public class QuestionarioPerfilDTO {

    @NotEmpty(message = "As respostas são obrigatórias")
    private List<@Valid RespostaPerfilDTO> respostas;

    public List<RespostaPerfilDTO> getRespostas() {
        return respostas;
    }

    public void setRespostas(
            List<RespostaPerfilDTO> respostas
    ) {
        this.respostas = respostas;
    }
}
