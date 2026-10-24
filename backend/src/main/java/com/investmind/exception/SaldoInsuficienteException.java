package com.investmind.exception;

public class SaldoInsuficienteException extends RuntimeException {

    public SaldoInsuficienteException() {
        super("Quantidade insuficiente para realizar a venda");
    }
}
