package com.investmind.exception;

import java.math.BigDecimal;

public class ContaFinanceiraComSaldoException extends RuntimeException {

    public ContaFinanceiraComSaldoException(BigDecimal saldo) {
        super(
                "Transfira ou ajuste o saldo de R$ "
                        + saldo.abs().toPlainString()
                        + " antes de desativar a conta"
        );
    }
}
