package com.investmind.exception;

public class LimiteCartaoExcedidoException extends RuntimeException {
    public LimiteCartaoExcedidoException() {
        super("A compra ultrapassa o limite disponível do cartão");
    }
}
