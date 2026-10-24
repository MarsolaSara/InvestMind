package com.investmind.exception;

public class ServicoMercadoIndisponivelException
        extends RuntimeException {

    public ServicoMercadoIndisponivelException(
            String mensagem
    ) {
        super(mensagem);
    }
}