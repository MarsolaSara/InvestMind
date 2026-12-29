package com.investmind.repository;

import com.investmind.entity.RecorrenciaFinanceira;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecorrenciaFinanceiraRepository
        extends JpaRepository<RecorrenciaFinanceira, Long> {

    @EntityGraph(attributePaths = "conta")
    List<RecorrenciaFinanceira> findByUsuarioIdAndAtivaTrueOrderByDescricaoAsc(
            Long usuarioId
    );

    Optional<RecorrenciaFinanceira> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM RecorrenciaFinanceira r
            WHERE r.ativa = true
              AND r.usuario.ativo = true
              AND r.proximaDataGeracao <= :data
            ORDER BY r.proximaDataGeracao, r.id
            """)
    List<RecorrenciaFinanceira> buscarPendentesParaAtualizacao(
            @Param("data") LocalDate data
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT r
            FROM RecorrenciaFinanceira r
            JOIN FETCH r.usuario u
            JOIN FETCH r.conta
            WHERE r.ativa = true
              AND u.ativo = true
              AND r.proximaDataGeracao <= :data
              AND r.id > :aposId
            ORDER BY r.id
            """)
    List<RecorrenciaFinanceira> buscarPendentesParaAtualizacaoAposId(
            @Param("data") LocalDate data,
            @Param("aposId") Long aposId,
            Pageable pageable
    );
}
