package com.investmind.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class TrocaSenhaDTO {

    @NotBlank(message = "A senha atual é obrigatória")
    @Size(max = 64, message = "A senha atual deve possuir no máximo 64 caracteres")
    private String senhaAtual;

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

    public String getSenhaAtual() {
        return senhaAtual;
    }

    public void setSenhaAtual(String senhaAtual) {
        this.senhaAtual = senhaAtual;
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
