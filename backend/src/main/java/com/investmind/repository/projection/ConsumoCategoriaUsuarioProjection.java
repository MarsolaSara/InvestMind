package com.investmind.repository.projection;

import com.investmind.enums.CategoriaFinanceira;

import java.math.BigDecimal;

public interface ConsumoCategoriaUsuarioProjection {

    Long getUsuarioId();

    CategoriaFinanceira getCategoria();

    BigDecimal getValor();
}
