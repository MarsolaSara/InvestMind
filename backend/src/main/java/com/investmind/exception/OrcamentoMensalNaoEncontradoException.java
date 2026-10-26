package com.investmind.exception;

public class OrcamentoMensalNaoEncontradoException extends RuntimeException {
    public OrcamentoMensalNaoEncontradoException(Long id) {
        super("Orçamento mensal não encontrado: " + id);
    }
}
