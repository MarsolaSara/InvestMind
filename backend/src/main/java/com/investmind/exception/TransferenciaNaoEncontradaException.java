package com.investmind.exception;

public class TransferenciaNaoEncontradaException
        extends RuntimeException {

    public TransferenciaNaoEncontradaException(Long id) {
        super("Transferência não encontrada: " + id);
    }
}
