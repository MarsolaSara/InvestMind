package com.investmind.exception;

public class RespostaQuestionarioInvalidaException
        extends RuntimeException {

    public RespostaQuestionarioInvalidaException(
            Long alternativaId
    ) {
        super(
                "A alternativa " + alternativaId
                        + " não pertence ao questionário ativo"
        );
    }
}
