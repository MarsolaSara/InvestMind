package com.investmind.exception;

public class UsuarioNaoEncontradoException extends RuntimeException {

    public UsuarioNaoEncontradoException(Long id) {
        super("Usuário com id " + id + " não encontrado");
    }

    public UsuarioNaoEncontradoException(String identificador) {
        super("Usuário não encontrado: " + identificador);
    }
}
