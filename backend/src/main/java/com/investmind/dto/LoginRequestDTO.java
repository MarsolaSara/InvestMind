package com.investmind.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LoginRequestDTO {

    @NotBlank(message = "Email obrigatório")
    @Email(message = "Email inválido")
    @Size(max = 150, message = "Email deve possuir no máximo 150 caracteres")
    private String email;

    @NotBlank(message = "Senha obrigatória")
    @Size(max = 64, message = "Senha deve possuir no máximo 64 caracteres")
    private String senha;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }
}
