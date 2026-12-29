package com.investmind.repository;

import com.investmind.entity.PagamentoFatura;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PagamentoFaturaRepository
        extends JpaRepository<PagamentoFatura, Long> {

    @EntityGraph(attributePaths = {"fatura", "fatura.cartao", "conta"})
    Optional<PagamentoFatura> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @EntityGraph(attributePaths = {"fatura", "fatura.cartao", "conta"})
    List<PagamentoFatura> findByUsuarioIdOrderByDataPagamentoDescIdDesc(
            Long usuarioId
    );

    @EntityGraph(attributePaths = {"fatura", "fatura.cartao", "conta"})
    Slice<PagamentoFatura> findByUsuarioIdOrderByDataPagamentoDescIdDesc(
            Long usuarioId,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM PagamentoFatura p
            WHERE p.id = :id
              AND p.usuario.id = :usuarioId
            """)
    Optional<PagamentoFatura> buscarPorIdEUsuarioParaAtualizacao(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
    );
}
