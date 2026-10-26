package com.investmind.exception;

public class CartaoJaExisteException extends RuntimeException {
    public CartaoJaExisteException(String nome) {
        super("Já existe um cartão com o nome: " + nome);
    }
}
