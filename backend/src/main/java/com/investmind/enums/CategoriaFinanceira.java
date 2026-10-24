package com.investmind.enums;

public enum CategoriaFinanceira {
    SALARIO,
    FREELANCE,
    BONUS,
    OUTRA_RECEITA,

    MORADIA,
    ALIMENTACAO,
    MERCADO,
    CARTAO,
    FARMACIA,
    TRANSPORTE,
    EDUCACAO,
    LAZER,
    ASSINATURAS,
    CONTAS,
    SAUDE,
    ROUPAS,
    OUTRA_DESPESA;

    public boolean compativelCom(TipoLancamento tipo) {
        return switch (tipo) {
            case RECEITA -> switch (this) {
                case SALARIO, FREELANCE, BONUS, OUTRA_RECEITA -> true;
                default -> false;
            };
            case DESPESA -> switch (this) {
                case MORADIA, ALIMENTACAO, MERCADO, CARTAO,
                     FARMACIA, TRANSPORTE, EDUCACAO, LAZER,
                     ASSINATURAS, CONTAS, SAUDE, ROUPAS,
                     OUTRA_DESPESA -> true;
                default -> false;
            };
            default -> false;
        };
    }
}
