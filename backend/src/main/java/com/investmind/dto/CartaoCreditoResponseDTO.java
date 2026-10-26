package com.investmind.dto;

import com.investmind.enums.StatusCartao;

import java.math.BigDecimal;

public record CartaoCreditoResponseDTO(
        Long id,
        String nome,
        String instituicao,
        String finalCartao,
        BigDecimal limiteTotal,
        BigDecimal limiteUtilizado,
        BigDecimal limiteDisponivel,
        Integer diaFechamento,
        Integer diaVencimento,
        Long contaPagamentoPadraoId,
        Boolean incluirPatrimonio,
        StatusCartao status
) {
}
