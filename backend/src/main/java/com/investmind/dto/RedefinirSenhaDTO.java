package com.investmind.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class RedefinirSenhaDTO {

    @NotBlank(message = "O e-mail é obrigatório")
    @Email(message = "E-mail inválido")
    @Size(max = 150, message = "O e-mail deve possuir no máximo 150 caracteres")
    private String email;

    @NotBlank(message = "O código é obrigatório")
    @Pattern(
            regexp = "\\d{6}",
            message = "O código deve possuir 6 números"
    )
    private String codigo;

    @NotBlank(message = "A nova senha é obrigatória")
    @Size(
            min = 8,
            max = 64,
            message = "A nova senha deve possuir entre 8 e 64 caracteres"
    )
    private String novaSenha;

    @NotBlank(message = "A confirmação da senha é obrigatória")
    @Size(
            max = 64,
            message = "A confirmação deve possuir no máximo 64 caracteres"
    )
    private String confirmacaoSenha;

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

    public String getNovaSenha() {
        return novaSenha;
    }

    public void setNovaSenha(String novaSenha) {
        this.novaSenha = novaSenha;
    }

    public String getConfirmacaoSenha() {
        return confirmacaoSenha;
    }

    public void setConfirmacaoSenha(String confirmacaoSenha) {
        this.confirmacaoSenha = confirmacaoSenha;
    }
}
