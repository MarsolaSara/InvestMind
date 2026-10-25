package com.investmind.exception;

public class TipoRecorrenciaInvalidoException
        extends RuntimeException {

    public TipoRecorrenciaInvalidoException() {
        super("A recorrência deve ser do tipo receita ou despesa");
    }
}
