package com.investmind.exception;

public class InvestimentoComSaldoException extends RuntimeException {
    public InvestimentoComSaldoException() {
        super("O investimento só pode ser excluído quando a posição estiver zerada");
    }
}
