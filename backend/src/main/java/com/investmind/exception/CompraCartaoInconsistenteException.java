package com.investmind.exception;

public class CompraCartaoInconsistenteException extends RuntimeException {
    public CompraCartaoInconsistenteException(Long id) {
        super("As parcelas da compra " + id + " estão inconsistentes");
    }
}
