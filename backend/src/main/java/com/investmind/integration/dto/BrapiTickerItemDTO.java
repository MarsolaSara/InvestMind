package com.investmind.integration.dto;

public class BrapiTickerItemDTO {

    private String symbol;
    private String name;
    private String longName;
    private String assetType;
    private String subType;
    private String currency;
    private String sector;
    private String subsector;
    private boolean isActive;
    private BrapiTickerQuoteDTO quote;

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLongName() {
        return longName;
    }

    public void setLongName(String longName) {
        this.longName = longName;
    }

    public String getAssetType() {
        return assetType;
    }

    public void setAssetType(String assetType) {
        this.assetType = assetType;
    }

    public String getSubType() {
        return subType;
    }

    public void setSubType(String subType) {
        this.subType = subType;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getSector() {
        return sector;
    }

    public void setSector(String sector) {
        this.sector = sector;
    }

    public String getSubsector() {
        return subsector;
    }

    public void setSubsector(String subsector) {
        this.subsector = subsector;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setIsActive(boolean active) {
        isActive = active;
    }

    public BrapiTickerQuoteDTO getQuote() {
        return quote;
    }

    public void setQuote(BrapiTickerQuoteDTO quote) {
        this.quote = quote;
    }
}
