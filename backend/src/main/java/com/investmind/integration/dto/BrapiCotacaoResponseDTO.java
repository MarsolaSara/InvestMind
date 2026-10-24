package com.investmind.integration.dto;

import java.util.List;

public class BrapiCotacaoResponseDTO {

    private List<BrapiCotacaoItemDTO> results;

    public List<BrapiCotacaoItemDTO> getResults() {
        return results;
    }

    public void setResults(
            List<BrapiCotacaoItemDTO> results
    ) {
        this.results = results;
    }
}
