package com.investmind.exception;

public class TipoLancamentoManualInvalidoException
        extends RuntimeException {

    public TipoLancamentoManualInvalidoException() {
        super("Apenas receitas e despesas podem ser cadastradas manualmente");
    }
}
