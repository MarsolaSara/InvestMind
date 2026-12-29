package com.investmind.service;

public record ResultadoLoteProcessamento(
        long ultimoId,
        int itensProcessados,
        int resultados
) {

    public static ResultadoLoteProcessamento vazio(long ultimoId) {
        return new ResultadoLoteProcessamento(ultimoId, 0, 0);
    }
}
