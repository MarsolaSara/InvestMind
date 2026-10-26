package com.investmind.exception;

public class PagamentoFaturaNaoEncontradoException extends RuntimeException {
    public PagamentoFaturaNaoEncontradoException(Long id) {
        super("Pagamento de fatura não encontrado: " + id);
    }
}
