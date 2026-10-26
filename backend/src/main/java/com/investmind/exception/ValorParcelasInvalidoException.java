package com.investmind.exception;

public class ValorParcelasInvalidoException extends RuntimeException {
    public ValorParcelasInvalidoException() {
        super("O valor total é insuficiente para a quantidade de parcelas");
    }
}
