package com.investmind.repository;

import com.investmind.entity.FaturaCartao;
import com.investmind.enums.StatusFaturaCartao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FaturaCartaoRepository
        extends JpaRepository<FaturaCartao, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f
            FROM FaturaCartao f
            WHERE f.cartao.id = :cartaoId
              AND f.ano = :ano
              AND f.mes = :mes
            """)
    Optional<FaturaCartao> buscarPorCartaoECompetenciaParaAtualizacao(
            @Param("cartaoId") Long cartaoId,
            @Param("ano") Integer ano,
            @Param("mes") Integer mes
    );

    @EntityGraph(attributePaths = "cartao")
    Optional<FaturaCartao> findByIdAndCartaoUsuarioId(
            Long id,
            Long usuarioId
    );

    @Query("""
            SELECT f.cartao.id
            FROM FaturaCartao f
            WHERE f.id = :id
              AND f.cartao.usuario.id = :usuarioId
            """)
    Optional<Long> buscarCartaoIdDaFaturaDoUsuario(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f
            FROM FaturaCartao f
            WHERE f.id = :id
              AND f.cartao.usuario.id = :usuarioId
            """)
    Optional<FaturaCartao> buscarPorIdEUsuarioParaAtualizacao(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
    );

    @EntityGraph(attributePaths = "cartao")
    List<FaturaCartao> findByCartaoUsuarioIdOrderByAnoDescMesDesc(
            Long usuarioId
    );

    @EntityGraph(attributePaths = "cartao")
    Slice<FaturaCartao> findByCartaoUsuarioIdOrderByAnoDescMesDescIdDesc(
            Long usuarioId,
            Pageable pageable
    );

    long countByCartaoUsuarioIdAndStatusNot(
            Long usuarioId,
            StatusFaturaCartao status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f
            FROM FaturaCartao f
            WHERE f.status = :status
              AND f.dataFechamento < :data
            """)
    List<FaturaCartao> buscarAbertasParaFechamento(
            @Param("status") StatusFaturaCartao status,
            @Param("data") LocalDate data
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT f
            FROM FaturaCartao f
            WHERE f.status = :status
              AND f.dataFechamento < :data
              AND f.id > :aposId
            ORDER BY f.id
            """)
    List<FaturaCartao> buscarAbertasParaFechamentoAposId(
            @Param("status") StatusFaturaCartao status,
            @Param("data") LocalDate data,
            @Param("aposId") Long aposId,
            Pageable pageable
    );
}
