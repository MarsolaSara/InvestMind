package com.investmind.integration.dto;

import java.util.List;

public class BrapiHistoricoSerieDTO {

    private String usedInterval;
    private String usedRange;
    private List<BrapiHistoricoPontoDTO> historicalDataPrice;

    public String getUsedInterval() {
        return usedInterval;
    }

    public void setUsedInterval(String usedInterval) {
        this.usedInterval = usedInterval;
    }

    public String getUsedRange() {
        return usedRange;
    }

    public void setUsedRange(String usedRange) {
        this.usedRange = usedRange;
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
