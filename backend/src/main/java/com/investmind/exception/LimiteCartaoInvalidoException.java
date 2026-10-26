package com.investmind.exception;

public class LimiteCartaoInvalidoException extends RuntimeException {
    public LimiteCartaoInvalidoException() {
        super("O limite total não pode ser menor que o valor ainda utilizado");
    }
}
