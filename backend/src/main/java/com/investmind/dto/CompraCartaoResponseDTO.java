package com.investmind.dto;

import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusCompraCartao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CompraCartaoResponseDTO(
        Long id,
        Long cartaoId,
        String cartaoNome,
        String descricao,
        CategoriaFinanceira categoria,
        BigDecimal valorTotal,
        LocalDate dataCompra,
        Integer quantidadeParcelas,
        StatusCompraCartao status,
        List<ParcelaCartaoResponseDTO> parcelas
) {
}
