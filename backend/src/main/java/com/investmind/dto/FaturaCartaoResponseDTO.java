package com.investmind.dto;

import com.investmind.enums.StatusFaturaCartao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record FaturaCartaoResponseDTO(
        Long id,
        Long cartaoId,
        String cartaoNome,
        Integer ano,
        Integer mes,
        LocalDate dataFechamento,
        LocalDate dataVencimento,
        BigDecimal valorTotal,
        StatusFaturaCartao status,
        List<ParcelaCartaoResponseDTO> parcelas
) {
}
