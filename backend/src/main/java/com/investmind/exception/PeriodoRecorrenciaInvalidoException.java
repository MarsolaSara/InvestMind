package com.investmind.exception;

public class PeriodoRecorrenciaInvalidoException
        extends RuntimeException {

    public PeriodoRecorrenciaInvalidoException() {
        super("A data final da recorrência não pode ser anterior à data inicial");
    }
}
