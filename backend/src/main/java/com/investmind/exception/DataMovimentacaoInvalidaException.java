package com.investmind.exception;

public class DataMovimentacaoInvalidaException extends RuntimeException {
    public DataMovimentacaoInvalidaException() {
        super("A data da movimentação não pode estar no futuro");
    }
}
