package com.investmind.repository;

import com.investmind.entity.OrcamentoMensal;
import com.investmind.enums.CategoriaFinanceira;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface OrcamentoMensalRepository
        extends JpaRepository<OrcamentoMensal, Long> {

    boolean existsByUsuarioIdAndCategoriaAndAnoAndMesAndAtivoTrue(
            Long usuarioId,
            CategoriaFinanceira categoria,
            Integer ano,
            Integer mes
    );

    List<OrcamentoMensal> findByUsuarioIdAndAnoAndMesAndAtivoTrueOrderByCategoriaAsc(
            Long usuarioId,
            Integer ano,
            Integer mes
    );

    Optional<OrcamentoMensal> findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM OrcamentoMensal o
            WHERE o.id = :id
              AND o.usuario.id = :usuarioId
              AND o.ativo = true
            """)
    Optional<OrcamentoMensal> buscarAtivoPorIdEUsuarioParaAtualizacao(
            @Param("id") Long id,
            @Param("usuarioId") Long usuarioId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM OrcamentoMensal o
            WHERE o.usuario.id = :usuarioId
              AND o.categoria = :categoria
              AND o.ano = :ano
              AND o.mes = :mes
              AND o.ativo = true
            """)
    Optional<OrcamentoMensal> buscarAtivoParaAtualizacao(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") CategoriaFinanceira categoria,
            @Param("ano") Integer ano,
            @Param("mes") Integer mes
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM OrcamentoMensal o
            JOIN FETCH o.usuario u
            WHERE o.ano = :ano
              AND o.mes = :mes
              AND o.ativo = true
              AND u.ativo = true
            ORDER BY o.id
            """)
    List<OrcamentoMensal> buscarAtivosParaAtualizacao(
            @Param("ano") Integer ano,
            @Param("mes") Integer mes
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT o
            FROM OrcamentoMensal o
            JOIN FETCH o.usuario u
            WHERE o.ano = :ano
              AND o.mes = :mes
              AND o.ativo = true
              AND u.ativo = true
              AND o.id > :aposId
            ORDER BY o.id
            """)
    List<OrcamentoMensal> buscarAtivosParaAtualizacaoAposId(
            @Param("ano") Integer ano,
            @Param("mes") Integer mes,
            @Param("aposId") Long aposId,
            Pageable pageable
    );
}
