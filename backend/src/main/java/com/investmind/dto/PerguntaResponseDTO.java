package com.investmind.dto;

import java.util.List;

public class PerguntaResponseDTO {

    private Long id;
    private String texto;
    private List<AlternativaResponseDTO> alternativas;

    public PerguntaResponseDTO(
            Long id,
            String texto,
            List<AlternativaResponseDTO> alternativas
    ) {
        this.id = id;
        this.texto = texto;
        this.alternativas = alternativas;
    }

    public Long getId() {
        return id;
    }

    public String getTexto() {
        return texto;
    }

    public List<AlternativaResponseDTO> getAlternativas() {
        return alternativas;
    }
}
