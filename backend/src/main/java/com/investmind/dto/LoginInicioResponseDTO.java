package com.investmind.dto;

public class LoginInicioResponseDTO {

    private boolean twoFactorRequired;
    private String desafioId;
    private String mensagem;

    public LoginInicioResponseDTO(
            boolean twoFactorRequired,
            String desafioId,
            String mensagem
    ) {
        this.twoFactorRequired = twoFactorRequired;
        this.desafioId = desafioId;
        this.mensagem = mensagem;
    }

    public boolean isTwoFactorRequired() {
        return twoFactorRequired;
    }

    public String getDesafioId() {
        return desafioId;
    }

    public String getMensagem() {
        return mensagem;
    }
}