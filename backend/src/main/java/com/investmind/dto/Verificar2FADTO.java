package com.investmind.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class Verificar2FADTO {

    @NotBlank
    private String desafioId;

    @NotBlank
    @Pattern(
            regexp = "\\d{6}",
            message = "O código deve possuir 6 números"
    )
    private String codigo;

    public String getDesafioId() {
        return desafioId;
    }

    public void setDesafioId(String desafioId) {
        this.desafioId = desafioId;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }
}