package com.investmind.integration.dto;

import java.math.BigDecimal;

public class BrapiCotacaoDataDTO {

    private String shortName;
    private String currency;
    private BigDecimal regularMarketPrice;
    private BigDecimal regularMarketChangePercent;

    public String getShortName() {
        return shortName;
    }

    public void setShortName(String shortName) {
        this.shortName = shortName;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public BigDecimal getRegularMarketPrice() {
        return regularMarketPrice;
    }

    public void setRegularMarketPrice(BigDecimal regularMarketPrice) {
        this.regularMarketPrice = regularMarketPrice;
    }

    public BigDecimal getRegularMarketChangePercent() {
        return regularMarketChangePercent;
    }

    public void setRegularMarketChangePercent(
            BigDecimal regularMarketChangePercent
    ) {
        this.regularMarketChangePercent =
                regularMarketChangePercent;
    }
}
