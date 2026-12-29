package com.investmind.repository;

import com.investmind.entity.CompraCartao;
import com.investmind.enums.StatusCompraCartao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;

import java.util.List;
import java.util.Optional;

public interface CompraCartaoRepository
        extends JpaRepository<CompraCartao, Long> {

    @EntityGraph(attributePaths = "cartao")
    List<CompraCartao> findByCartaoIdAndStatusNotOrderByDataCompraDesc(
            Long cartaoId,
            StatusCompraCartao status
    );

    @EntityGraph(attributePaths = "cartao")
    Slice<CompraCartao>
    findByCartaoIdAndStatusNotOrderByDataCompraDescIdDesc(
            Long cartaoId,
            StatusCompraCartao status,
            Pageable pageable
    );

    @EntityGraph(attributePaths = "cartao")
    Slice<CompraCartao>
    findByCartaoUsuarioIdAndStatusNotOrderByDataCompraDescIdDesc(
            Long usuarioId,
            StatusCompraCartao status,
            Pageable pageable
    );

    Optional<CompraCartao> findByIdAndCartaoUsuarioId(
            Long id,
            Long usuarioId
    );
}
