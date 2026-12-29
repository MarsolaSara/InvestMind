package com.investmind.integration.dto;

import java.util.List;

public class BrapiHistoricoLegadoItemDTO {

    private String symbol;
    private List<BrapiHistoricoPontoDTO> historicalDataPrice;

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public List<BrapiHistoricoPontoDTO> getHistoricalDataPrice() {
        return historicalDataPrice;
    }

    public void setHistoricalDataPrice(
            List<BrapiHistoricoPontoDTO> historicalDataPrice
    ) {
        this.historicalDataPrice = historicalDataPrice;
    }
}
