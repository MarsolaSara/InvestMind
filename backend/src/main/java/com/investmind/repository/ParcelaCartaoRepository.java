package com.investmind.repository;

import com.investmind.entity.ParcelaCartao;
import com.investmind.enums.CategoriaFinanceira;
import com.investmind.enums.StatusFaturaCartao;
import com.investmind.enums.StatusParcelaCartao;
import com.investmind.repository.projection.ConsumoCategoriaUsuarioProjection;
import com.investmind.repository.projection.ValorCartaoProjection;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface ParcelaCartaoRepository
        extends JpaRepository<ParcelaCartao, Long> {

    List<ParcelaCartao> findByCompraIdOrderByNumeroParcela(
            Long compraId
    );

    List<ParcelaCartao> findByFaturaIdAndStatusNotOrderByNumeroParcela(
            Long faturaId,
            StatusParcelaCartao status
    );

    @Query("""
            SELECT p
            FROM ParcelaCartao p
            JOIN FETCH p.fatura fatura
            WHERE fatura.id IN :faturaIds
              AND p.status <> :statusCancelado
            ORDER BY fatura.id, p.numeroParcela
            """)
    List<ParcelaCartao> buscarAtivasPorFaturas(
            @Param("faturaIds") Collection<Long> faturaIds,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado
    );

    @Query("""
            SELECT p
            FROM ParcelaCartao p
            JOIN FETCH p.fatura
            WHERE p.compra.id IN :compraIds
            ORDER BY p.compra.id, p.numeroParcela
            """)
    List<ParcelaCartao> buscarPorCompras(
            @Param("compraIds") Collection<Long> compraIds
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT p
            FROM ParcelaCartao p
            WHERE p.fatura.id = :faturaId
              AND p.status <> :statusCancelado
            ORDER BY p.id
            """)
    List<ParcelaCartao> buscarAtivasDaFaturaParaAtualizacao(
            @Param("faturaId") Long faturaId,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado
    );

    boolean existsByCompraIdAndStatus(
            Long compraId,
            StatusParcelaCartao status
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.cartao.id = :cartaoId
              AND p.status IN :status
            """)
    BigDecimal somarLimiteUtilizado(
            @Param("cartaoId") Long cartaoId,
            @Param("status") Collection<StatusParcelaCartao> status
    );

    @Query("""
            SELECT p.cartao.id AS cartaoId,
                   COALESCE(SUM(p.valor), 0) AS valor
            FROM ParcelaCartao p
            WHERE p.cartao.id IN :cartaoIds
              AND p.status IN :status
            GROUP BY p.cartao.id
            """)
    List<ValorCartaoProjection> somarLimiteUtilizadoPorCartoes(
            @Param("cartaoIds") Collection<Long> cartaoIds,
            @Param("status") Collection<StatusParcelaCartao> status
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.fatura.id = :faturaId
              AND p.status <> :statusCancelado
            """)
    BigDecimal somarTotalFatura(
            @Param("faturaId") Long faturaId,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.fatura.cartao.usuario.id = :usuarioId
              AND p.fatura.status <> :statusPago
              AND p.status <> :statusCancelado
            """)
    BigDecimal somarParcelasDeFaturasEmAberto(
            @Param("usuarioId") Long usuarioId,
            @Param("statusPago") StatusFaturaCartao statusPago,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.cartao.usuario.id = :usuarioId
              AND p.compra.categoria = :categoria
              AND p.status <> :statusCancelado
              AND p.dataVencimento BETWEEN :inicio AND :fim
            """)
    BigDecimal somarPorUsuarioCategoriaEVencimento(
            @Param("usuarioId") Long usuarioId,
            @Param("categoria") CategoriaFinanceira categoria,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.cartao.usuario.id = :usuarioId
              AND p.status <> :statusCancelado
              AND p.dataVencimento BETWEEN :inicio AND :fim
            """)
    BigDecimal somarPorUsuarioEVencimento(
            @Param("usuarioId") Long usuarioId,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT p.cartao.usuario.id AS usuarioId,
                   p.compra.categoria AS categoria,
                   COALESCE(SUM(p.valor), 0) AS valor
            FROM ParcelaCartao p
            WHERE p.cartao.usuario.id IN :usuarioIds
              AND p.status <> :statusCancelado
              AND p.dataVencimento BETWEEN :inicio AND :fim
            GROUP BY p.cartao.usuario.id, p.compra.categoria
            """)
    List<ConsumoCategoriaUsuarioProjection> resumirPorUsuariosCategoriasEVencimento(
            @Param("usuarioIds") Collection<Long> usuarioIds,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT p
            FROM ParcelaCartao p
            JOIN FETCH p.compra compra
            WHERE p.cartao.usuario.id = :usuarioId
              AND p.status <> :statusCancelado
              AND p.dataVencimento BETWEEN :inicio AND :fim
            ORDER BY p.dataVencimento DESC, p.id DESC
            """)
    List<ParcelaCartao> buscarPorUsuarioEVencimento(
            @Param("usuarioId") Long usuarioId,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado,
            @Param("inicio") LocalDate inicio,
            @Param("fim") LocalDate fim
    );

    @Query("""
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.cartao.usuario.id = :usuarioId
              AND p.cartao.incluirPatrimonio = true
              AND p.status = :statusParcela
              AND p.fatura.status IN :statusFaturas
            """)
    BigDecimal somarDividaPatrimonialDoUsuario(
            @Param("usuarioId") Long usuarioId,
            @Param("statusParcela") StatusParcelaCartao statusParcela,
            @Param("statusFaturas") Collection<StatusFaturaCartao> statusFaturas
    );
}
