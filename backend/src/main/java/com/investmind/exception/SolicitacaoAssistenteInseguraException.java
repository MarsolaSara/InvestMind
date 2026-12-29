package com.investmind.exception;

public class SolicitacaoAssistenteInseguraException extends RuntimeException {

    public SolicitacaoAssistenteInseguraException() {
        super(
                "A pergunta contém instruções que não podem ser processadas "
                        + "com segurança"
        );
    }
}
