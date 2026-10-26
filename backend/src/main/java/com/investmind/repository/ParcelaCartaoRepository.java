package com.investmind.repository;

import com.investmind.entity.ParcelaCartao;
import com.investmind.enums.StatusParcelaCartao;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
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
            SELECT COALESCE(SUM(p.valor), 0)
            FROM ParcelaCartao p
            WHERE p.fatura.id = :faturaId
              AND p.status <> :statusCancelado
            """)
    BigDecimal somarTotalFatura(
            @Param("faturaId") Long faturaId,
            @Param("statusCancelado") StatusParcelaCartao statusCancelado
    );
}
