package com.investmind.dto;

import java.time.LocalDateTime;
import java.util.List;

public record AssistenteResumoDTO(
        LocalDateTime geradoEm,
        AssistenteIndicadoresDTO indicadores,
        List<AssistenteInsightDTO> insights,
        String aviso
) {
}
