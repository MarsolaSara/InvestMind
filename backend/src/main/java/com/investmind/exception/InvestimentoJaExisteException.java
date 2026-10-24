package com.investmind.exception;

public class InvestimentoJaExisteException
        extends RuntimeException {

    public InvestimentoJaExisteException(String ticker) {
        super(
                "O investimento "
                        + ticker
                        + " já existe na carteira"
        );
    }
}
