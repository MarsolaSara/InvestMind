package com.investmind.exception;

public class AlternativaNaoEncontradaException
        extends RuntimeException {

    public AlternativaNaoEncontradaException(Long id) {
        super(
                "Alternativa com id "
                        + id
                        + " não encontrada"
        );
    }
}
