package com.investmind.exception;

public class MetaFinanceiraNaoEncontradaException
        extends RuntimeException {

    public MetaFinanceiraNaoEncontradaException(Long id) {
        super("Meta financeira com id " + id + " não encontrada");
    }
}