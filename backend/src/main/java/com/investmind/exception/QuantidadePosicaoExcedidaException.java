package com.investmind.exception;

public class QuantidadePosicaoExcedidaException extends RuntimeException {
    public QuantidadePosicaoExcedidaException() {
        super("A quantidade total da posição excede o limite permitido");
    }
}
