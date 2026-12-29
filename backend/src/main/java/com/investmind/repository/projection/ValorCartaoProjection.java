package com.investmind.repository.projection;

import java.math.BigDecimal;

public interface ValorCartaoProjection {

    Long getCartaoId();

    BigDecimal getValor();
}
