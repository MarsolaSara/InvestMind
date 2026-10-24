package com.investmind.exception;

public class BrapiNaoAutorizadoException
        extends RuntimeException {

    public BrapiNaoAutorizadoException() {
        super(
                "Não foi possível autenticar no serviço de cotações"
        );
    }
}