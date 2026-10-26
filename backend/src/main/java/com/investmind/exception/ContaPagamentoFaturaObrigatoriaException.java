package com.investmind.exception;

public class ContaPagamentoFaturaObrigatoriaException extends RuntimeException {
    public ContaPagamentoFaturaObrigatoriaException() {
        super("Informe uma conta para pagar a fatura ou configure uma conta padrão no cartão");
    }
}
