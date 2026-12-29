package com.investmind.repository.projection;

import com.investmind.enums.TipoLancamento;

import java.math.BigDecimal;

public interface ValorTipoLancamentoProjection {

    TipoLancamento getTipo();

    BigDecimal getValor();
}
