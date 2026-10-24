package com.investmind.exception;

public class TickerNaoEncontradoException extends RuntimeException {

    public TickerNaoEncontradoException(String ticker) {
        super("Ticker não encontrado: " + ticker);
    }
}