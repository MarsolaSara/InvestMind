package com.investmind.repository;

import com.investmind.entity.Movimentacao;
import com.investmind.enums.TipoMovimentacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MovimentacaoRepository
        extends JpaRepository<Movimentacao, Long> {

    @EntityGraph(attributePaths = "conta")
    List<Movimentacao>
    findByInvestimentoIdOrderByDataMovimentacaoDesc(
            Long investimentoId
    );

    List<Movimentacao> findByInvestimentoUsuarioId(
            Long usuarioId
    );

    List<Movimentacao>
    findByInvestimentoUsuarioIdAndTipoAndDataMovimentacaoBetween(
            Long usuarioId,
            TipoMovimentacao tipo,
            LocalDateTime inicio,
            LocalDateTime fim
    );

    @EntityGraph(attributePaths = "conta")
    Slice<Movimentacao>
    findByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(
            Long investimentoId,
            Pageable pageable
    );

    Optional<Movimentacao> findTopByInvestimentoIdOrderByDataMovimentacaoDescIdDesc(
            Long investimentoId
    );

    @EntityGraph(attributePaths = "conta")
    Optional<Movimentacao> findByInvestimentoIdAndChaveIdempotencia(
            Long investimentoId,
            String chaveIdempotencia
    );

    @Query("""
            SELECT COALESCE(SUM(ROUND(m.lucroRealizado, 2)), 0)
            FROM Movimentacao m
            WHERE m.investimento.usuario.id = :usuarioId
            """)
    BigDecimal somarLucroRealizadoPorUsuario(
            @Param("usuarioId") Long usuarioId
    );
}
