package com.investmind.exception;

public class DataPagamentoFaturaInvalidaException extends RuntimeException {
    public DataPagamentoFaturaInvalidaException() {
        super("A data de pagamento deve ser posterior ao fechamento e não pode estar no futuro");
    }
}
