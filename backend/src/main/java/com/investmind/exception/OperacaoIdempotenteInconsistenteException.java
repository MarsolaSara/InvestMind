package com.investmind.exception;

public class OperacaoIdempotenteInconsistenteException
        extends RuntimeException {

    public OperacaoIdempotenteInconsistenteException() {
        super(
                "A chave de idempotência já foi usada com dados diferentes"
        );
    }
}
