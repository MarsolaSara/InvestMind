package com.investmind.exception;

public class CompraComParcelaPagaException extends RuntimeException {
    public CompraComParcelaPagaException(Long id) {
        super("A compra " + id + " possui parcela paga e não pode ser cancelada");
    }
}
