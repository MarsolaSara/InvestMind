package com.investmind.exception;

public class FaturaSemSaldoException extends RuntimeException {
    public FaturaSemSaldoException(Long id) {
        super("A fatura " + id + " não possui saldo para pagamento");
    }
}
