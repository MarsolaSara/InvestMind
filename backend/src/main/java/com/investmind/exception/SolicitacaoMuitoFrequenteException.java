package com.investmind.exception;

public class SolicitacaoMuitoFrequenteException extends RuntimeException {

    public SolicitacaoMuitoFrequenteException(String mensagem) {
        super(mensagem);
    }
}
