package com.investmind.exception;

public class DataLancamentoInvalidaException
        extends RuntimeException {

    public DataLancamentoInvalidaException() {
        super("A data do lançamento não pode ser anterior ao saldo inicial da conta");
    }
}
