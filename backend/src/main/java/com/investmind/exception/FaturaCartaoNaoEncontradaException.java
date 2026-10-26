package com.investmind.exception;

public class FaturaCartaoNaoEncontradaException extends RuntimeException {
    public FaturaCartaoNaoEncontradaException(Long id) {
        super("Fatura não encontrada: " + id);
    }
}
