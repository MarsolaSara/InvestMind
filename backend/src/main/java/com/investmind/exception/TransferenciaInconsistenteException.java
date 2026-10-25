package com.investmind.exception;

public class TransferenciaInconsistenteException
        extends RuntimeException {

    public TransferenciaInconsistenteException(Long id) {
        super("Os lançamentos da transferência " + id + " estão inconsistentes");
    }
}
