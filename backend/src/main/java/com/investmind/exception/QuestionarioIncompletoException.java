package com.investmind.exception;

public class QuestionarioIncompletoException extends RuntimeException {

    public QuestionarioIncompletoException() {
        super("Todas as perguntas ativas devem ser respondidas");
    }
}