package com.investmind.repository;

import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import com.investmind.repository.projection.ConsumoCategoriaUsuarioProjection;
import com.investmind.repository.projection.SaldoContaProjection;
import com.investmind.repository.projection.ValorTipoLancamentoProjection;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LancamentoFinanceiroRepository
        extends JpaRepository<LancamentoFinanceiro, Long> {

    @EntityGraph(attributePaths = "conta")
    List<LancamentoFinanceiro>
    findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
            Long usuarioId,
            StatusLancamento status,
            LocalDate inicio,
            LocalDate fim
    );

    @EntityGraph(attributePaths = "conta")
    Slice<LancamentoFinanceiro>
    findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDescIdDesc(
            Long usuarioId,
            StatusLancamento status,
            LocalDate inicio,
            LocalDate fim,
            Pageable pageable
    );

    Optional<LancamentoFinanceiro>
    findByIdAndUsuarioId(
            Long id,
            Long usuarioId
    );

    List<LancamentoFinanceiro> findByTransferenciaIdAndStatusNot(
            Long transferenciaId,
            StatusLancamento status
    );

    Optional<LancamentoFinanceiro> findByPagamentoFaturaIdAndStatusNot(
            Long pagamentoFaturaId,
            StatusLancamento status
    );

    boolean existsByOrigemAndReferenciaExterna(
            OrigemLancamento origem,
            String referenciaExterna
    );

    boolean existsByRecorrenciaIdAndDataLancamento(
            Long recorrenciaId,
            LocalDate dataLancamento
    );

    @Query("""
            SELECT COALESCE(SUM(l.valor), 0)
            FROM LancamentoFinanceiro l
            WHERE l.conta.id = :contaId
              AND l.status = :status
              AND l.tipo IN :tipos
              AND l.dataLancamento BETWEEN :inicio AND :fim
            """)
    BigDecimal somarPorContaETiposNoPeriodo(
            @Param("contaId") Long contaId,
            @Param("status") StatusLancamento status,
            @Param("tipos") Collection<TipoLancamento> tipos,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT l.conta.id AS contaId,
                   COALESCE(SUM(
                       CASE
                           WHEN l.tipo IN :tiposCredito THEN l.valor
                           ELSE 0 - l.valor
                       END
                   ), 0) AS saldoMovimentacoes
            FROM LancamentoFinanceiro l
            WHERE l.conta.id IN :contaIds
              AND l.status = :status
              AND l.tipo IN :tiposSaldo
              AND l.dataLancamento BETWEEN l.conta.dataSaldoInicial AND :ate
            GROUP BY l.conta.id
            """)
    List<SaldoContaProjection> resumirSaldosPorContas(
            @Param("contaIds") Collection<Long> contaIds,
            @Param("status") StatusLancamento status,
            @Param("tiposCredito") Collection<TipoLancamento> tiposCredito,
            @Param("tiposSaldo") Collection<TipoLancamento> tiposSaldo,
            @Param("ate") LocalDate ate
    );

    @Query("""
            SELECT l.tipo AS tipo,
                   COALESCE(SUM(l.valor), 0) AS valor
            FROM LancamentoFinanceiro l
            WHERE l.usuario.id = :usuarioId
              AND l.status = :status
              AND l.tipo IN :tipos
              AND l.dataLancamento BETWEEN :inicio AND :fim
            GROUP BY l.tipo
            """)
    List<ValorTipoLancamentoProjection> resumirPorTiposNoPeriodo(
            @Param("usuarioId") Long usuarioId,
            @Param("status") StatusLancamento status,
            @Param("tipos") Collection<TipoLancamento> tipos,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT l.usuario.id AS usuarioId,
                   l.categoria AS categoria,
                   COALESCE(SUM(l.valor), 0) AS valor
            FROM LancamentoFinanceiro l
            WHERE l.usuario.id IN :usuarioIds
              AND l.tipo = :tipo
              AND l.status = :status
              AND l.dataLancamento BETWEEN :inicio AND :fim
            GROUP BY l.usuario.id, l.categoria
            """)
    List<ConsumoCategoriaUsuarioProjection> resumirDespesasPorUsuariosECategorias(
            @Param("usuarioIds") Collection<Long> usuarioIds,
            @Param("tipo") TipoLancamento tipo,
            @Param("status") StatusLancamento status,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT COALESCE(SUM(l.valor), 0)
            FROM LancamentoFinanceiro l
            WHERE l.usuario.id = :usuarioId
              AND l.categoria = :categoria
              AND l.tipo = :tipo
              AND l.status = :status
              AND l.dataLancamento BETWEEN :inicio AND :fim
            """)
    BigDecimal somarPorUsuarioCategoriaTipoEPeriodo(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") CategoriaFinanceira categoria,
            @Param("tipo") TipoLancamento tipo,
            @Param("status") StatusLancamento status,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );
}
