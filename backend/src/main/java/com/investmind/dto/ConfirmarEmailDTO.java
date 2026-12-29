package com.investmind.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ConfirmarEmailDTO {

    @NotBlank
    @Email
    @Size(max = 150, message = "O e-mail deve possuir no máximo 150 caracteres")
    private String email;

    @NotBlank
    @Pattern(
            regexp = "\\d{6}",
            message = "O código deve possuir 6 números"
    )
    private String codigo;

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }
}
