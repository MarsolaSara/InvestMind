package com.investmind.dto;

import jakarta.validation.constraints.NotBlank;

public class Reenviar2FADTO {

    @NotBlank
    private String desafioId;

    public String getDesafioId() {
        return desafioId;
    }

    public void setDesafioId(String desafioId) {
        this.desafioId = desafioId;
    }
}