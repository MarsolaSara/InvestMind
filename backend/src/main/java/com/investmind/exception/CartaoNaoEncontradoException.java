package com.investmind.exception;

public class CartaoNaoEncontradoException extends RuntimeException {
    public CartaoNaoEncontradoException(Long id) {
        super("Cartão não encontrado: " + id);
    }
}
