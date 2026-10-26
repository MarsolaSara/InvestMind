package com.investmind.exception;

public class LancamentoGerenciadoNaoPodeSerExcluidoException
        extends RuntimeException {

    public LancamentoGerenciadoNaoPodeSerExcluidoException() {
        super("Lançamentos automáticos devem ser cancelados pelo recurso que os originou");
    }
}
