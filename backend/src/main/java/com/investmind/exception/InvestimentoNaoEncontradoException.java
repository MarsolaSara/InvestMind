package com.investmind.exception;

public class InvestimentoNaoEncontradoException
        extends RuntimeException {

    public InvestimentoNaoEncontradoException(Long id) {
        super("Investimento com id " + id + " não encontrado");
    }
}
