package com.investmind.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class ExclusaoContaDTO {

    @NotBlank(message = "A senha é obrigatória")
    @Size(max = 64, message = "A senha deve possuir no máximo 64 caracteres")
    private String senha;

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }
}
