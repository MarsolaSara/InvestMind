package com.investmind.exception;

public class PerfilInvestidorNaoEncontradoException extends RuntimeException {

    public PerfilInvestidorNaoEncontradoException() {
        super("Perfil do investidor ainda não calculado");
    }
}
