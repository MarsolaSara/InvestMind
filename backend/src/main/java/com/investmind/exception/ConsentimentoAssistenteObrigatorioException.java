package com.investmind.exception;

public class ConsentimentoAssistenteObrigatorioException
        extends RuntimeException {

    public ConsentimentoAssistenteObrigatorioException() {
        super("Aceite os termos do assistente antes de analisar seus dados");
    }
}
