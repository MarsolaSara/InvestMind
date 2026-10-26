package com.investmind.exception;

public class FaturaJaPagaException extends RuntimeException {
    public FaturaJaPagaException(Long id) {
        super("A fatura " + id + " já foi paga e não aceita novas parcelas");
    }
}
