package com.investmind.exception;

public class PagamentoFaturaInconsistenteException extends RuntimeException {
    public PagamentoFaturaInconsistenteException(Long id) {
        super("A operação de pagamento possui dados inconsistentes (referência: "
                + id + ")");
    }
}
