package com.investmind.exception;

public class RecorrenciaFinanceiraNaoEncontradaException
        extends RuntimeException {

    public RecorrenciaFinanceiraNaoEncontradaException(Long id) {
        super("Recorrência financeira não encontrada: " + id);
    }
}
