package com.investmind.dto;

import java.util.List;

public record MercadoBuscaResponseDTO(
        List<MercadoAtivoResumoDTO> resultados,
        String atualizadoEm
) {
}
