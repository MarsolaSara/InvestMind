package com.investmind.exception;

public class MovimentacaoRetroativaNaoPermitidaException
        extends RuntimeException {

    public MovimentacaoRetroativaNaoPermitidaException() {
        super("A movimentação não pode ser anterior à última movimentação do ativo");
    }
}
