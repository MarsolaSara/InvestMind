package com.investmind.exception;

public class PerguntaRespondidaMaisDeUmaVezException
        extends RuntimeException {

    public PerguntaRespondidaMaisDeUmaVezException(Long perguntaId) {
        super(
                "A pergunta com id "
                        + perguntaId
                        + " foi respondida mais de uma vez"
        );
    }
}