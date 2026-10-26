package com.investmind.repository;

import com.investmind.entity.CompraCartao;
import com.investmind.enums.StatusCompraCartao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CompraCartaoRepository
        extends JpaRepository<CompraCartao, Long> {

    List<CompraCartao> findByCartaoIdAndStatusNotOrderByDataCompraDesc(
            Long cartaoId,
            StatusCompraCartao status
    );

    Optional<CompraCartao> findByIdAndCartaoUsuarioId(
            Long id,
            Long usuarioId
    );
}
