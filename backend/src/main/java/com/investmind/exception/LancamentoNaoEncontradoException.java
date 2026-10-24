package com.investmind.exception;

public class LancamentoNaoEncontradoException
        extends RuntimeException {

    public LancamentoNaoEncontradoException(Long id) {
        super(
                "Lançamento financeiro com id "
                        + id
                        + " não encontrado"
        );
    }
}