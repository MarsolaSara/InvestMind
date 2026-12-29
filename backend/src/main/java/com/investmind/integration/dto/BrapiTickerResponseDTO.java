package com.investmind.integration.dto;

import java.util.List;

public class BrapiTickerResponseDTO {

    private List<BrapiTickerItemDTO> results;
    private String requestedAt;

    public List<BrapiTickerItemDTO> getResults() {
        return results;
    }

    public void setResults(List<BrapiTickerItemDTO> results) {
        this.results = results;
    }

    public String getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(String requestedAt) {
        this.requestedAt = requestedAt;
    }
}
