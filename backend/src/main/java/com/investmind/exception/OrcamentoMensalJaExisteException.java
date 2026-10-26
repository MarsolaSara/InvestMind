package com.investmind.exception;

import com.investmind.enums.CategoriaFinanceira;

public class OrcamentoMensalJaExisteException extends RuntimeException {
    public OrcamentoMensalJaExisteException(
            CategoriaFinanceira categoria,
            int ano,
            int mes
    ) {
        super("Já existe orçamento ativo para " + categoria
                + " em " + mes + "/" + ano);
    }
}
