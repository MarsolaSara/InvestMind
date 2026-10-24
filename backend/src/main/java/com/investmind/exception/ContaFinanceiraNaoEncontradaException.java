package com.investmind.exception;

public class ContaFinanceiraNaoEncontradaException
        extends RuntimeException {

    public ContaFinanceiraNaoEncontradaException(Long id) {
        super("Conta financeira não encontrada: " + id);
    }
}
