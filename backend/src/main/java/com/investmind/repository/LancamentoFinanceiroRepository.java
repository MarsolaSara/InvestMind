package com.investmind.repository;

import com.investmind.entity.LancamentoFinanceiro;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.OrigemLancamento;
import com.investmind.enums.StatusLancamento;
import com.investmind.enums.TipoLancamento;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface LancamentoFinanceiroRepository
        extends JpaRepository<LancamentoFinanceiro, Long> {

    List<LancamentoFinanceiro>
    findByUsuarioIdAndStatusNotAndDataLancamentoBetweenOrderByDataLancamentoDesc(
            Long usuarioId,
            StatusLancamento status,
            LocalDate inicio,
            LocalDate fim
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
