package com.investmind.integration.dto;

import java.util.List;

public class BrapiHistoricoLegadoResponseDTO {

    private List<BrapiHistoricoLegadoItemDTO> results;
    private String requestedAt;

    public List<BrapiHistoricoLegadoItemDTO> getResults() {
        return results;
    }

    public void setResults(List<BrapiHistoricoLegadoItemDTO> results) {
        this.results = results;
    }

    public String getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(String requestedAt) {
        this.requestedAt = requestedAt;
    }
}
