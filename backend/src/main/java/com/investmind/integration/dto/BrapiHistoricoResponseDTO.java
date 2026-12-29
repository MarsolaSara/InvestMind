package com.investmind.integration.dto;

import java.util.List;

public class BrapiHistoricoResponseDTO {

    private List<BrapiHistoricoItemDTO> results;
    private String requestedAt;

    public List<BrapiHistoricoItemDTO> getResults() {
        return results;
    }

    public void setResults(List<BrapiHistoricoItemDTO> results) {
        this.results = results;
    }

    public String getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(String requestedAt) {
        this.requestedAt = requestedAt;
    }
}
