package com.investmind.exception;

public class ServicoMercadoIndisponivelException
        extends RuntimeException {

    private final boolean permiteAlternativa;

    public ServicoMercadoIndisponivelException(
            String mensagem
    ) {
        this(mensagem, false);
    }

    public ServicoMercadoIndisponivelException(String mensagem, boolean permiteAlternativa) {
        super(mensagem);
        this.permiteAlternativa = permiteAlternativa;
    }

    public boolean permiteAlternativa() {
        return permiteAlternativa;
    }
}
