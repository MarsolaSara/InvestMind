package com.investmind.integration.dto;

import java.util.List;

public class BrapiCotacaoResponseDTO {

    private List<BrapiCotacaoItemDTO> results;
    private String requestedAt;

    public List<BrapiCotacaoItemDTO> getResults() {
        return results;
    }

    public void setResults(
            List<BrapiCotacaoItemDTO> results
    ) {
        this.results = results;
    }

    public String getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(String requestedAt) {
        this.requestedAt = requestedAt;
    }
}
