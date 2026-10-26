package com.investmind.exception;

public class CompraCartaoNaoEncontradaException extends RuntimeException {
    public CompraCartaoNaoEncontradaException(Long id) {
        super("Compra de cartão não encontrada: " + id);
    }
}
