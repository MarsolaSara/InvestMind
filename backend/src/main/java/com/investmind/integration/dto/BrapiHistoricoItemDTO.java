package com.investmind.integration.dto;

public class BrapiHistoricoItemDTO {

    private String requestedSymbol;
    private String symbol;
    private boolean changed;
    private BrapiHistoricoSerieDTO data;

    public String getRequestedSymbol() {
        return requestedSymbol;
    }

    public void setRequestedSymbol(String requestedSymbol) {
        this.requestedSymbol = requestedSymbol;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public boolean isChanged() {
        return changed;
    }

    public void setChanged(boolean changed) {
        this.changed = changed;
    }

    public BrapiHistoricoSerieDTO getData() {
        return data;
    }

    public void setData(BrapiHistoricoSerieDTO data) {
        this.data = data;
    }
}
