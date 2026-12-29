package com.investmind.integration.dto;

import java.math.BigDecimal;

public class BrapiCotacaoDataDTO {

    private String shortName;
    private String longName;
    private String currency;
    private BigDecimal regularMarketPrice;
    private BigDecimal regularMarketDayHigh;
    private BigDecimal regularMarketDayLow;
    private BigDecimal regularMarketChange;
    private BigDecimal regularMarketChangePercent;
    private String regularMarketTime;
    private BigDecimal marketCap;
    private Long regularMarketVolume;
    private BigDecimal regularMarketPreviousClose;
    private BigDecimal regularMarketOpen;
    private BigDecimal fiftyTwoWeekLow;
    private BigDecimal fiftyTwoWeekHigh;
    private String logourl;

    public String getShortName() {
        return shortName;
    }

    public void setShortName(String shortName) {
        this.shortName = shortName;
    }

    public String getLongName() {
        return longName;
    }

    public void setLongName(String longName) {
        this.longName = longName;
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

    public BigDecimal getRegularMarketDayHigh() {
        return regularMarketDayHigh;
    }

    public void setRegularMarketDayHigh(BigDecimal regularMarketDayHigh) {
        this.regularMarketDayHigh = regularMarketDayHigh;
    }

    public BigDecimal getRegularMarketDayLow() {
        return regularMarketDayLow;
    }

    public void setRegularMarketDayLow(BigDecimal regularMarketDayLow) {
        this.regularMarketDayLow = regularMarketDayLow;
    }

    public BigDecimal getRegularMarketChange() {
        return regularMarketChange;
    }

    public void setRegularMarketChange(BigDecimal regularMarketChange) {
        this.regularMarketChange = regularMarketChange;
    }

    public BigDecimal getRegularMarketChangePercent() {
        return regularMarketChangePercent;
    }

    public void setRegularMarketChangePercent(
            BigDecimal regularMarketChangePercent
    ) {
        this.regularMarketChangePercent = regularMarketChangePercent;
    }

    public String getRegularMarketTime() {
        return regularMarketTime;
    }

    public void setRegularMarketTime(String regularMarketTime) {
        this.regularMarketTime = regularMarketTime;
    }

    public BigDecimal getMarketCap() {
        return marketCap;
    }

    public void setMarketCap(BigDecimal marketCap) {
        this.marketCap = marketCap;
    }

    public Long getRegularMarketVolume() {
        return regularMarketVolume;
    }

    public void setRegularMarketVolume(Long regularMarketVolume) {
        this.regularMarketVolume = regularMarketVolume;
    }

    public BigDecimal getRegularMarketPreviousClose() {
        return regularMarketPreviousClose;
    }

    public void setRegularMarketPreviousClose(BigDecimal regularMarketPreviousClose) {
        this.regularMarketPreviousClose = regularMarketPreviousClose;
    }

    public BigDecimal getRegularMarketOpen() {
        return regularMarketOpen;
    }

    public void setRegularMarketOpen(BigDecimal regularMarketOpen) {
        this.regularMarketOpen = regularMarketOpen;
    }

    public BigDecimal getFiftyTwoWeekLow() {
        return fiftyTwoWeekLow;
    }

    public void setFiftyTwoWeekLow(BigDecimal fiftyTwoWeekLow) {
        this.fiftyTwoWeekLow = fiftyTwoWeekLow;
    }

    public BigDecimal getFiftyTwoWeekHigh() {
        return fiftyTwoWeekHigh;
    }

    public void setFiftyTwoWeekHigh(BigDecimal fiftyTwoWeekHigh) {
        this.fiftyTwoWeekHigh = fiftyTwoWeekHigh;
    }

    public String getLogourl() {
        return logourl;
    }

    public void setLogourl(String logourl) {
        this.logourl = logourl;
    }
}
