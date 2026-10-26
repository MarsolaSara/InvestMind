package com.investmind.dto;

import com.investmind.enums.StatusPagamentoFatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PagamentoFaturaResponseDTO(
        Long id,
        Long faturaId,
        Long cartaoId,
        String cartaoNome,
        Long contaId,
        String contaNome,
        BigDecimal valor,
        LocalDate dataPagamento,
        StatusPagamentoFatura status,
        LocalDateTime dataCriacao,
        LocalDateTime dataCancelamento
) {
}
