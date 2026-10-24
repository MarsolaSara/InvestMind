package com.investmind.integration.dto;

public class BrapiCotacaoItemDTO {

    private String symbol;
    private BrapiCotacaoDataDTO data;

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public BrapiCotacaoDataDTO getData() {
        return data;
    }

    public void setData(BrapiCotacaoDataDTO data) {
        this.data = data;
    }
}