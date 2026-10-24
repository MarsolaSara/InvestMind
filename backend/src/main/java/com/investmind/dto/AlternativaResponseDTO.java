package com.investmind.dto;

public class AlternativaResponseDTO {

    private Long id;
    private String texto;

    public AlternativaResponseDTO(
            Long id,
            String texto
    ) {
        this.id = id;
        this.texto = texto;
    }

    public Long getId() {
        return id;
    }

    public String getTexto() {
        return texto;
    }
}
