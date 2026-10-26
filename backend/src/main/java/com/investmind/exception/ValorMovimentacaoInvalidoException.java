package com.investmind.exception;

public class ValorMovimentacaoInvalidoException extends RuntimeException {
    public ValorMovimentacaoInvalidoException() {
        super("O valor financeiro da movimentação deve ser de pelo menos R$ 0,01");
    }
}
