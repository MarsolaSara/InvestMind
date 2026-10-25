package com.investmind.exception;

public class ContasTransferenciaIguaisException
        extends RuntimeException {

    public ContasTransferenciaIguaisException() {
        super("As contas de origem e destino devem ser diferentes");
    }
}
