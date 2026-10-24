package com.investmind.exception;

public class CategoriaIncompativelException
        extends RuntimeException {

    public CategoriaIncompativelException() {
        super("A categoria informada não é compatível com o tipo do lançamento");
    }
}
