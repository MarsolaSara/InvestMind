package com.investmind.exception;

public class ContaFinanceiraJaExisteException
        extends RuntimeException {

    public ContaFinanceiraJaExisteException(String nome) {
        super("Já existe uma conta com o nome: " + nome);
    }
}
